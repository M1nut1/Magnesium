package dev.magnesium.mixin.client;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.magnesium.client.OcclusionCuller;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderDispatcher;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Nel dispatcher e non in LevelRenderer, perche' Embeddium sostituisce il ciclo di LevelRenderer col suo. */
@Mixin(BlockEntityRenderDispatcher.class)
public abstract class BlockEntityCullingMixin {
	@Shadow
	public abstract <E extends BlockEntity> BlockEntityRenderer<E> getRenderer(E blockEntity);

	@Inject(method = "render", at = @At("HEAD"), cancellable = true)
	private <E extends BlockEntity> void magnesium$cull(E blockEntity, float partialTick, PoseStack pose, MultiBufferSource buffers, CallbackInfo ci) {
		BlockEntityRenderer<E> renderer = getRenderer(blockEntity);
		if (renderer != null && OcclusionCuller.isHidden(blockEntity, renderer.shouldRenderOffScreen(blockEntity))) ci.cancel();
	}
}
