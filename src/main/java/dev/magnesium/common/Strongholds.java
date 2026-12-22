package dev.magnesium.common;

import dev.magnesium.MagnesiumConfig;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.levelgen.structure.placement.ConcentricRingsStructurePlacement;
import net.minecraftforge.fml.loading.FMLPaths;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Le posizioni delle 128 fortezze dipendono solo dal seme e dal generatore, ma vanilla le cerca a ogni apertura
 * del mondo: 400 mila biomi. Qui si cercano una volta e si scrivono in un file.
 */
public final class Strongholds {
	private static final int SAMPLES = 96;

	private Strongholds() {
	}

	/** Riconosce il generatore: parametri, biomi possibili e clima in punti sparsi. Se cambia qualcosa, si ricalcola. */
	public static Path file(ConcentricRingsStructurePlacement placement, BiomeSource biomes, Climate.Sampler sampler, long seed) {
		long hash = mix(seed, placement.distance() * 31L + placement.spread());
		hash = mix(hash, placement.count());
		HolderSet<Biome> preferred = placement.preferredBiomes();
		hash = mix(hash, names(preferred.stream().toList()));
		hash = mix(hash, names(biomes.possibleBiomes()));
		RandomSource random = RandomSource.create(seed);
		for (int i = 0; i < SAMPLES; i++) {
			int x = random.nextInt(12000) - 6000, z = random.nextInt(12000) - 6000;
			Climate.TargetPoint climate = sampler.sample(x, 0, z);
			hash = mix(hash, climate.temperature() * 31 + climate.humidity());
			hash = mix(hash, climate.continentalness() * 31 + climate.erosion());
			hash = mix(hash, climate.weirdness() * 31 + climate.depth());
			hash = mix(hash, name(biomes.getNoiseBiome(x, 0, z, sampler)));
		}
		return FMLPaths.GAMEDIR.get().resolve(".magnesium").resolve("strongholds").resolve(Long.toHexString(hash) + ".bin");
	}

	private static long mix(long hash, long value) {
		hash = (hash ^ value) * 0x9E3779B97F4A7C15L;
		return hash ^ hash >>> 32;
	}

	private static long name(Holder<Biome> biome) {
		return biome.unwrapKey().map(key -> key.location().toString().hashCode()).orElse(0);
	}

	/** Indipendente dall'ordine, che fra due avvii puo' cambiare. */
	private static long names(Iterable<Holder<Biome>> biomes) {
		long sum = 0;
		for (Holder<Biome> biome : biomes) sum += mix(7, name(biome));
		return sum;
	}

	public static List<ChunkPos> read(Path file, int count) {
		try {
			if (!Files.exists(file)) return null;
			ByteBuffer data = ByteBuffer.wrap(Files.readAllBytes(file));
			if (data.remaining() != count * 8) return null;
			List<ChunkPos> result = new ArrayList<>(count);
			while (data.hasRemaining()) result.add(new ChunkPos(data.getLong()));
			return result;
		} catch (IOException e) {
			return null;
		}
	}

	public static void write(Path file, List<ChunkPos> positions) {
		ByteBuffer data = ByteBuffer.allocate(positions.size() * 8);
		for (ChunkPos pos : positions) data.putLong(pos.toLong());
		try {
			Files.createDirectories(file.getParent());
			Path temporary = file.resolveSibling(file.getFileName() + ".tmp");
			Files.write(temporary, data.array());
			Files.move(temporary, file, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
		} catch (IOException e) {
			MagnesiumConfig.LOGGER.warn("Could not save stronghold positions: {}", e.toString());
		}
	}
}
