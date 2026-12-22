package dev.magnesium.mixin.client;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.magnesium.client.leaves.Leaves;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Con la grafica Fancy vanilla disegna tutte le facce delle foglie, anche in mezzo alla chioma. Qui si saltano solo
 * quelle fra due blocchi gia' circondati da altre foglie: il primo strato, quello che si intravede dai buchi, resta.
 */
@Mixin(Block.class)
public abstract class LeavesMixin {
	@ModifyReturnValue(method = "shouldRenderFace", at = @At("RETURN"))
	private static boolean magnesium$insideTree(boolean visible, BlockState state, BlockGetter level, BlockPos pos, Direction face, BlockPos neighbour) {
		return visible && (Leaves.getMode() != Leaves.Mode.OFF || !(state.getBlock() instanceof LeavesBlock) || !(level.getBlockState(neighbour).getBlock() instanceof LeavesBlock)
				|| !magnesium$surrounded(level, pos) || !magnesium$surrounded(level, neighbour));
	}

	@Unique
	private static boolean magnesium$surrounded(BlockGetter level, BlockPos pos) {
		BlockPos.MutableBlockPos around = new BlockPos.MutableBlockPos();
		for (Direction side : Direction.values()) {
			BlockState state = level.getBlockState(around.setWithOffset(pos, side));
			if (!(state.getBlock() instanceof LeavesBlock) && !state.isSolidRender(level, around)) return false;
		}
		return true;
	}
}
