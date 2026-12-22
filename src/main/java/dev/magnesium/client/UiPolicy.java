package dev.magnesium.client;

import com.google.common.collect.ImmutableList;
import dev.magnesium.MagnesiumConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.client.gui.overlay.ForgeGui;
import net.minecraftforge.client.gui.overlay.GuiOverlayManager;
import net.minecraftforge.client.gui.overlay.NamedGuiOverlay;
import net.minecraftforge.eventbus.ListenerList;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.IEventListener;

import java.util.Objects;
import java.util.Set;

/**
 * Quando l'interfaccia puo' essere ridisegnata meno spesso del mondo. Nel dubbio si disegna a ogni fotogramma:
 * se un'altra mod aggiunge qualcosa all'interfaccia non si sa se funzionerebbe su un'immagine riusata.
 */
public final class UiPolicy {
	/** Dipendono da cio' che hanno dietro, o riempiono lo schermo: sempre dal vivo. */
	private static final Set<String> LIVE = Set.of("vignette", "spyglass", "helmet", "frostbite", "portal", "crosshair", "sleep_fade", "debug_text", "fps_graph");
	private static final int HUD_FPS = MagnesiumConfig.getInt("hud_fps", 20);
	private static final int IDLE_SCREEN_FPS = MagnesiumConfig.getInt("idle_screen_fps", 10);
	private static final long IDLE_AFTER = 250_000_000L;

	private static final UiCache HUD = new UiCache(), SCREEN = new UiCache();
	private static ImmutableList<NamedGuiOverlay> source, live, cached;
	private static boolean hudSafe, screenSafe, hudPending;
	private static long checkedAt, screenCheckedAt;

	private static double mouseX, mouseY;
	private static long lastInput;

	private UiPolicy() {
	}

	private static void check() {
		long now = System.nanoTime();
		ImmutableList<NamedGuiOverlay> overlays = GuiOverlayManager.getOverlays();
		if (source == overlays && now - checkedAt < 5_000_000_000L) return;
		checkedAt = now;
		if (source != overlays) {
			source = overlays;
			live = overlays.stream().filter(overlay -> LIVE.contains(overlay.id().getPath())).collect(ImmutableList.toImmutableList());
			cached = overlays.stream().filter(overlay -> !LIVE.contains(overlay.id().getPath())).collect(ImmutableList.toImmutableList());
		}
		boolean vanillaOnly = overlays.stream().allMatch(overlay -> overlay.id().getNamespace().equals("minecraft"));
		hudSafe = vanillaOnly && !hasListeners(new RenderGuiEvent.Pre(null, null, 0)) && !hasListeners(new RenderGuiEvent.Post(null, null, 0))
				&& !hasListeners(new RenderGuiOverlayEvent.Pre(null, null, 0, null)) && !hasListeners(new RenderGuiOverlayEvent.Post(null, null, 0, null));
	}

	private static boolean hasListeners(Event event) {
		ListenerList list = event.getListenerList();
		// Il numero del bus di Forge non e' pubblico: si guardano tutti
		for (int bus = 0; bus < 64; bus++) {
			IEventListener[] listeners;
			try {
				listeners = list.getListeners(bus);
			} catch (IndexOutOfBoundsException | NullPointerException end) {
				return false;
			}
			for (IEventListener listener : listeners) if (!(listener instanceof EventPriority)) return true;
		}
		return false;
	}

	/** Se il gioco va gia' piano, un'immagine in piu' costa piu' di quanto fa risparmiare. */
	private static boolean worthIt(int target) {
		return Toggles.enabled && Minecraft.getInstance().getFps() > target * 3 / 2;
	}

	/** @return gli elementi da disegnare adesso; gli altri li aggiunge {@link #drawHud} */
	public static ImmutableList<NamedGuiOverlay> splitHud(ImmutableList<NamedGuiOverlay> overlays) {
		Minecraft minecraft = Minecraft.getInstance();
		check();
		hudPending = hudSafe && overlays == source && worthIt(HUD_FPS) && !minecraft.options.renderDebug && !minecraft.options.hideGui
				&& minecraft.player != null && minecraft.player.getSleepTimer() == 0 && !minecraft.isDemo();
		return hudPending ? live : overlays;
	}

	public static void drawHud(ForgeGui gui, GuiGraphics graphics, float partialTick, int width, int height) {
		if (!hudPending) return;
		hudPending = false;
		LocalPlayer player = Minecraft.getInstance().player;
		// Cio' che il giocatore deve vedere cambiare subito, senza aspettare il prossimo aggiornamento
		long key = Objects.hash(player.getInventory().selected, player.getHealth(), player.getAbsorptionAmount(), player.getFoodData().getFoodLevel(), width, height, Minecraft.getInstance().screen == null);
		HUD.draw(graphics, key, 1_000_000_000L / HUD_FPS, () -> {
			for (NamedGuiOverlay overlay : cached) overlay.overlay().render(gui, graphics, partialTick, width, height);
		});
	}

	/** @return false se lo schermo va disegnato normalmente */
	public static boolean drawIdleScreen(Screen screen, GuiGraphics graphics, Runnable draw) {
		Minecraft minecraft = Minecraft.getInstance();
		long now = System.nanoTime();
		if (mouseX != minecraft.mouseHandler.xpos() || mouseY != minecraft.mouseHandler.ypos()) {
			mouseX = minecraft.mouseHandler.xpos();
			mouseY = minecraft.mouseHandler.ypos();
			lastInput = now;
		}
		if (minecraft.level == null || now - lastInput < IDLE_AFTER || !worthIt(IDLE_SCREEN_FPS)) return false;
		if (!(screen instanceof AbstractContainerScreen<?>) && !(screen instanceof PauseScreen) || !screen.getClass().getName().startsWith("net.minecraft.")) return false;
		if (now - screenCheckedAt > 5_000_000_000L) {
			screenCheckedAt = now;
			screenSafe = !hasListeners(new ScreenEvent.Render.Pre(screen, graphics, 0, 0, 0)) && !hasListeners(new ScreenEvent.Render.Post(screen, graphics, 0, 0, 0));
		}
		if (!screenSafe) return false;
		SCREEN.draw(graphics, Objects.hash(System.identityHashCode(screen), screen.width, screen.height), 1_000_000_000L / IDLE_SCREEN_FPS, draw);
		return true;
	}

	/** Clic, rotella e tastiera: lo schermo torna subito alla massima fluidita'. */
	public static void onInput() {
		PowerSaver.input();
		lastInput = System.nanoTime();
	}
}
