package dev.magnesium.mixin.client.load;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraftforge.client.loading.ForgeLoadingOverlay;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Finito di caricare, la dissolvenza tiene bloccati i comandi per altri 2 secondi. Otto volte piu' svelta, non si sente. */
@Mixin(ForgeLoadingOverlay.class)
public abstract class ForgeLoadingOverlayMixin {
	@ModifyExpressionValue(method = "render", at = @At(value = "INVOKE", target = "Lnet/minecraft/Util;getMillis()J"))
	private long magnesium$faster(long millis) {
		return millis * 8;
	}
}
