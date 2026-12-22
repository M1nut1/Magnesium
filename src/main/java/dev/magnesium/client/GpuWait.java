package dev.magnesium.client;

import org.lwjgl.opengl.GL32C;

import java.util.ArrayDeque;

/**
 * Quando la scheda video e' indietro il driver tiene fermo il gioco facendolo girare a vuoto: un core intero al 100%
 * solo per aspettare. Se succede, qui si aspetta prima del driver e dormendo. Restano in coda due fotogrammi, quindi la
 * scheda video non si ferma mai e i comandi del giocatore arrivano sullo schermo un poco prima.
 */
public final class GpuWait {
	private static final int QUEUED = 2;
	/** Un'attesa piu' corta di cosi' non vale il disturbo: chiedere al driver a che punto e' ha un costo. */
	private static final long WORTH = 800_000L;
	private static final int FRAMES = 30;

	private static final ArrayDeque<Long> FENCES = new ArrayDeque<>();
	private static boolean active;
	private static int slow, quick;

	private GpuWait() {
	}

	/** @param swap quanto il driver ha trattenuto il gioco nello scambio dei fotogrammi */
	public static void afterSwap(long swap) {
		if (!active) {
			slow = swap > WORTH ? slow + 1 : 0;
			if (slow < FRAMES) return;
			active = true;
			slow = quick = 0;
		}
		FENCES.add(GL32C.glFenceSync(GL32C.GL_SYNC_GPU_COMMANDS_COMPLETE, 0));
		boolean waited = swap > WORTH;
		while (FENCES.size() > QUEUED) {
			long fence = FENCES.poll();
			int state = GL32C.glClientWaitSync(fence, GL32C.GL_SYNC_FLUSH_COMMANDS_BIT, 0);
			long start = System.nanoTime();
			// Mai piu' di un decimo di secondo: se il driver si e' perso, continua il gioco
			while (state == GL32C.GL_TIMEOUT_EXPIRED && System.nanoTime() - start < 100_000_000L) {
				waited = true;
				try {
					Thread.sleep(1);
				} catch (InterruptedException e) {
					Thread.currentThread().interrupt();
					break;
				}
				state = GL32C.glClientWaitSync(fence, 0, 0);
			}
			GL32C.glDeleteSync(fence);
		}
		quick = waited ? 0 : quick + 1;
		if (quick < FRAMES * 4) return;
		active = false;
		quick = 0;
		while (!FENCES.isEmpty()) GL32C.glDeleteSync(FENCES.poll());
	}
}
