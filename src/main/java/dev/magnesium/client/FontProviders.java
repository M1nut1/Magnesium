package dev.magnesium.client;

import com.mojang.blaze3d.font.GlyphProvider;
import com.mojang.blaze3d.font.SpaceProvider;
import net.minecraft.client.gui.font.AllMissingGlyphProvider;
import net.minecraft.client.gui.font.providers.BitmapProvider;
import net.minecraft.client.gui.font.providers.UnihexProvider;

import java.util.List;

public final class FontProviders {
	private FontProviders() {
	}

	/** Solo i tipi che si leggono senza effetti e da piu' thread insieme: non i TrueType ne' quelli di altre mod. */
	public static boolean areSimple(List<GlyphProvider> providers) {
		for (GlyphProvider provider : providers) {
			Class<?> type = provider.getClass();
			if (type != UnihexProvider.class && type != BitmapProvider.class && type != SpaceProvider.class && type != AllMissingGlyphProvider.class) return false;
		}
		return true;
	}
}
