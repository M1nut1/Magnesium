package dev.magnesium.client.options;

import dev.magnesium.MagnesiumConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.VideoSettingsScreen;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;

/** Apre il menu di Magnesium al posto di quello di Minecraft, a meno che un'altra mod non abbia gia' messo il suo. */
@Mod.EventBusSubscriber(modid = "magnesium", value = Dist.CLIENT)
public final class VideoMenu {
	private static final String[] OTHERS = {"embeddium", "rubidium", "sodium", "xenon", "optifine"};
	private static Boolean enabled;
	private static boolean classic;

	private VideoMenu() {
	}

	private static boolean isEnabled() {
		if (enabled == null) {
			enabled = MagnesiumConfig.enabled("video_menu");
			for (String mod : OTHERS) if (ModList.get().isLoaded(mod)) enabled = false;
		}
		return enabled;
	}

	/** Il menu originale, per chi lo preferisce o per una mod che aggiunge pulsanti solo li'. */
	static void openClassic(Screen parent) {
		Minecraft minecraft = Minecraft.getInstance();
		classic = true;
		try {
			minecraft.setScreen(new VideoSettingsScreen(parent, minecraft.options));
		} finally {
			classic = false;
		}
	}

	@SubscribeEvent(priority = EventPriority.LOW)
	public static void open(ScreenEvent.Opening event) {
		if (classic || event.getNewScreen() == null || event.getNewScreen().getClass() != VideoSettingsScreen.class || !isEnabled()) return;
		event.setNewScreen(new VideoScreen(event.getCurrentScreen()));
	}
}
