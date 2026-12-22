package dev.magnesium.client;

import org.lwjgl.glfw.GLFW;

/**
 * Vanilla calcola il prossimo fotogramma da quando l'ultimo e' uscito davvero, quindi ogni piccolo ritardo si
 * perde per sempre: a 180 FPS se ne vedono 175-179. Qui la tabella di marcia e' fissa e un ritardo si recupera
 * al fotogramma dopo. Il sonno di sistema e' impreciso, percio' l'ultimo tratto si aspetta attivamente.
 */
public final class FrameLimiter {
	private static long next;
	/** Quanto il sistema dorme piu' del richiesto, stimato per eccesso. */
	private static long oversleep = 1_000_000L;

	private FrameLimiter() {
	}

	public static void await(int limit) {
		long period = 1_000_000_000L / limit;
		long now = System.nanoTime();
		next += period;
		// Primo fotogramma, limite cambiato o scatto vero: si riparte da adesso invece di rincorrere
		if (now - next > period || next - now > period) next = now - next > period ? now : now + period;

		long left;
		while ((left = next - System.nanoTime()) > 0) {
			if (left > 1_000_000L + oversleep) {
				long before = System.nanoTime();
				try {
					Thread.sleep(1);
				} catch (InterruptedException e) {
					Thread.currentThread().interrupt();
					return;
				}
				long extra = System.nanoTime() - before - 1_000_000L;
				oversleep = Math.min(4_000_000L, Math.max(extra, oversleep - oversleep / 64));
			} else {
				Thread.onSpinWait();
			}
		}
		// Comandi del giocatore letti il piu' tardi possibile, subito prima del prossimo fotogramma
		GLFW.glfwPollEvents();
	}
}
