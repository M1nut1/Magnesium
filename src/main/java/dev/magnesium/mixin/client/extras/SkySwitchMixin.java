package dev.magnesium.mixin.client.extras;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexBuffer;
import dev.magnesium.client.options.Extra;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.core.particles.ParticleOptions;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Slice;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LevelRenderer.class)
public abstract class SkySwitchMixin {
	private static final String SKY = "renderSky(Lcom/mojang/blaze3d/vertex/PoseStack;Lorg/joml/Matrix4f;FLnet/minecraft/client/Camera;ZLjava/lang/Runnable;)V";

	@WrapWithCondition(method = SKY, at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/VertexBuffer;drawWithShader(Lorg/joml/Matrix4f;Lorg/joml/Matrix4f;Lnet/minecraft/client/renderer/ShaderInstance;)V", ordinal = 0))
	private boolean magnesium$sky(VertexBuffer buffer, Matrix4f pose, Matrix4f projection, ShaderInstance shader) {
		return Extra.SKY.isOn();
	}

	@Inject(method = "renderEndSky", at = @At("HEAD"), cancellable = true)
	private void magnesium$endSky(PoseStack pose, CallbackInfo ci) {
		if (Extra.SKY.isOff()) ci.cancel();
	}

	@ModifyExpressionValue(method = SKY, at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/ClientLevel;getStarBrightness(F)F"))
	private float magnesium$stars(float brightness) {
		return Extra.STARS.isOn() ? brightness : 0;
	}

	@ModifyExpressionValue(method = SKY, at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/DimensionSpecialEffects;getSunriseColor(FF)[F"))
	private float[] magnesium$sunrise(float[] color) {
		return Extra.SUN_MOON.isOn() ? color : null;
	}

	@WrapOperation(method = SKY, at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/BufferUploader;drawWithShader(Lcom/mojang/blaze3d/vertex/BufferBuilder$RenderedBuffer;)V"),
			slice = @Slice(from = @At(value = "FIELD", target = "Lnet/minecraft/client/renderer/LevelRenderer;SUN_LOCATION:Lnet/minecraft/resources/ResourceLocation;")))
	private void magnesium$sunAndMoon(BufferBuilder.RenderedBuffer buffer, Operation<Void> original) {
		if (Extra.SUN_MOON.isOn()) original.call(buffer);
		else buffer.release();
	}

	@Inject(method = "renderSnowAndRain", at = @At("HEAD"), cancellable = true)
	private void magnesium$weather(LightTexture light, float partialTick, double x, double y, double z, CallbackInfo ci) {
		if (Extra.WEATHER.isOff()) ci.cancel();
	}

	@WrapWithCondition(method = "tickRain", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/ClientLevel;addParticle(Lnet/minecraft/core/particles/ParticleOptions;DDDDDD)V"))
	private boolean magnesium$splash(ClientLevel level, ParticleOptions particle, double x, double y, double z, double dx, double dy, double dz) {
		return Extra.RAIN_SPLASH.isOn();
	}
}
