package dev.magnesium.mixin.client.lod;

import dev.magnesium.client.lod.FarTerrain;
import dev.magnesium.client.lod.SodiumOptions;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Solo con Rubidium, Sodium e derivati (MagnesiumMixinPlugin.getMixins): Embeddium ha un evento apposta. */
@Pseudo
@Mixin(targets = "me.jellysquid.mods.sodium.client.gui.SodiumGameOptionPages", remap = false)
public abstract class SodiumOptionPagesMixin {
	@Inject(method = "general", at = @At("RETURN"), cancellable = true, remap = false, require = 0)
	private static void magnesium$add(CallbackInfoReturnable<Object> cir) {
		if (FarTerrain.isSupported()) cir.setReturnValue(SodiumOptions.extend(cir.getReturnValue()));
	}
}
