package dev.magnesium.mixin.client.load;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.client.gui.screens.LoadingOverlay;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Finito di caricare, la dissolvenza tiene bloccati i comandi per altri 2 secondi. Otto volte piu' svelta, non si sente. */
@Mixin(LoadingOverlay.class)
public abstract class LoadingOverlayMixin {
	@ModifyExpressionValue(method = "render", at = @At(value = "INVOKE", target = "Lnet/minecraft/Util;getMillis()J"))
	private long magnesium$faster(long millis) {
		return millis * 8;
	}
}
