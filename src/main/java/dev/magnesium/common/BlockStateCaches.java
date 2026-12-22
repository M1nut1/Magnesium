package dev.magnesium.common;

import net.minecraft.Util;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Forma, luce e solidita' di ogni stato di ogni blocco: il gioco le ricalcola tutte, una alla volta, tre volte
 * per ogni mondo aperto. La prima volta in assoluto resta cosi', perche' le classi dei blocchi si stanno ancora
 * inizializzando; dopo si dividono fra i core.
 */
public final class BlockStateCaches {
	private static final int PIECE = 256;
	private static boolean firstDone;

	private BlockStateCaches() {
	}

	public static void build(List<BlockState> states) {
		if (!firstDone || states.size() < PIECE * 4) {
			for (BlockState state : states) state.initCache();
			firstDone = true;
			return;
		}
		AtomicInteger next = new AtomicInteger();
		Runnable work = () -> {
			for (int from; (from = next.getAndAdd(PIECE)) < states.size(); ) {
				for (int i = from, end = Math.min(from + PIECE, states.size()); i < end; i++) states.get(i).initCache();
			}
		};
		CompletableFuture<?>[] helpers = new CompletableFuture[Math.min(16, Runtime.getRuntime().availableProcessors()) - 1];
		for (int i = 0; i < helpers.length; i++) helpers[i] = CompletableFuture.runAsync(work, Util.backgroundExecutor());
		work.run();
		// A questo punto il lavoro e' finito o in mano a chi lo sta facendo; chi non e' mai partito trovera' niente da fare
		CompletableFuture.allOf(helpers).join();
	}
}
