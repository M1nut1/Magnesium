package dev.magnesium.mixin.client.leaves;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.magnesium.client.leaves.Leaves;
import net.minecraft.client.renderer.block.ModelBlockRenderer;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ModelBlockRenderer.class)
public abstract class LeavesModelMixin {
	@Shadow
	protected abstract void putQuadData(BlockAndTintGetter level, BlockState state, BlockPos pos, VertexConsumer consumer, PoseStack.Pose pose, BakedQuad quad,
			float b0, float b1, float b2, float b3, int l0, int l1, int l2, int l3, int overlay);

	/** Dopo ogni faccia di fuori delle foglie anche il suo retro, con la stessa luce. */
	@Inject(method = "putQuadData", at = @At("RETURN"))
	private void magnesium$back(BlockAndTintGetter level, BlockState state, BlockPos pos, VertexConsumer consumer, PoseStack.Pose pose, BakedQuad quad,
			float b0, float b1, float b2, float b3, int l0, int l1, int l2, int l3, int overlay, CallbackInfo ci) {
		if (!Leaves.showsBacks(state)) return;
		BakedQuad back = Leaves.back(quad, true);
		if (back != null) putQuadData(level, state, pos, consumer, pose, back, b0, b3, b2, b1, l0, l3, l2, l1, overlay);
	}
}
