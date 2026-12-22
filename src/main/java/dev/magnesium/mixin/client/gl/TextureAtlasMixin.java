package dev.magnesium.mixin.client.gl;

import dev.magnesium.client.gl.TextureFilters;
import net.minecraft.client.renderer.texture.TextureAtlas;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(TextureAtlas.class)
public abstract class TextureAtlasMixin {
	@Inject(method = "cycleAnimationFrames", at = @At("HEAD"))
	private void magnesium$begin(CallbackInfo ci) {
		TextureFilters.beginUploads();
	}

	@Inject(method = "cycleAnimationFrames", at = @At("RETURN"))
	private void magnesium$end(CallbackInfo ci) {
		TextureFilters.endUploads();
	}
}
