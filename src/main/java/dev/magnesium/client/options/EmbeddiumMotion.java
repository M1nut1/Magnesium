package dev.magnesium.client.options;

import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;

/** Le stesse animazioni del menu di Magnesium, per quello di Embeddium quando c'e' lui. */
public final class EmbeddiumMotion {
	private static Object screen, page;
	private static long openedAt, pageAt;
	private static float opened = 1;

	private EmbeddiumMotion() {
	}

	private static float ease(long start, float millis) {
		float t = 1 - Mth.clamp((Util.getMillis() - start) / millis, 0, 1);
		return 1 - t * t * t;
	}

	public static void beginScreen(Object newScreen, GuiGraphics graphics) {
		if (screen != newScreen) {
			screen = newScreen;
			openedAt = Util.getMillis();
			page = null;
		}
		opened = ease(openedAt, 220);
		graphics.setColor(1, 1, 1, Math.max(opened, 0.02F));
		graphics.pose().pushPose();
		graphics.pose().translate(0, (1 - opened) * 10, 0);
	}

	public static void endScreen(GuiGraphics graphics) {
		graphics.pose().popPose();
		graphics.setColor(1, 1, 1, 1);
		opened = 1;
	}

	public static void beginPage(Object newPage, GuiGraphics graphics) {
		if (page != newPage) {
			page = newPage;
			pageAt = Util.getMillis();
		}
		float shown = ease(pageAt, 220);
		graphics.setColor(1, 1, 1, Math.max(shown * opened, 0.02F));
		graphics.pose().pushPose();
		graphics.pose().translate(0, (1 - shown) * 12, 0);
	}

	public static void endPage(GuiGraphics graphics) {
		graphics.pose().popPose();
		graphics.setColor(1, 1, 1, Math.max(opened, 0.02F));
	}

	/** Lo sfondo di una voce passa al nuovo colore invece di cambiare di colpo. */
	public static final class Tint {
		private final float[] shown = new float[4];
		private long at;

		public int next(int color) {
			long now = Util.getNanos();
			float part = at == 0 ? 1 : 1 - (float) Math.exp((at - now) / 1e9F * 14);
			at = now;
			int result = 0;
			for (int i = 0; i < 4; i++) {
				shown[i] += ((color >>> i * 8 & 255) - shown[i]) * part;
				result |= Math.round(shown[i]) << i * 8;
			}
			return result;
		}
	}

	/** Lo scorrimento arriva al punto scelto invece di saltarci. */
	public static final class Scroll {
		private double shown = Double.NaN;
		private long at;

		public double next(double offset) {
			long now = Util.getNanos();
			if (Double.isNaN(shown)) shown = offset;
			else shown += (offset - shown) * (1 - Math.exp((at - now) / 1e9 * 18));
			at = now;
			return shown;
		}
	}
}
