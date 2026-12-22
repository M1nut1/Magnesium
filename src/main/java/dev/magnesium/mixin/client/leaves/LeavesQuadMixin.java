package dev.magnesium.mixin.client.leaves;

import dev.magnesium.client.leaves.Leaves;
import net.minecraft.client.renderer.block.model.BakedQuad;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(BakedQuad.class)
public abstract class LeavesQuadMixin implements Leaves.TwoSided {
	@Unique
	private volatile BakedQuad magnesium$back;

	@Override
	public BakedQuad magnesium$getBack() {
		return magnesium$back;
	}

	@Override
	public void magnesium$setBack(BakedQuad back) {
		magnesium$back = back;
	}
}
