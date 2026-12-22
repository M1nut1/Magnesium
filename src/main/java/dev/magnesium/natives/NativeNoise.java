package dev.magnesium.natives;

import org.lwjgl.system.MemoryUtil;

import java.lang.ref.Cleaner;
import java.util.ArrayList;
import java.util.List;

/**
 * Copia in memoria nativa di un rumore del generatore, nella forma che si aspetta rust/src/noise.rs. Si libera da
 * sola quando il gioco non usa piu' l'originale.
 */
public final class NativeNoise {
	private static final Cleaner CLEANER = Cleaner.create();
	private static final int OCTAVE = 256 + 6 * 8;

	private NativeNoise() {
	}

	/** Un'ottava: la tabella mescolata, lo spostamento e per quanto contano ingresso e uscita. */
	public record Octave(byte[] table, double x, double y, double z, double input, double amplitude, double value) {
	}

	private static long allocate(Object owner, int bytes) {
		long memory = MemoryUtil.nmemAlignedAllocChecked(64, bytes + 63 & ~63);
		CLEANER.register(owner, () -> MemoryUtil.nmemAlignedFree(memory));
		return memory;
	}

	private static void write(long at, List<Octave> octaves) {
		for (Octave octave : octaves) {
			for (int i = 0; i < 256; i++) MemoryUtil.memPutByte(at + i, octave.table[i]);
			double[] numbers = {octave.x, octave.y, octave.z, octave.input, octave.amplitude, octave.value};
			for (int i = 0; i < 6; i++) MemoryUtil.memPutDouble(at + 256 + i * 8L, numbers[i]);
			at += OCTAVE;
		}
	}

	/** Le ottave dei due rumori una dopo l'altra, riempiendo con ottave che valgono zero fino a un multiplo di 4. */
	public static long normal(Object owner, double factor, List<Octave> first, List<Octave> second) {
		List<Octave> all = new ArrayList<>(first);
		for (Octave o : second) all.add(new Octave(o.table, o.x, o.y, o.z, o.input * 1.0181268882175227, o.amplitude, o.value));
		while ((all.size() & 3) != 0) all.add(new Octave(new byte[256], 0, 0, 0, 0, 0, 0));
		long memory = allocate(owner, 16 + all.size() * OCTAVE);
		MemoryUtil.memPutDouble(memory, factor);
		MemoryUtil.memPutInt(memory + 8, first.size());
		MemoryUtil.memPutInt(memory + 12, all.size());
		write(memory + 16, all);
		return memory;
	}

	/** @param numbers vedi `blended` in noise.rs */
	public static long blended(Object owner, double[] numbers, List<Octave> octaves) {
		long memory = allocate(owner, 48 + octaves.size() * OCTAVE);
		for (int i = 0; i < 5; i++) MemoryUtil.memPutDouble(memory + i * 8L, numbers[i]);
		write(memory + 48, octaves);
		return memory;
	}
}
