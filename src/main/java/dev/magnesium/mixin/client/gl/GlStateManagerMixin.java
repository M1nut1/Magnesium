package dev.magnesium.mixin.client.gl;

import com.mojang.blaze3d.platform.GlStateManager;
import dev.magnesium.client.gl.TextureFilters;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = GlStateManager.class, remap = false)
public abstract class GlStateManagerMixin {
	@Shadow
	private static int activeTexture;

	@Inject(method = "_texParameter(III)V", at = @At("HEAD"), cancellable = true)
	private static void magnesium$filter(int target, int name, int value, CallbackInfo ci) {
		if (TextureFilters.isRedundant(target, name, value, TextureFilters.boundTexture(activeTexture))) ci.cancel();
	}

	@Inject(method = "_bindTexture", at = @At("HEAD"))
	private static void magnesium$bind(int texture, CallbackInfo ci) {
		TextureFilters.bind(activeTexture, texture);
	}

	@Inject(method = "_pixelStore", at = @At("HEAD"), cancellable = true)
	private static void magnesium$store(int name, int value, CallbackInfo ci) {
		if (TextureFilters.isStoreRedundant(name, value)) ci.cancel();
	}

	/** Quale framebuffer e' attivo, senza chiederlo al driver: chiederlo ferma la scheda video. */
	@Inject(method = "_glBindFramebuffer(II)V", at = @At("HEAD"))
	private static void magnesium$framebuffer(int target, int framebuffer, CallbackInfo ci) {
		if (target != org.lwjgl.opengl.GL30C.GL_READ_FRAMEBUFFER) {
			TextureFilters.drawFramebuffer = framebuffer;
			TextureFilters.trackingFramebuffer = true;
		}
	}

	@Inject(method = "_deleteTexture", at = @At("HEAD"))
	private static void magnesium$delete(int texture, CallbackInfo ci) {
		TextureFilters.forget(texture);
	}

	@Inject(method = "_deleteTextures", at = @At("HEAD"))
	private static void magnesium$delete(int[] textures, CallbackInfo ci) {
		for (int texture : textures) TextureFilters.forget(texture);
	}

	@Inject(method = "_genTexture", at = @At("RETURN"))
	private static void magnesium$create(CallbackInfoReturnable<Integer> cir) {
		TextureFilters.forget(cir.getReturnValueI());
	}

	@Inject(method = "_genTextures", at = @At("RETURN"))
	private static void magnesium$create(int[] textures, CallbackInfo ci) {
		for (int texture : textures) TextureFilters.forget(texture);
	}
}
