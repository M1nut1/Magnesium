package dev.magnesium.client.lod;

import dev.magnesium.natives.Natives;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BiomeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.RandomState;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;

/** Da dove arrivano i dati: dai chunk gia' visti o, in giocatore singolo, dal generatore del mondo. */
final class FarSource {
	private FarSource() {
	}

	/** Sul thread del client. Quattro colonne per cella bastano a dare altezza e colore medi. @param step 1, 2 o 4 */
	static FarChunk fromChunk(LevelChunk chunk, int step) {
		int side = 16 / step, spread = step / 2, samples = step == 1 ? 1 : 4;
		short[] heights = new short[side * side];
		int[] colors = new int[side * side], sides = new int[side * side];
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
		int baseX = chunk.getPos().getMinBlockX(), baseZ = chunk.getPos().getMinBlockZ(), bottom = chunk.getMinBuildHeight();
		for (int cell = 0; cell < heights.length; cell++) {
			int sum = 0, count = 0, red = 0, green = 0, blue = 0, sideRed = 0, sideGreen = 0, sideBlue = 0;
			for (int i = 0; i < samples; i++) {
				int x = cell % side * step + (i & 1) * spread + spread / 2, z = cell / side * step + (i >> 1) * spread + spread / 2;
				int y = chunk.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
				if (y < bottom) continue;
				pos.set(baseX + x, y + 1, baseZ + z);
				BlockState state = chunk.getBlockState(pos);
				if (!state.is(Blocks.SNOW)) {
					pos.setY(y);
					state = chunk.getBlockState(pos);
				}
				Biome biome = chunk.getNoiseBiome(pos.getX() >> 2, y >> 2, pos.getZ() >> 2).value();
				int color = FarColors.get(state, biome, pos);
				// I lati: sotto la neve si vede il blocco su cui sta
				int sideColor = FarColors.side(state.is(Blocks.SNOW) ? chunk.getBlockState(pos.setY(y)) : state, biome, pos);
				sideRed += sideColor & 255;
				sideGreen += sideColor >> 8 & 255;
				sideBlue += sideColor >> 16 & 255;
				sum += y + 1;
				count++;
				red += color & 255;
				green += color >> 8 & 255;
				blue += color >> 16 & 255;
			}
			heights[cell] = count == 0 ? FarChunk.NOTHING : (short) Math.round((float) sum / count);
			if (count > 0) {
				colors[cell] = 0xFF000000 | blue / count << 16 | green / count << 8 | red / count;
				sides[cell] = 0xFF000000 | sideBlue / count << 16 | sideGreen / count << 8 | sideRed / count;
			}
		}
		return new FarChunk(step, true, heights, colors, sides);
	}

	/** Da un thread in secondo piano. Non crea chunk e non tocca il mondo: interroga solo il rumore. */
	static FarChunk fromGenerator(ServerLevel level, Memory memory, int chunkX, int chunkZ, int step) {
		Columns columns = memory.columns(level);
		int side = 16 / step;
		short[] heights = new short[side * side];
		int[] colors = new int[side * side], sides = new int[side * side];
		if (step <= 4 && columns.density != null) {
			columns.fine(memory, SectionPos.sectionToBlockCoord(chunkX), SectionPos.sectionToBlockCoord(chunkZ), step, heights, colors, sides);
			return new FarChunk(step, false, heights, colors, sides);
		}
		columns.previous = columns.sea + 32;
		for (int i = 0; i < heights.length; i++) {
			int x = SectionPos.sectionToBlockCoord(chunkX) + i % side * step + step / 2, z = SectionPos.sectionToBlockCoord(chunkZ) + i / side * step + step / 2;
			columns.sample(memory, x, z, step);
			heights[i] = (short) columns.height;
			colors[i] = columns.color;
			sides[i] = columns.side;
		}
		return new FarChunk(step, false, heights, colors, sides);
	}

	/**
	 * Quello che i chunk vicini hanno gia' calcolato: ognuno guarda anche un bordo di 4 blocchi. Un posto fisso per
	 * punto, 512 x 512: quando ci si allontana i valori nuovi prendono il posto dei vecchi. La usano piu' thread senza
	 * lucchetti: ogni casella si scrive in un colpo solo, e se due la calcolano insieme il risultato e' lo stesso.
	 */
	static final class Memory {
		private static final int SIDE = 512;
		private final java.util.concurrent.atomic.AtomicLongArray heights = new java.util.concurrent.atomic.AtomicLongArray(SIDE * SIDE);
		private final java.util.concurrent.atomic.AtomicReferenceArray<int[]> quarts = new java.util.concurrent.atomic.AtomicReferenceArray<>(SIDE * SIDE);

		private final ThreadLocal<Columns> columns = new ThreadLocal<>();

		/** Prepararle costa piu' di un chunk: ogni thread tiene le sue. */
		Columns columns(ServerLevel level) {
			Columns own = columns.get();
			if (own == null) columns.set(own = new Columns(level));
			return own;
		}

		private static int slot(int x, int z) {
			return (z >> 2 & SIDE - 1) * SIDE + (x >> 2 & SIDE - 1);
		}

		/** Di quale dei tanti punti che cadono in quel posto si tratta; mai 0. */
		private static int tag(int x, int z) {
			return (x >> 11 & 0x7FFF) << 16 | (z >> 11 & 0x7FFF) << 1 | 1;
		}

		float height(int x, int z) {
			long entry = heights.getPlain(slot(x, z));
			return (int) (entry >>> 32) == tag(x, z) ? Float.intBitsToFloat((int) entry) : Float.NaN;
		}

		void putHeight(int x, int z, float height) {
			heights.setOpaque(slot(x, z), (long) tag(x, z) << 32 | Float.floatToRawIntBits(height) & 0xFFFFFFFFL);
		}

		int[] quart(int x, int z) {
			int[] entry = quarts.getAcquire(slot(x, z));
			return entry != null && entry[8] == x && entry[9] == z ? entry : null;
		}

		void putQuart(int x, int z, int[] entry) {
			entry[8] = x;
			entry[9] = z;
			quarts.setRelease(slot(x, z), entry);
		}
	}

	/** Il generatore di un mondo, una colonna alla volta. Per un solo thread. */
	static final class Columns {
		private final ServerLevel level;
		private final ChunkGenerator generator;
		private final RandomState random;
		private final BiomeSource biomes;
		private final Climate.Sampler sampler;
		private final DensityFunction density;
		private final int sea, bottom;
		private int previous;
		/** Risultato dell'ultima colonna; FarChunk.NOTHING se e' vuota. */
		int height, color, side;

		Columns(ServerLevel level) {
			this.level = level;
			generator = level.getChunkSource().getGenerator();
			random = level.getChunkSource().randomState();
			biomes = generator.getBiomeSource();
			ColumnCache cache = new ColumnCache();
			sampler = cache.map(random.sampler());
			density = generator instanceof NoiseBasedChunkGenerator ? random.router().finalDensity().mapAll(cache) : null;
			sea = generator.getSeaLevel();
			bottom = level.getMinBuildHeight();
			previous = sea + 32;
		}

		/**
		 * Tutto un chunk con il dettaglio fine. Il gioco stesso calcola il rumore solo ogni 4 blocchi e ogni 8 in
		 * altezza, e in mezzo sfuma: facendo lo stesso bastano pochi punti per 256 colonne. Il resto lo fa Rust.
		 */
		void fine(Memory memory, int baseX, int baseZ, int step, short[] heights, int[] colors, int[] sides) {
			try (MemoryStack stack = MemoryStack.stackPush()) {
				long corners = stack.nmalloc(4, CORNERS * CORNERS * 4), quarts = stack.nmalloc(4, QUARTS * QUARTS * 32), out = stack.nmalloc(4, heights.length * 12);
				float hint = sea + 32;
				for (int j = 0; j < CORNERS; j++) {
					for (int i = 0; i < CORNERS; i++) {
						int x = baseX - 4 + i * 4, z = baseZ - 4 + j * 4;
						float at = memory.height(x, z);
						if (at != at) memory.putHeight(x, z, at = surfaceAt(x, z, hint));
						MemoryUtil.memPutFloat(corners + (j * CORNERS + i) * 4L, at);
						hint = i == CORNERS - 1 ? MemoryUtil.memGetFloat(corners + j * CORNERS * 4L) : at;
					}
				}
				for (int j = 0; j < QUARTS; j++) {
					for (int i = 0; i < QUARTS; i++) {
						int x = baseX - 4 + i * 4 + 2, z = baseZ - 4 + j * 4 + 2;
						long corner = corners + (j * CORNERS + i) * 4L, to = quarts + (j * QUARTS + i) * 32L;
						int[] known = memory.quart(x, z);
						if (known != null) {
							for (int k = 0; k < 8; k++) MemoryUtil.memPutInt(to + k * 4L, known[k]);
							continue;
						}
						float middle = (MemoryUtil.memGetFloat(corner) + MemoryUtil.memGetFloat(corner + 4) + MemoryUtil.memGetFloat(corner + CORNERS * 4) + MemoryUtil.memGetFloat(corner + CORNERS * 4 + 4)) / 4;
						int y = Math.max(sea, (int) Math.ceil(middle));
						Holder<Biome> biome = biomes.getNoiseBiome(x >> 2, y >> 2, z >> 2, sampler);
						BlockPos land = new BlockPos(x, Math.max(y, sea + 1), z), shore = new BlockPos(x, sea, z);
						BlockState top = surface(biome, land, sea), leaves = leaves(biome);
						boolean cold = biome.value().coldEnoughToSnow(shore);
						MemoryUtil.memPutInt(to, FarColors.get(top, biome.value(), land));
						int side = FarColors.side(top, biome.value(), land);
						// Sulle cime la neve e' spessa; altrove e' uno strato sottile sopra la terra
						if (top.is(Blocks.SNOW_BLOCK) && !isPeak(biome)) side = mix(side, FarColors.side(Blocks.DIRT.defaultBlockState(), biome.value(), land), 0.4F);
						MemoryUtil.memPutInt(to + 4, side);
						MemoryUtil.memPutInt(to + 8, FarColors.get((cold ? Blocks.ICE : Blocks.WATER).defaultBlockState(), biome.value(), shore));
						MemoryUtil.memPutInt(to + 12, FarColors.get(leaves, biome.value(), land));
						MemoryUtil.memPutInt(to + 16, FarColors.side(leaves, biome.value(), land));
						MemoryUtil.memPutInt(to + 20, FarColors.get(biome.is(BiomeTags.IS_BADLANDS) ? Blocks.TERRACOTTA.defaultBlockState() : Blocks.STONE.defaultBlockState(), biome.value(), land));
						MemoryUtil.memPutFloat(to + 24, treeDensity(biome));
						MemoryUtil.memPutInt(to + 28, treeKind(biome));
						known = new int[10];
						for (int k = 0; k < 8; k++) known[k] = MemoryUtil.memGetInt(to + k * 4L);
						memory.putQuart(x, z, known);
					}
				}
				Natives.farChunk(corners, quarts, baseX, baseZ, step, sea, out);
				for (int i = 0; i < heights.length; i++, out += 12) {
					int height = MemoryUtil.memGetInt(out);
					heights[i] = height <= bottom ? FarChunk.NOTHING : (short) height;
					colors[i] = MemoryUtil.memGetInt(out + 4);
					sides[i] = MemoryUtil.memGetInt(out + 8);
				}
			}
		}

		/** L'altezza, con la virgola, a cui il rumore passa da pieno a vuoto: si guarda solo ogni 8 blocchi. */
		private float surfaceAt(int x, int z, float hint) {
			int top = level.getMaxBuildHeight() - 8, y = Math.min(Math.floorDiv((int) hint, 8) * 8 + 8, top);
			double here = density.compute(new DensityFunction.SinglePointContext(x, y, z)), above;
			if (here > 0) {
				// Piu' in alto di quanto si pensava. Poi si sale ancora un po', per le cime staccate
				do {
					if (y >= top) return y + 1;
					y += 8;
					above = here;
					here = density.compute(new DensityFunction.SinglePointContext(x, y, z));
				} while (here > 0);
				return y - 8 + (float) (8 * above / (above - here));
			}
			while (y > bottom) {
				y -= 8;
				above = here;
				here = density.compute(new DensityFunction.SinglePointContext(x, y, z));
				if (here > 0) return y + (float) (8 * here / (here - above));
				// Sotto il mare il fondo non si vede: la profondita' esatta non serve
				if (y < sea - 24) return y;
			}
			return bottom;
		}

		/** @param step quanto e' larga la cella che questa colonna rappresenta */
		void sample(Memory memory, int x, int z, int step) {
			if (density == null) height = generator.getBaseHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, level, random);
			else {
				boolean shared = ((x | z) & 3) == 0;
				float at = shared ? memory.height(x, z) : Float.NaN;
				if (at != at) {
					// La colonna di prima e' lontana: si parte piu' in alto, per non fermarsi sul soffitto di una grotta
					int start = Math.max(previous, sea) + 16, top = level.getMaxBuildHeight() - 32;
					while (start < top && density.compute(new DensityFunction.SinglePointContext(x, start, z)) > 0) start += 24;
					at = surfaceAt(x, z, start);
					if (shared) memory.putHeight(x, z, at);
				}
				previous = Mth.ceil(at);
				// Sotto il livello del mare c'e' acqua
				height = Math.max(previous, sea);
			}
			if (height <= bottom) {
				height = FarChunk.NOTHING;
				color = side = 0;
				return;
			}
			BlockPos pos = new BlockPos(x, height, z);
			Holder<Biome> biome = biomes.getNoiseBiome(x >> 2, height >> 2, z >> 2, sampler);
			BlockState top = surface(biome, pos, sea);
			color = FarColors.get(top, biome.value(), pos);
			side = FarColors.side(top, biome.value(), pos);
			// Gli alberi non fanno parte del rumore: si aggiungono dove il bioma ne avrebbe
			float trees = height > sea ? treeDensity(biome) : 0;
			if (trees == 0) return;
			int leaves = FarColors.get(leaves(biome), biome.value(), pos);
			if (step <= 4) {
				// Una chioma ogni 4 blocchi, anche con il dettaglio massimo
				long hash = ((x & ~3 | 2) * 3129871L ^ (z & ~3 | 2) * 116129781L) * 42317861L;
				if ((hash >>> 8 & 255) < trees * 255) {
					color = side = leaves;
					height += 4 + (int) (hash >>> 20 & 3);
				}
			} else {
				color = mix(color, leaves, trees);
				side = mix(side, leaves, trees);
				height += Math.round(5 * trees);
			}
		}
	}

	private static int mix(int a, int b, float amount) {
		int result = 0xFF000000;
		for (int shift = 0; shift < 24; shift += 8) result |= (int) Mth.lerp(amount, a >> shift & 255, b >> shift & 255) << shift;
		return result;
	}

	private static BlockState surface(Holder<Biome> biome, BlockPos pos, int sea) {
		boolean cold = biome.value().coldEnoughToSnow(pos);
		if (biome.is(BiomeTags.IS_OCEAN) || biome.is(BiomeTags.IS_RIVER) || pos.getY() < sea) {
			if (pos.getY() <= sea) return (cold ? Blocks.ICE : Blocks.WATER).defaultBlockState();
		}
		if (cold) return Blocks.SNOW_BLOCK.defaultBlockState();
		if (biome.is(BiomeTags.IS_BADLANDS)) return (pos.getY() > 75 ? Blocks.TERRACOTTA : Blocks.RED_SAND).defaultBlockState();
		if (biome.is(Biomes.DESERT) || biome.is(BiomeTags.IS_BEACH)) return Blocks.SAND.defaultBlockState();
		if (biome.is(Biomes.STONY_PEAKS) || biome.is(Biomes.STONY_SHORE)) return Blocks.STONE.defaultBlockState();
		if (biome.is(Biomes.WINDSWEPT_GRAVELLY_HILLS)) return Blocks.GRAVEL.defaultBlockState();
		if (biome.is(Biomes.MUSHROOM_FIELDS)) return Blocks.MYCELIUM.defaultBlockState();
		return Blocks.GRASS_BLOCK.defaultBlockState();
	}

	private static boolean isPeak(Holder<Biome> biome) {
		return biome.is(Biomes.FROZEN_PEAKS) || biome.is(Biomes.JAGGED_PEAKS) || biome.is(Biomes.SNOWY_SLOPES) || biome.is(Biomes.GROVE) || biome.is(Biomes.ICE_SPIKES);
	}

	private static final int CORNERS = 7, QUARTS = 6;

	/** Che forma hanno gli alberi: i numeri sono quelli di rust/src/lod.rs. */
	private static int treeKind(Holder<Biome> biome) {
		if (biome.is(BiomeTags.IS_TAIGA) || biome.is(Biomes.GROVE)) return 1;
		if (biome.is(Biomes.DARK_FOREST) || biome.is(Biomes.SWAMP) || biome.is(Biomes.MANGROVE_SWAMP)) return 2;
		if (biome.is(BiomeTags.IS_JUNGLE)) return 3;
		return biome.is(BiomeTags.IS_SAVANNA) ? 4 : 0;
	}

	private static float treeDensity(Holder<Biome> biome) {
		if (biome.is(Biomes.DARK_FOREST)) return 0.9F;
		if (biome.is(BiomeTags.IS_JUNGLE)) return 0.8F;
		if (biome.is(BiomeTags.IS_FOREST)) return 0.6F;
		if (biome.is(BiomeTags.IS_TAIGA)) return 0.5F;
		if (biome.is(Biomes.SWAMP) || biome.is(Biomes.MANGROVE_SWAMP)) return 0.3F;
		if (biome.is(BiomeTags.IS_SAVANNA)) return 0.08F;
		return 0;
	}

	private static BlockState leaves(Holder<Biome> biome) {
		if (biome.is(BiomeTags.IS_JUNGLE)) return Blocks.JUNGLE_LEAVES.defaultBlockState();
		if (biome.is(BiomeTags.IS_TAIGA)) return Blocks.SPRUCE_LEAVES.defaultBlockState();
		if (biome.is(BiomeTags.IS_SAVANNA)) return Blocks.ACACIA_LEAVES.defaultBlockState();
		if (biome.is(Biomes.DARK_FOREST)) return Blocks.DARK_OAK_LEAVES.defaultBlockState();
		return Blocks.OAK_LEAVES.defaultBlockState();
	}
}
