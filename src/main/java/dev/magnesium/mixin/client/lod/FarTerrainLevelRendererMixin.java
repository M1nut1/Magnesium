package dev.magnesium.mixin.client.lod;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.magnesium.client.lod.FarTerrain;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LevelRenderer.class)
public abstract class FarTerrainLevelRendererMixin {
	@Inject(method = "renderLevel", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/LevelRenderer;renderChunkLayer(Lnet/minecraft/client/renderer/RenderType;Lcom/mojang/blaze3d/vertex/PoseStack;DDDLorg/joml/Matrix4f;)V", ordinal = 0))
	private void magnesium$far(PoseStack pose, float partialTick, long nanos, boolean outline, Camera camera, GameRenderer gameRenderer, LightTexture light, Matrix4f projection, CallbackInfo ci) {
		FarTerrain.render(pose.last().pose(), projection, camera.getPosition(), gameRenderer.getDepthFar());
	}

	@Inject(method = "onResourceManagerReload", at = @At("HEAD"))
	private void magnesium$reload(CallbackInfo ci) {
		FarTerrain.onResourcesReloaded();
	}
}
