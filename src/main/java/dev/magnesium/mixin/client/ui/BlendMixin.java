package dev.magnesium.mixin.client.ui;

import com.mojang.blaze3d.platform.GlStateManager;
import dev.magnesium.client.UiCache;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Mentre si disegna su un'immagine trasparente, l'opacita' deve accumularsi come il colore. */
@Mixin(value = GlStateManager.class, remap = false)
public abstract class BlendMixin {
	private static final int MAGNESIUM$ONE_MINUS_SRC_ALPHA = 771;

	@ModifyVariable(method = "_blendFuncSeparate", at = @At("HEAD"), argsOnly = true, ordinal = 2)
	private static int magnesium$sourceAlpha(int sourceAlpha, int source, int destination, int originalSourceAlpha, int destinationAlpha) {
		if (!UiCache.isCapturing()) return sourceAlpha;
		return destination == MAGNESIUM$ONE_MINUS_SRC_ALPHA ? 1 : 0;
	}

	// Le fusioni additive (lo scintillio degli incantesimi) aggiungono luce senza coprire
	@ModifyVariable(method = "_blendFuncSeparate", at = @At("HEAD"), argsOnly = true, ordinal = 3)
	private static int magnesium$destinationAlpha(int destinationAlpha, int source, int destination, int sourceAlpha, int originalDestinationAlpha) {
		if (!UiCache.isCapturing()) return destinationAlpha;
		return destination == MAGNESIUM$ONE_MINUS_SRC_ALPHA ? MAGNESIUM$ONE_MINUS_SRC_ALPHA : 1;
	}

	@Inject(method = "_blendFunc", at = @At("HEAD"), cancellable = true)
	private static void magnesium$separate(int source, int destination, CallbackInfo ci) {
		if (UiCache.isCapturing()) {
			GlStateManager._blendFuncSeparate(source, destination, 1, 0);
			ci.cancel();
		}
	}
}
