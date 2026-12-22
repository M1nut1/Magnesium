package dev.magnesium.client;

import dev.magnesium.MagnesiumConfig;
import dev.magnesium.startup.ClassPreloader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.lang.management.ManagementFactory;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;

/** Scrive nel log quanto durano i caricamenti, e quando sono finiti annota le classi usate. */
@Mod.EventBusSubscriber(value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class LoadTimes {
	private static boolean ready;
	private static long worldStart, reloadStart, recordAt;

	private LoadTimes() {
	}

	public static void openingWorld() {
		worldStart = System.nanoTime();
	}

	public static void reloading(CompletableFuture<?> reload) {
		if (!ready) return;
		long start = reloadStart = System.nanoTime();
		reload.thenRun(() -> {
			if (reloadStart == start) print("Resources reloaded", start);
		});
	}

	private static void print(String what, long start) {
		MagnesiumConfig.LOGGER.info("{} in {} s", what, String.format(Locale.ROOT, "%.2f", (System.nanoTime() - start) / 1e9));
	}

	@SubscribeEvent
	public static void onFrame(TickEvent.RenderTickEvent event) {
		if (event.phase != TickEvent.Phase.END || ready && worldStart == 0 && recordAt == 0) return;
		Minecraft minecraft = Minecraft.getInstance();
		long now = System.nanoTime();
		if (!ready && minecraft.screen instanceof TitleScreen && minecraft.getOverlay() == null) {
			ready = true;
			double seconds = (System.currentTimeMillis() - ManagementFactory.getRuntimeMXBean().getStartTime()) / 1e3;
			MagnesiumConfig.LOGGER.info("Game ready in {} s", String.format(Locale.ROOT, "%.2f", seconds));
			recordAt = now + 5_000_000_000L;
		}
		if (worldStart != 0 && minecraft.player != null && minecraft.screen == null) {
			print("World opened", worldStart);
			worldStart = 0;
			recordAt = now + 20_000_000_000L;
		}
		if (recordAt != 0 && now > recordAt) {
			recordAt = 0;
			Thread thread = new Thread(ClassPreloader::record, "Magnesium class list");
			thread.setDaemon(true);
			thread.start();
		}
	}
}
