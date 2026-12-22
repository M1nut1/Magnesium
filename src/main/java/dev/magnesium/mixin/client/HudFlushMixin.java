package dev.magnesium.mixin.client;

import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import dev.magnesium.client.HudBatcher;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(BufferUploader.class)
public abstract class HudFlushMixin {
	@Inject(method = {"drawWithShader", "draw"}, at = @At("HEAD"))
	private static void magnesium$flush(BufferBuilder.RenderedBuffer buffer, CallbackInfo ci) {
		HudBatcher.flush();
	}
}
