package dev.magnesium.shaders.glsl;

import dev.magnesium.MagnesiumConfig;
import dev.magnesium.shaders.Iris;
import net.minecraftforge.fml.loading.FMLPaths;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.FileTime;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Supplier;
import java.util.stream.Stream;
import java.util.zip.Deflater;
import java.util.zip.DeflaterOutputStream;
import java.util.zip.InflaterInputStream;

/**
 * Leggere e riscrivere gli shader di un pacchetto richiede secondi e centinaia di MB, e il risultato e' sempre lo
 * stesso. Si salva su disco, col nome ricavato da tutto cio' da cui dipende: se cambia qualcosa cambia il nome.
 */
final class GlslCache {
	/** Da aumentare quando cambia il modo in cui gli shader vengono riscritti. */
	private static final String VERSION = "1";
	private static final long DAY = 86_400_000L;
	private static final Path FOLDER = FMLPaths.GAMEDIR.get().resolve(".magnesium").resolve("shaders");
	private static final ExecutorService WRITER = Executors.newSingleThreadExecutor(task -> {
		Thread thread = new Thread(task, "Magnesium shader cache");
		thread.setDaemon(true);
		thread.setPriority(Thread.MIN_PRIORITY);
		return thread;
	});
	private static boolean cleaned;

	private GlslCache() {
	}

	static boolean isUsable() {
		return MagnesiumConfig.enabled("shader_cache") && !(Iris.getIrisConfig() != null && Iris.getIrisConfig().areDebugOptionsEnabled());
	}

	static final class Key {
		private final MessageDigest digest;

		Key(String kind) {
			try {
				digest = MessageDigest.getInstance("SHA-256");
			} catch (NoSuchAlgorithmException e) {
				throw new IllegalStateException(e);
			}
			add(VERSION).add(kind);
		}

		Key add(String text) {
			byte[] bytes = text == null ? new byte[0] : text.getBytes(StandardCharsets.UTF_8);
			int length = text == null ? -1 : bytes.length;
			digest.update(new byte[]{(byte) (length >> 24), (byte) (length >> 16), (byte) (length >> 8), (byte) length});
			digest.update(bytes);
			return this;
		}

		private Path path() {
			return FOLDER.resolve(HexFormat.of().formatHex(digest.digest(), 0, 16));
		}
	}

	/** @param count quante stringhe ci sono nel risultato; ognuna puo' essere null */
	static String[] get(Key key, int count, Supplier<String[]> work) {
		Path path = key.path();
		if (Files.exists(path)) {
			try (DataInputStream in = new DataInputStream(new BufferedInputStream(new InflaterInputStream(Files.newInputStream(path)), 1 << 16))) {
				String[] result = new String[count];
				if (in.readInt() != count) throw new IOException("unexpected content");
				for (int i = 0; i < count; i++) {
					int length = in.readInt();
					if (length >= 0) result[i] = new String(in.readNBytes(length), StandardCharsets.UTF_8);
				}
				if (in.read() != 77) throw new IOException("incomplete");
				touch(path);
				return result;
			} catch (IOException | RuntimeException e) {
				MagnesiumConfig.LOGGER.debug("Saved shader ignored: {}", path, e);
			}
		}
		String[] result = work.get();
		if (result != null) WRITER.execute(() -> write(path, result));
		return result;
	}

	private static void touch(Path path) throws IOException {
		long now = System.currentTimeMillis();
		if (now - Files.getLastModifiedTime(path).toMillis() > DAY) WRITER.execute(() -> {
			try {
				Files.setLastModifiedTime(path, FileTime.fromMillis(now));
			} catch (IOException ignored) {
				// Al massimo verra' rifatto
			}
		});
	}

	private static void write(Path path, String[] texts) {
		try {
			Files.createDirectories(FOLDER);
			Path temporary = path.resolveSibling(path.getFileName() + ".tmp");
			try (DataOutputStream out = new DataOutputStream(new BufferedOutputStream(new DeflaterOutputStream(Files.newOutputStream(temporary), new Deflater(Deflater.BEST_SPEED)), 1 << 16))) {
				out.writeInt(texts.length);
				for (String text : texts) {
					byte[] bytes = text == null ? null : text.getBytes(StandardCharsets.UTF_8);
					out.writeInt(bytes == null ? -1 : bytes.length);
					if (bytes != null) out.write(bytes);
				}
				out.write(77);
			}
			Files.move(temporary, path, StandardCopyOption.REPLACE_EXISTING);
			if (!cleaned) clean();
		} catch (IOException e) {
			MagnesiumConfig.LOGGER.debug("Could not save a shader", e);
		}
	}

	/** Via quelli che nessuno usa da un mese. */
	private static void clean() throws IOException {
		cleaned = true;
		long oldest = System.currentTimeMillis() - 30 * DAY;
		try (Stream<Path> files = Files.list(FOLDER)) {
			for (Path file : (Iterable<Path>) files::iterator) if (Files.getLastModifiedTime(file).toMillis() < oldest) Files.deleteIfExists(file);
		}
	}
}
