package dev.magnesium.startup;

import dev.magnesium.MagnesiumConfig;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.loading.FMLLoader;
import net.minecraftforge.fml.loading.LoadingModList;

/**
 * Il motore degli shader viene da Oculus e Iris (LGPL 3.0, vedi dev.magnesium.shaders). Parte solo se non c'e' gia'
 * qualcun altro che disegna il mondo o gli shader.
 */
public final class ShaderEngine {
	public static final boolean ENABLED = enabled();

	private ShaderEngine() {
	}

	private static boolean enabled() {
		if (FMLLoader.getDist() != Dist.CLIENT || !MagnesiumConfig.enabled("shaders")) return false;
		for (String mod : new String[]{"oculus", "iris", "optifine", "embeddium", "rubidium", "sodium", "xenon"}) {
			if (LoadingModList.get().getModFileById(mod) != null) {
				MagnesiumConfig.LOGGER.info("shaders disabled: {} is installed", mod);
				return false;
			}
		}
		return true;
	}
}
