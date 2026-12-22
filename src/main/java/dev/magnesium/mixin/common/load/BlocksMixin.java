package dev.magnesium.mixin.common.load;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.magnesium.common.BlockStateCaches;
import net.minecraft.core.IdMapper;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

@Mixin(Blocks.class)
public abstract class BlocksMixin {
	@WrapOperation(method = "rebuildCache", at = @At(value = "INVOKE", target = "Lnet/minecraft/core/IdMapper;forEach(Ljava/util/function/Consumer;)V"))
	private static void magnesium$rebuild(IdMapper<BlockState> registry, Consumer<BlockState> initCache, Operation<Void> original) {
		List<BlockState> states = new ArrayList<>(registry.size());
		for (BlockState state : registry) states.add(state);
		BlockStateCaches.build(states);
	}
}
