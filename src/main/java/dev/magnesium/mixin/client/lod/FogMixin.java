package dev.magnesium.mixin.client.lod;

import dev.magnesium.client.lod.FarTerrain;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.FogRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(FogRenderer.class)
public abstract class FogMixin {
	@Inject(method = "setupFog(Lnet/minecraft/client/Camera;Lnet/minecraft/client/renderer/FogRenderer$FogMode;FZF)V", at = @At("RETURN"), remap = true)
	private static void magnesium$extend(Camera camera, FogRenderer.FogMode mode, float end, boolean thick, float partialTick, CallbackInfo ci) {
		if (mode == FogRenderer.FogMode.FOG_TERRAIN && !thick) FarTerrain.extendFog(end);
	}
}
