package dev.magnesium.mixin.client.leaves;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.magnesium.client.leaves.Leaves;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/** La stessa domanda del vetro: la fanno sia vanilla sia Embeddium, e vale per le foglie di qualunque mod. */
@Mixin(BlockBehaviour.BlockStateBase.class)
public abstract class LeavesStateMixin {
	@Shadow
	protected abstract BlockState asState();

	@ModifyReturnValue(method = "skipRendering", at = @At("RETURN"))
	private boolean magnesium$betweenLeaves(boolean skip, BlockState neighbour, Direction side) {
		return skip || Leaves.hides(asState(), neighbour);
	}
}
