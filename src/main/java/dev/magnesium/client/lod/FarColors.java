package dev.magnesium.client.lod;

import net.minecraft.client.Minecraft;
import net.minecraft.client.color.block.BlockColors;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.ColorResolver;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.lighting.LevelLightEngine;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.material.MapColor;
import net.minecraftforge.client.extensions.common.IClientFluidTypeExtensions;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Il colore medio di un blocco visto dall'alto, preso dalla sua texture: funziona anche con mod e resource pack. */
final class FarColors {
	/** @param tint indice per BlockColors, -1 se il blocco non si colora col bioma */
	private record Average(int rgb, int tint) {
	}

	private static final Map<BlockState, Average> CACHE = new ConcurrentHashMap<>(), SIDES = new ConcurrentHashMap<>();

	private FarColors() {
	}

	static void clear() {
		CACHE.clear();
		SIDES.clear();
	}

	/** @return 0xFFBBGGRR, l'ordine dei vertici */
	static int get(BlockState state, Biome biome, BlockPos pos) {
		return get(state, biome, pos, false);
	}

	/** Il colore medio di una faccia di lato (per le pareti del terreno lontano). */
	static int side(BlockState state, Biome biome, BlockPos pos) {
		return get(state, biome, pos, true);
	}

	private static int get(BlockState state, Biome biome, BlockPos pos, boolean side) {
		FluidState fluid = state.getFluidState();
		if (fluid.is(Fluids.WATER) || fluid.is(Fluids.FLOWING_WATER)) state = Blocks.WATER.defaultBlockState();
		Average average = side ? SIDES.computeIfAbsent(state, FarColors::sideAverage) : CACHE.computeIfAbsent(state, FarColors::average);
		int rgb = average.rgb;
		if (average.tint >= 0) {
			BlockColors colors = Minecraft.getInstance().getBlockColors();
			int tint;
			try {
				tint = colors.getColor(state, new OneBiome(biome, state), pos, average.tint);
			} catch (RuntimeException e) {
				// Una mod che si aspetta un mondo vero
				tint = -1;
			}
			if (tint != -1) rgb = multiply(rgb, tint);
		}
		return 0xFF000000 | (rgb & 255) << 16 | rgb & 0xFF00 | rgb >> 16 & 255;
	}

	private static int multiply(int a, int b) {
		return (a >> 16 & 255) * (b >> 16 & 255) / 255 << 16 | (a >> 8 & 255) * (b >> 8 & 255) / 255 << 8 | (a & 255) * (b & 255) / 255;
	}

	private static Average average(BlockState state) {
		return average(state, Direction.UP);
	}

	private static Average sideAverage(BlockState state) {
		return average(state, Direction.NORTH);
	}

	private static Average average(BlockState state, Direction face) {
		try {
			TextureAtlasSprite sprite;
			int tint = -1;
			float shade = 1;
			if (state.is(Blocks.WATER)) {
				sprite = Minecraft.getInstance().getTextureAtlas(net.minecraft.world.inventory.InventoryMenu.BLOCK_ATLAS).apply(IClientFluidTypeExtensions.of(Fluids.WATER).getStillTexture());
				tint = 0;
				// E' trasparente: si vede un po' del fondo scuro
				shade = 0.85F;
			} else {
				BakedModel model = Minecraft.getInstance().getBlockRenderer().getBlockModel(state);
				List<BakedQuad> quads = model.getQuads(state, face, RandomSource.create(42));
				if (quads.isEmpty()) sprite = model.getParticleIcon();
				else {
					sprite = quads.get(0).getSprite();
					tint = quads.get(0).getTintIndex();
				}
				// Nelle foglie tra un pixel e l'altro si vede l'ombra
				if (!state.canOcclude()) shade = 0.8F;
			}
			long red = 0, green = 0, blue = 0, count = 0;
			for (int x = 0; x < sprite.contents().width(); x++) {
				for (int y = 0; y < sprite.contents().height(); y++) {
					int color = sprite.getPixelRGBA(0, x, y);
					if ((color >>> 24) < 32) continue;
					red += color & 255;
					green += color >> 8 & 255;
					blue += color >> 16 & 255;
					count++;
				}
			}
			if (count > 0) return new Average((int) (red * shade / count) << 16 | (int) (green * shade / count) << 8 | (int) (blue * shade / count), tint);
		} catch (RuntimeException e) {
			// Modelli particolari di altre mod: basta il colore della mappa
		}
		MapColor color = state.getBlock().defaultMapColor();
		return new Average(color.col, -1);
	}

	/** Il minimo che serve a BlockColors: un solo bioma ovunque, senza sfumature. */
	private record OneBiome(Biome biome, BlockState state) implements BlockAndTintGetter {
		@Override
		public float getShade(Direction direction, boolean shade) {
			return 1;
		}

		@Override
		public LevelLightEngine getLightEngine() {
			return Minecraft.getInstance().level.getLightEngine();
		}

		@Override
		public int getBlockTint(BlockPos pos, ColorResolver resolver) {
			return resolver.getColor(biome, pos.getX(), pos.getZ());
		}

		@Override
		public BlockEntity getBlockEntity(BlockPos pos) {
			return null;
		}

		@Override
		public BlockState getBlockState(BlockPos pos) {
			return state;
		}

		@Override
		public FluidState getFluidState(BlockPos pos) {
			return state.getFluidState();
		}

		@Override
		public int getHeight() {
			return 384;
		}

		@Override
		public int getMinBuildHeight() {
			return -64;
		}
	}
}
