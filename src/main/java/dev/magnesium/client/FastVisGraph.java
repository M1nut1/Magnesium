package dev.magnesium.client;

import dev.magnesium.natives.Natives;
import net.minecraft.client.renderer.chunk.VisibilitySet;
import net.minecraft.core.Direction;
import org.lwjgl.system.MemoryUtil;

import java.util.BitSet;
import java.util.EnumSet;
import java.util.Set;

/** Quali facce di una sezione si vedono l'una dall'altra, calcolato dalla libreria in Rust 16 blocchi alla volta. */
public final class FastVisGraph {
	private static final int FACES = 1352;
	// Uno per thread di costruzione dei chunk; non vengono liberati perche' i thread vivono quanto il gioco
	private static final ThreadLocal<Long> MEMORY = ThreadLocal.withInitial(() -> MemoryUtil.nmemAllocChecked(512 + FACES));

	private FastVisGraph() {
	}

	/** @param opaque bit x | z << 4 | y << 8; non viene modificato */
	public static VisibilitySet resolve(BitSet opaque) {
		long blocks = MEMORY.get();
		long[] words = opaque.toLongArray();
		for (int i = 0; i < 64; i++) MemoryUtil.memPutLong(blocks + i * 8L, i < words.length ? words[i] : 0);
		int count = Natives.connectFaces(blocks, blocks + 512);

		VisibilitySet result = new VisibilitySet();
		long seen = 0;
		for (int i = 0; i < count; i++) {
			int faces = MemoryUtil.memGetByte(blocks + 512 + i);
			// Tante piccole cavita' collegano le stesse facce: basta aggiungerle una volta
			if ((seen & 1L << faces) != 0) continue;
			seen |= 1L << faces;
			Set<Direction> set = EnumSet.noneOf(Direction.class);
			for (int d = 0; d < 6; d++) if ((faces & 1 << d) != 0) set.add(Direction.from3DDataValue(d));
			result.add(set);
		}
		return result;
	}
}
