package dev.magnesium.mixin.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.magnesium.client.Toggles;
import dev.magnesium.client.model.CubeGeometry;
import dev.magnesium.client.model.CubeWriter;
import net.minecraft.client.model.geom.ModelPart;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ModelPart.Cube.class)
public abstract class CubeMixin {
	@Unique
	private CubeGeometry magnesium$geometry;
	@Unique
	private boolean magnesium$recorded;

	@Shadow
	public abstract void compile(PoseStack.Pose pose, VertexConsumer consumer, int light, int overlay, float red, float green, float blue, float alpha);

	@Inject(method = "compile", at = @At("HEAD"), cancellable = true)
	private void magnesium$compile(PoseStack.Pose pose, VertexConsumer consumer, int light, int overlay, float red, float green, float blue, float alpha, CallbackInfo ci) {
		if (!Toggles.plain() || !(consumer instanceof CubeWriter writer) || !RenderSystem.isOnRenderThread()) return;
		if (!magnesium$recorded) {
			magnesium$recorded = true;
			CubeGeometry.Recorder recorder = new CubeGeometry.Recorder();
			compile(new PoseStack().last(), recorder, 0, 0, 1, 1, 1, 1);
			magnesium$geometry = recorder.finish();
		}
		if (magnesium$geometry != null && writer.magnesium$writeCube(magnesium$geometry, pose.pose(), pose.normal(), light, overlay, red, green, blue, alpha)) {
			ci.cancel();
		}
	}
}
