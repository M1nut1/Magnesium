package dev.magnesium.client;

import com.mojang.blaze3d.platform.Monitor;
import dev.magnesium.MagnesiumConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

import java.util.Locale;

/**
 * Un fotogramma che il monitor non fa in tempo a mostrare consuma quanto gli altri: senza limite una scheda video
 * potente lavora sempre al massimo. Qui si disegna solo quello che si vede. /magnesium bench non ha limiti.
 */
public final class PowerSaver {
	public enum Mode {
		OFF, SMART, MAXIMUM;

		public Component text() {
			return this == OFF ? CommonComponents.OPTION_OFF : Component.translatable("magnesium.options.power." + name().toLowerCase(Locale.ROOT));
		}
	}

	public static final Component NAME = Component.translatable("magnesium.options.power"), TOOLTIP = Component.translatable("magnesium.options.power.tooltip");
	private static final int AWAY_FPS = 30, MENU_FPS = 60, MAXIMUM_FPS = 60;
	private static final long AWAY_AFTER = 60_000_000_000L, MONITOR_EVERY = 1_000_000_000L;

	private static Mode mode = read();
	private static int refreshRate;
	private static long monitorRead, lastMove;
	private static double x, y, z, mouseX, mouseY;
	private static float yaw, pitch;

	private PowerSaver() {
	}

	private static Mode read() {
		try {
			return Mode.valueOf(MagnesiumConfig.get("power_saver").trim().toUpperCase(Locale.ROOT));
		} catch (IllegalArgumentException e) {
			return Mode.SMART;
		}
	}

	public static Mode getMode() {
		return mode;
	}

	public static void setMode(Mode value) {
		if (value == mode) return;
		mode = value;
		MagnesiumConfig.set("power_saver", value.name().toLowerCase(Locale.ROOT));
	}

	/** Il limite di questo fotogramma, mai piu' alto di quello scelto dal giocatore. */
	public static int limit(Minecraft minecraft, int limit) {
		if (mode == Mode.OFF || Benchmark.isRunning()) return limit;
		long now = System.nanoTime();
		if (refreshRate == 0 || now - monitorRead > MONITOR_EVERY) {
			monitorRead = now;
			Monitor monitor = minecraft.getWindow().findBestMonitor();
			// Alcuni sistemi non lo dicono: allora non si limita niente
			int rate = monitor == null ? 0 : monitor.getCurrentMode().getRefreshRate();
			refreshRate = rate < 30 ? Options.UNLIMITED_FRAMERATE_CUTOFF : rate;
		}
		limit = Math.min(limit, mode == Mode.MAXIMUM ? Math.min(MAXIMUM_FPS, refreshRate) : refreshRate);
		if (isAway(minecraft, now)) return Math.min(limit, AWAY_FPS);
		return minecraft.level != null && minecraft.screen != null ? Math.min(limit, MENU_FPS) : limit;
	}

	/** Nessun movimento del giocatore, della visuale o del mouse e nessun tasto premuto da un minuto. */
	private static boolean isAway(Minecraft minecraft, long now) {
		LocalPlayer player = minecraft.player;
		Options options = minecraft.options;
		boolean active = player == null || minecraft.getOverlay() != null
				|| options.keyAttack.isDown() || options.keyUse.isDown() || options.keyShift.isDown() || options.keyJump.isDown()
				|| player.getX() != x || player.getY() != y || player.getZ() != z || player.getYRot() != yaw || player.getXRot() != pitch
				|| minecraft.mouseHandler.xpos() != mouseX || minecraft.mouseHandler.ypos() != mouseY;
		if (!active) return now - lastMove > AWAY_AFTER;
		lastMove = now;
		if (player != null) {
			x = player.getX();
			y = player.getY();
			z = player.getZ();
			yaw = player.getYRot();
			pitch = player.getXRot();
		}
		mouseX = minecraft.mouseHandler.xpos();
		mouseY = minecraft.mouseHandler.ypos();
		return false;
	}

	/** Un tasto, un clic o la rotella: anche scrivere in chat vuol dire esserci. */
	public static void input() {
		lastMove = System.nanoTime();
	}
}
