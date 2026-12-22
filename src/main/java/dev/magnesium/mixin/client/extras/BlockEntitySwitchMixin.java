package dev.magnesium.mixin.client.extras;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.magnesium.client.options.ExtraEffects;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderDispatcher;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(BlockEntityRenderDispatcher.class)
public abstract class BlockEntitySwitchMixin {
	@Inject(method = "render", at = @At("HEAD"), cancellable = true)
	private void magnesium$hide(BlockEntity entity, float partialTick, PoseStack pose, MultiBufferSource buffers, CallbackInfo ci) {
		if (ExtraEffects.isHidden(entity)) ci.cancel();
	}
}
