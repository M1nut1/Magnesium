package dev.magnesium.natives;

import dev.magnesium.MagnesiumConfig;
import net.minecraftforge.fml.loading.FMLPaths;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Locale;

/**
 * Aggancio alla libreria scritta in Rust (sorgenti in /rust). E' facoltativa: su un sistema non previsto, o se
 * un antivirus la blocca, il gioco usa le stesse funzioni scritte in Java.
 */
public final class Natives {
	private static final int VERSION = 11;
	/** Costante dopo l'avvio: la JVM elimina del tutto il ramo che non serve. */
	public static final boolean AVAILABLE = MagnesiumConfig.enabled("rust") && load();

	private Natives() {
	}

	private static boolean load() {
		String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
		String cpu = System.getProperty("os.arch", "").toLowerCase(Locale.ROOT);
		String system = os.contains("win") ? "windows" : os.contains("mac") ? "macos" : os.contains("linux") ? "linux" : null;
		String arch = cpu.equals("amd64") || cpu.equals("x86_64") ? "x64" : cpu.equals("aarch64") || cpu.equals("arm64") ? "arm64" : null;
		if (system == null || arch == null) {
			MagnesiumConfig.LOGGER.info("No Rust library for {} {}, using Java", os, cpu);
			return false;
		}
		String file = system.equals("windows") ? "magnesium.dll" : system.equals("macos") ? "libmagnesium.dylib" : "libmagnesium.so";
		String resource = "/magnesium_natives/" + system + "-" + arch + "/" + file;
		try (InputStream stream = Natives.class.getResourceAsStream(resource)) {
			if (stream == null) throw new IOException("missing " + resource);
			byte[] bytes = stream.readAllBytes();
			// Il nome dipende dal contenuto: un aggiornamento non prova a sovrascrivere una libreria in uso
			Path path = FMLPaths.GAMEDIR.get().resolve(".magnesium").resolve(Integer.toHexString(Arrays.hashCode(bytes)) + "-" + file).toAbsolutePath();
			if (!Files.exists(path) || !Arrays.equals(Files.readAllBytes(path), bytes)) {
				Files.createDirectories(path.getParent());
				Files.write(path, bytes);
			}
			System.load(path.toString());
			if (version() != VERSION) throw new IOException("wrong version " + version());
			MagnesiumConfig.LOGGER.info("Rust library loaded ({}-{})", system, arch);
			return true;
		} catch (IOException | LinkageError | SecurityException e) {
			MagnesiumConfig.LOGGER.warn("Rust library not available, using Java: {}", e.toString());
			return false;
		}
	}

	private static native int version();

	/** Vedi rust/src/lib.rs per la disposizione della memoria. */
	public static native void writeCube(long cube, long transform, long out, int color, int overlay, int light);

	public static native void translate(long vertices, int count, float x, float y, float z, int stride);

	public static native void lodVertices(long vertices, int count, long out, float scale);

	public static native void sortFaces(long vertices, int count, float x, float y, float z, long out, long info, int stride);

	public static native int connectFaces(long blocks, long faces);

	public static native int cullSections(long origins, int count, long frustum, long out);

	/** Vedi rust/src/draws.rs; la tabella la tiene SectionTable. */
	public static native void buildDraws(long meshes, long slots, int count, int layer, long camera, long regions, int regionCount, long work, long out, long batches, long result);

	public static native int cullShadows(long origins, long filled, int count, long camera, long volume, long out);

	/** Le colonne di un chunk lontano, dagli angoli delle celle: vedi rust/src/lod.rs. */
	public static native void mixFrames(long a, long b, int stride, int width, int height, double amount, long out);

	public static native void farChunk(long corners, long quarts, int x, int z, int step, int sea, long out);

	public static native int buildFarTile(long grid, int n, int cell, long out, int flags);

	/** Vedi rust/src/noise.rs; i blocchi di memoria li prepara NativeNoise. */
	public static native double normalNoise(long noise, double x, double y, double z);

	public static native double blendedNoise(long noise, int x, int y, int z);
}
