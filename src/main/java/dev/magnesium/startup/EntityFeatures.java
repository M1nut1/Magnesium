package dev.magnesium.startup;

import dev.magnesium.MagnesiumConfig;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.loading.FMLLoader;
import net.minecraftforge.fml.loading.LoadingModList;

/**
 * Modelli e texture dei resource pack per OptiFine: CEM (modelli animati, come Fresh Animations), texture casuali
 * ed emissive. Il codice viene da Entity Model Features ed Entity Texture Features di Traben (LGPL 3.0, vedi
 * dev.magnesium.emf e dev.magnesium.etf). Parte solo se quelle mod (o OptiFine) non ci sono gia'.
 */
public final class EntityFeatures {
	public static final boolean ENABLED = enabled();

	private EntityFeatures() {
	}

	private static boolean enabled() {
		if (FMLLoader.getDist() != Dist.CLIENT || !MagnesiumConfig.enabled("entity_features")) return false;
		for (String mod : new String[]{"entity_texture_features", "entity_model_features", "optifine", "cem"}) {
			if (LoadingModList.get().getModFileById(mod) != null) {
				MagnesiumConfig.LOGGER.info("OptiFine entity models and textures disabled: {} is installed", mod);
				return false;
			}
		}
		return true;
	}

	/** Dal costruttore della mod. */
	public static void init() {
		if (!ENABLED) return;
		dev.magnesium.etf.ETF.start();
		dev.magnesium.emf.EMF.init();
	}
}
