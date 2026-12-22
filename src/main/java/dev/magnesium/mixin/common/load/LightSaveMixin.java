package dev.magnesium.mixin.common.load;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.level.chunk.DataLayer;
import net.minecraft.world.level.chunk.storage.ChunkSerializer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Salvare non deve riempire di nuovo le sezioni tenute come un solo numero. */
@Mixin(ChunkSerializer.class)
public abstract class LightSaveMixin {
	@WrapOperation(method = "write", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/chunk/DataLayer;getData()[B"))
	private static byte[] magnesium$keepCompact(DataLayer layer, Operation<byte[]> original) {
		return original.call(layer.isDefinitelyHomogenous() ? layer.copy() : layer);
	}
}
