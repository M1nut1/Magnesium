package dev.magnesium.mixin.common.load;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.DynamicOps;
import dev.magnesium.common.SectionDecoder;
import dev.magnesium.common.StateCodec;
import net.minecraft.core.Holder;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.PalettedContainer;
import net.minecraft.world.level.chunk.PalettedContainerRO;
import net.minecraft.world.level.chunk.storage.ChunkSerializer;
import net.minecraft.world.level.levelgen.Heightmap;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

import java.util.Set;

@Mixin(ChunkSerializer.class)
public abstract class ChunkSerializerMixin {
	@ModifyArg(method = "<clinit>", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/chunk/PalettedContainer;codecRW(Lnet/minecraft/core/IdMap;Lcom/mojang/serialization/Codec;Lnet/minecraft/world/level/chunk/PalettedContainer$Strategy;Ljava/lang/Object;)Lcom/mojang/serialization/Codec;"), index = 1)
	private static Codec<BlockState> magnesium$remember(Codec<BlockState> states) {
		return new StateCodec(states);
	}

	@WrapOperation(method = "read", at = @At(value = "INVOKE", target = "Lcom/mojang/serialization/Codec;parse(Lcom/mojang/serialization/DynamicOps;Ljava/lang/Object;)Lcom/mojang/serialization/DataResult;", ordinal = 0, remap = false))
	private static DataResult<?> magnesium$blocks(Codec<?> codec, DynamicOps<?> ops, Object tag, Operation<DataResult<?>> original) {
		PalettedContainer<BlockState> ready = SectionDecoder.takeBlocks(tag);
		return ready != null ? DataResult.success(ready) : original.call(codec, ops, tag);
	}

	@WrapOperation(method = "read", at = @At(value = "INVOKE", target = "Lcom/mojang/serialization/Codec;parse(Lcom/mojang/serialization/DynamicOps;Ljava/lang/Object;)Lcom/mojang/serialization/DataResult;", ordinal = 1, remap = false))
	private static DataResult<?> magnesium$biomes(Codec<?> codec, DynamicOps<?> ops, Object tag, Operation<DataResult<?>> original) {
		PalettedContainerRO<Holder<Biome>> ready = SectionDecoder.takeBiomes(tag);
		return ready != null ? DataResult.success(ready) : original.call(codec, ops, tag);
	}

	@WrapOperation(method = "read", at = @At(value = "NEW", target = "(Lnet/minecraft/world/level/chunk/PalettedContainer;Lnet/minecraft/world/level/chunk/PalettedContainerRO;)Lnet/minecraft/world/level/chunk/LevelChunkSection;"))
	private static LevelChunkSection magnesium$section(PalettedContainer<BlockState> blocks, PalettedContainerRO<Holder<Biome>> biomes, Operation<LevelChunkSection> original) {
		LevelChunkSection ready = SectionDecoder.takeSection(blocks, biomes);
		return ready != null ? ready : original.call(blocks, biomes);
	}

	/** Di solito le mappe di altezza sono tutte nel file: vanilla scandisce lo stesso il chunk, per niente. */
	@WrapOperation(method = "read", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/levelgen/Heightmap;primeHeightmaps(Lnet/minecraft/world/level/chunk/ChunkAccess;Ljava/util/Set;)V"))
	private static void magnesium$onlyMissing(ChunkAccess chunk, Set<Heightmap.Types> missing, Operation<Void> original) {
		if (!missing.isEmpty()) original.call(chunk, missing);
	}
}
