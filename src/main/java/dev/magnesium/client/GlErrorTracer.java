package dev.magnesium.client;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.magnesium.MagnesiumConfig;
import net.minecraft.client.Minecraft;
import org.lwjgl.opengl.GL11C;
import org.lwjgl.opengl.GL43C;

import java.util.HashSet;
import java.util.Set;

/**
 * Il driver segnala gli errori quando gli pare, e il log non dice mai chi li ha causati. Al primo errore si chiede al
 * driver di segnalarli subito: i successivi arrivano dentro la chiamata sbagliata, e si scrive da dove veniva.
 */
public final class GlErrorTracer {
	private static final int MOST_TRACES = 3;
	private static final long SECONDS = 20_000_000_000L;

	private static final Set<Integer> SEEN = new HashSet<>();
	private static volatile boolean asked, exact;
	private static long since;
	private static boolean ours;

	private GlErrorTracer() {
	}

	/** Puo' arrivare da un thread del driver: qui dentro non si puo' chiamare OpenGL. */
	public static void onMessage(int type) {
		if (type != GL43C.GL_DEBUG_TYPE_ERROR) return;
		if (!asked) {
			asked = true;
			Minecraft.getInstance().tell(GlErrorTracer::start);
			return;
		}
		if (!exact || !RenderSystem.isOnRenderThread() || SEEN.size() >= MOST_TRACES) return;
		StackTraceElement[] trace = new Throwable().getStackTrace();
		StringBuilder text = new StringBuilder();
		int hash = 0;
		for (int i = 2; i < Math.min(trace.length, 26); i++) {
			text.append("\n\tat ").append(trace[i]);
			hash = hash * 31 + trace[i].hashCode();
		}
		if (SEEN.add(hash)) MagnesiumConfig.LOGGER.warn("The OpenGL error above comes from here (to find which mod causes it, not a crash):{}", text);
	}

	private static void start() {
		// Se era gia' cosi' lo ha voluto qualcun altro, e poi non va spento
		boolean already = GL11C.glIsEnabled(GL43C.GL_DEBUG_OUTPUT_SYNCHRONOUS);
		if (!already) GL11C.glEnable(GL43C.GL_DEBUG_OUTPUT_SYNCHRONOUS);
		exact = true;
		since = System.nanoTime();
		ours = !already;
	}

	/** Una volta per tick. Aspettare ogni messaggio costa FPS: bastano pochi secondi. */
	public static void tick() {
		if (!exact || SEEN.size() < MOST_TRACES && System.nanoTime() - since < SECONDS) return;
		exact = false;
		if (ours) GL11C.glDisable(GL43C.GL_DEBUG_OUTPUT_SYNCHRONOUS);
	}
}
