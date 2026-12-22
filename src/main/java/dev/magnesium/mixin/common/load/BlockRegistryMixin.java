package dev.magnesium.mixin.common.load;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import dev.magnesium.common.BlockStateCaches;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.ArrayList;
import java.util.List;

@Mixin(targets = "net.minecraftforge.registries.GameData$BlockCallbacks", remap = false)
public abstract class BlockRegistryMixin {
	@WrapOperation(method = "onBake", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/state/BlockState;initCache()V", remap = true))
	private void magnesium$collect(BlockState state, Operation<Void> original, @Share("states") LocalRef<List<BlockState>> states) {
		if (states.get() == null) states.set(new ArrayList<>(32768));
		states.get().add(state);
	}

	@Inject(method = "onBake", at = @At("RETURN"))
	private void magnesium$build(CallbackInfo ci, @Share("states") LocalRef<List<BlockState>> states) {
		if (states.get() != null) BlockStateCaches.build(states.get());
	}
}
