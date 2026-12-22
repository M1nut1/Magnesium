package dev.magnesium.startup;

import dev.magnesium.MagnesiumConfig;
import net.minecraftforge.fml.loading.LoadingModList;

/** Cielo, particelle, animazioni e simili: si comandano dal menu di Magnesium, quindi servono solo se c'e' quello. */
public final class ExtraSwitches {
	public static final boolean ENABLED = enabled();

	private ExtraSwitches() {
	}

	private static boolean enabled() {
		if (!MagnesiumConfig.enabled("extras") || !MagnesiumConfig.enabled("video_menu")) return false;
		for (String mod : new String[]{"embeddium", "rubidium", "sodium", "xenon", "optifine", "rubidium_extra", "embeddium_extra", "sodium_extra"}) {
			if (LoadingModList.get().getModFileById(mod) != null) return false;
		}
		return true;
	}
}
