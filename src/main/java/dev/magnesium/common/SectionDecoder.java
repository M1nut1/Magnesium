package dev.magnesium.common;

import com.google.common.collect.MapMaker;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import dev.magnesium.mixin.common.load.ChunkSerializerInvoker;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.PalettedContainer;
import net.minecraft.world.level.chunk.PalettedContainerRO;

import java.util.Map;

/**
 * Il grosso della lettura di un chunk e' decodificarne blocchi e biomi e contarli: dipende solo dai dati letti, e
 * qui lo fanno in anticipo gli altri core. Il resto, che tocca il mondo, lo fa vanilla sul thread del server, e
 * quando arriva a una sezione la trova pronta. Se una sezione ha errori la decodifica e la segnala vanilla.
 */
public final class SectionDecoder {
	/** Per identita' del pezzo di NBT; se il chunk non si usa piu', si libera da solo. */
	private static final Map<CompoundTag, LevelChunkSection> BLOCKS = new MapMaker().weakKeys().makeMap();
	private static final Map<CompoundTag, PalettedContainerRO<Holder<Biome>>> BIOMES = new MapMaker().weakKeys().makeMap();
	/** Fra quando vanilla chiede i blocchi e quando crea la sezione. */
	private static final ThreadLocal<LevelChunkSection> CURRENT = new ThreadLocal<>();

	private SectionDecoder() {
	}

	/** Da un thread qualsiasi. */
	public static void decode(ServerLevel level, CompoundTag chunk) {
		try {
			Codec<PalettedContainerRO<Holder<Biome>>> biomeCodec = ChunkSerializerInvoker.magnesium$makeBiomeCodec(level.registryAccess().registryOrThrow(Registries.BIOME));
			ListTag sections = chunk.getList("sections", Tag.TAG_COMPOUND);
			for (int i = 0; i < sections.size(); i++) {
				CompoundTag section = sections.getCompound(i);
				if (!section.contains("block_states", Tag.TAG_COMPOUND) || !section.contains("biomes", Tag.TAG_COMPOUND)) continue;
				CompoundTag blocksTag = section.getCompound("block_states"), biomesTag = section.getCompound("biomes");
				DataResult<PalettedContainer<BlockState>> blocks = ChunkSerializerInvoker.magnesium$getBlockStateCodec().parse(NbtOps.INSTANCE, blocksTag);
				DataResult<PalettedContainerRO<Holder<Biome>>> biomes = biomeCodec.parse(NbtOps.INSTANCE, biomesTag);
				if (blocks.error().isPresent() || biomes.error().isPresent()) continue;
				PalettedContainerRO<Holder<Biome>> decodedBiomes = biomes.result().orElseThrow();
				BIOMES.put(biomesTag, decodedBiomes);
				BLOCKS.put(blocksTag, new LevelChunkSection(blocks.result().orElseThrow(), decodedBiomes));
			}
		} catch (RuntimeException ignored) {
			// Dati strani: ci pensa vanilla, con i suoi messaggi
		}
	}

	public static PalettedContainer<BlockState> takeBlocks(Object tag) {
		LevelChunkSection section = tag instanceof CompoundTag compound ? BLOCKS.remove(compound) : null;
		CURRENT.set(section);
		return section == null ? null : section.getStates();
	}

	public static PalettedContainerRO<Holder<Biome>> takeBiomes(Object tag) {
		return tag instanceof CompoundTag compound ? BIOMES.remove(compound) : null;
	}

	/** @return la sezione gia' contata, se e' fatta proprio di questi due pezzi */
	public static LevelChunkSection takeSection(PalettedContainer<BlockState> blocks, PalettedContainerRO<Holder<Biome>> biomes) {
		LevelChunkSection section = CURRENT.get();
		CURRENT.remove();
		return section != null && section.getStates() == blocks && section.getBiomes() == biomes ? section : null;
	}
}
