package dev.magnesium.mixin.client.leaves;

import dev.magnesium.client.leaves.Leaves;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LeavesBlock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Block.class)
public abstract class LeavesBlockMixin implements Leaves.Kind {
	@Unique
	private boolean magnesium$leaves;

	@Inject(method = "<init>", at = @At("RETURN"))
	private void magnesium$init(CallbackInfo ci) {
		magnesium$leaves = (Object) this instanceof LeavesBlock;
	}

	@Inject(method = "<clinit>", at = @At("RETURN"))
	private static void magnesium$supported(CallbackInfo ci) {
		Leaves.supported = true;
	}

	@Override
	public boolean magnesium$isLeaves() {
		return magnesium$leaves;
	}

	@Override
	public void magnesium$setLeaves(boolean leaves) {
		magnesium$leaves = leaves;
	}
}
