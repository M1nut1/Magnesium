package dev.magnesium.mixin.client;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.magnesium.client.RenderScale;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Solo il mondo: scritte, menu e inventario restano alla risoluzione piena. */
@Mixin(GameRenderer.class)
public abstract class RenderScaleMixin {
	@WrapOperation(method = "render", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/GameRenderer;renderLevel(FJLcom/mojang/blaze3d/vertex/PoseStack;)V"))
	private void magnesium$scale(GameRenderer renderer, float partialTick, long time, PoseStack poses, Operation<Void> original) {
		boolean scaled = RenderScale.begin();
		try {
			original.call(renderer, partialTick, time, poses);
		} finally {
			if (scaled) RenderScale.end();
		}
	}
}
