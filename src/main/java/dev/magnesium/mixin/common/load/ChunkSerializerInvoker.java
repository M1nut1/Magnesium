package dev.magnesium.mixin.common.load;

import com.mojang.serialization.Codec;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.PalettedContainer;
import net.minecraft.world.level.chunk.PalettedContainerRO;
import net.minecraft.world.level.chunk.storage.ChunkSerializer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(ChunkSerializer.class)
public interface ChunkSerializerInvoker {
	@Invoker("makeBiomeCodec")
	static Codec<PalettedContainerRO<Holder<Biome>>> magnesium$makeBiomeCodec(Registry<Biome> registry) {
		throw new AssertionError();
	}

	@Accessor("BLOCK_STATE_CODEC")
	static Codec<PalettedContainer<BlockState>> magnesium$getBlockStateCodec() {
		throw new AssertionError();
	}
}
