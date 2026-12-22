package dev.magnesium.client.options;

import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

import java.util.LinkedHashMap;
import java.util.Map;

/** Colori e pezzi comuni alle schermate di Magnesium: impostazioni video e shader. */
public final class FlatUi {
	public static final int ACCENT = 0xFFF2B866, BACK = 0x90000000, BACK_HOVER = 0xE0000000, SIDE = 0x50000000, TEXT = 0xFFFFFFFF, MUTED = 0xFFA0A0A0;

	/** Gli elementi di Iris non sanno animarsi: si riconoscono da dove stanno. */
	private static final Map<Long, Motion> HOVERS = new LinkedHashMap<>() {
		@Override
		protected boolean removeEldestEntry(Map.Entry<Long, Motion> eldest) {
			return size() > 256;
		}
	};
	private static long frameAt;
	private static float seconds;

	private FlatUi() {
	}

	public static float ease(float t) {
		t = 1 - Mth.clamp(t, 0, 1);
		return 1 - t * t * t;
	}

	public static float since(long start, float millis) {
		return (Util.getMillis() - start) / millis;
	}

	public static int blend(int from, int to, float t) {
		int color = 0;
		for (int shift = 0; shift < 32; shift += 8) color |= (int) Mth.lerp(t, from >>> shift & 255, to >>> shift & 255) << shift;
		return color;
	}

	/** Da chiamare all'inizio di ogni fotogramma della schermata. */
	public static void beginFrame() {
		long now = Util.getNanos();
		seconds = frameAt == 0 ? 0 : Math.min((now - frameAt) / 1e9F, 0.1F);
		frameAt = now;
	}

	public static float seconds() {
		return seconds;
	}

	/** Lo sfondo di una voce, che si scurisce quando ci si passa sopra. */
	public static void box(GuiGraphics graphics, int x, int y, int width, int height, boolean hovered, boolean disabled) {
		Motion hover = HOVERS.computeIfAbsent((long) x << 40 ^ (long) y << 20 ^ width, key -> new Motion(0, 14));
		float lit = hover.to(hovered && !disabled ? 1 : 0, seconds);
		graphics.fill(x, y, x + width, y + height, disabled ? SIDE : blend(BACK, BACK_HOVER, lit));
		if (lit > 0.01F) graphics.fill(x, y, x + 1, y + height, blend(ACCENT & 0xFFFFFF, ACCENT, lit));
	}

	/** Un pulsante piatto. */
	public static class FlatButton extends AbstractButton {
		private final Runnable action;
		private final boolean page;
		private final Motion hover = new Motion(0, 14);
		public boolean selected;

		/** @param page voce della colonna a sinistra, col testo allineato a sinistra */
		public FlatButton(int x, int y, int width, int height, Component text, boolean page, Runnable action) {
			super(x, y, width, height, text);
			this.page = page;
			this.action = action;
		}

		@Override
		public void onPress() {
			action.run();
		}

		@Override
		protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
			var font = Minecraft.getInstance().font;
			float lit = hover.to(active && isHoveredOrFocused() ? 1 : 0, seconds);
			int color = !active ? MUTED : selected ? ACCENT : TEXT, textY = getY() + (height - 8) / 2;
			if (page) {
				if (lit > 0.01F) graphics.fill(getX(), getY(), getX() + width, getY() + height, blend(BACK_HOVER & 0xFFFFFF, BACK_HOVER, lit));
				if (selected) graphics.fill(getX(), getY(), getX() + 2, getY() + height, ACCENT);
				graphics.pose().pushPose();
				graphics.pose().translate(lit * 2, 0, 0);
				graphics.drawString(font, font.plainSubstrByWidth(getMessage().getString(), width - 12), getX() + 8, textY, color);
				graphics.pose().popPose();
			} else {
				graphics.fill(getX(), getY(), getX() + width, getY() + height, blend(BACK, BACK_HOVER, lit));
				graphics.drawCenteredString(font, getMessage(), getX() + width / 2, textY, color);
			}
		}

		@Override
		protected void updateWidgetNarration(NarrationElementOutput output) {
			defaultButtonNarrationText(output);
		}
	}

	/** Lo scorrimento degli elenchi di Minecraft, ma graduale. */
	public static final class SmoothScroll {
		private final Motion motion = new Motion(0, 18);
		private double applied = Double.NaN;

		public void wheel(double current, double change, double max) {
			if (motion.target != motion.value || Double.isNaN(applied) || applied != current) {
				if (applied != current) motion.jump((float) current);
			}
			motion.target = (float) Mth.clamp(motion.target + change, 0, max);
			applied = current;
		}

		/** @return dove scorrere adesso; se qualcun altro ha spostato l'elenco vale la sua posizione */
		public double next(double current) {
			if (applied != current) {
				motion.jump((float) current);
				applied = current;
				return current;
			}
			return motion.step(seconds);
		}

		public void applied(double value) {
			applied = value;
		}
	}
}
