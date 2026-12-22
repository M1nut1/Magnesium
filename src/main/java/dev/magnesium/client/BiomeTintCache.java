package dev.magnesium.client;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ColorResolver;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;

import java.lang.invoke.MethodHandles;
import java.lang.invoke.VarHandle;
import java.util.Arrays;
import java.util.concurrent.atomic.AtomicReferenceArray;

/**
 * Con la sfumatura al massimo vanilla legge 225 biomi per ogni blocco colorato, e i blocchi vicini rileggono
 * quasi tutti gli stessi. Qui il colore grezzo di ogni colonna viene letto una volta sola e poi sommato:
 * il risultato e' identico bit per bit.
 *
 * Dove il bioma non cambia in verticale (quasi sempre, in superficie) il colore vale per tutti i 16 blocchi
 * d'altezza della sezione. Altrimenti si ricade su uno strato separato per ogni quota.
 *
 * Usata in parallelo dai thread che costruiscono i chunk. Niente lock: due thread possono al massimo
 * calcolare lo stesso valore due volte.
 */
public final class BiomeTintCache {
	private static final VarHandle KNOWN = MethodHandles.arrayElementVarHandle(boolean[].class);
	private static final int SLOTS = 4096;
	private static final int EMPTY = -1;
	private static final int MIXED = -2;

	private static final class Layer {
		final ColorResolver resolver;
		final int chunkX, y, chunkZ;
		final boolean wholeSection;
		final int[] colors = new int[256];
		/** Solo per le sezioni: bioma di ogni colonna di quarti, null se cambia in verticale. Bordi inclusi. */
		final Biome[] columns;
		final boolean[] columnKnown;

		Layer(ColorResolver resolver, int chunkX, int y, int chunkZ, boolean wholeSection) {
			this.resolver = resolver;
			this.chunkX = chunkX;
			this.y = y;
			this.chunkZ = chunkZ;
			this.wholeSection = wholeSection;
			this.columns = wholeSection ? new Biome[36] : null;
			this.columnKnown = wholeSection ? new boolean[36] : null;
			Arrays.fill(colors, EMPTY);
		}
	}

	private final AtomicReferenceArray<Layer> layers = new AtomicReferenceArray<>(SLOTS);

	private Layer layer(ColorResolver resolver, int chunkX, int y, int chunkZ, boolean wholeSection) {
		int hash = (chunkX * 31 + chunkZ) * 0x9E3779B1 + y * 0x85EBCA6B + System.identityHashCode(resolver) + (wholeSection ? 0x5BD1E995 : 0);
		int slot = (hash ^ hash >>> 15) & SLOTS - 1;
		Layer layer = layers.get(slot);
		if (layer == null || layer.chunkX != chunkX || layer.chunkZ != chunkZ || layer.y != y
				|| layer.resolver != resolver || layer.wholeSection != wholeSection) {
			// Va pubblicato ancora vuoto: cosi' un'invalidazione successiva lo trova sempre
			// e non possono restare colori letti prima dell'arrivo di un chunk.
			layer = new Layer(resolver, chunkX, y, chunkZ, wholeSection);
			layers.set(slot, layer);
		}
		return layer;
	}

	public int blend(Level level, BlockPos pos, ColorResolver resolver, int radius) {
		int minX = pos.getX() - radius, maxX = pos.getX() + radius;
		int minZ = pos.getZ() - radius, maxZ = pos.getZ() + radius;
		int y = pos.getY();
		int red = 0, green = 0, blue = 0;

		for (int chunkZ = minZ >> 4; chunkZ <= maxZ >> 4; chunkZ++) {
			int z0 = Math.max(minZ, chunkZ << 4), z1 = Math.min(maxZ, (chunkZ << 4) + 15);
			for (int chunkX = minX >> 4; chunkX <= maxX >> 4; chunkX++) {
				int x0 = Math.max(minX, chunkX << 4), x1 = Math.min(maxX, (chunkX << 4) + 15);
				Layer section = layer(resolver, chunkX, y >> 4, chunkZ, true);
				Layer exact = null;
				for (int z = z0; z <= z1; z++) {
					int row = (z & 15) << 4;
					for (int x = x0; x <= x1; x++) {
						int cell = row | x & 15;
						int color = section.colors[cell];
						if (color < 0) {
							if (color == EMPTY) section.colors[cell] = color = sectionColor(level, section, x, z);
							if (color == MIXED) {
								if (exact == null) exact = layer(resolver, chunkX, y, chunkZ, false);
								color = exact.colors[cell];
								if (color == EMPTY) {
									color = resolver.getColor(level.getBiome(new BlockPos(x, y, z)).value(), x, z) & 0xFFFFFF;
									exact.colors[cell] = color;
								}
							}
						}
						red += color >> 16;
						green += color >> 8 & 255;
						blue += color & 255;
					}
				}
			}
		}

		int count = (radius * 2 + 1) * (radius * 2 + 1);
		return (red / count & 255) << 16 | (green / count & 255) << 8 | blue / count & 255;
	}

	/**
	 * BiomeManager sceglie tra gli 8 quarti di blocco (4x4x4) che circondano la posizione meno 2.
	 * Se sono tutti dello stesso bioma per l'intera altezza della sezione, la scelta e' obbligata.
	 */
	private static int sectionColor(Level level, Layer section, int x, int z) {
		int quartX = x - 2 >> 2, quartZ = z - 2 >> 2;
		Biome biome = column(level, section, quartX, quartZ);
		if (biome == null || column(level, section, quartX + 1, quartZ) != biome
				|| column(level, section, quartX, quartZ + 1) != biome
				|| column(level, section, quartX + 1, quartZ + 1) != biome) return MIXED;
		return section.resolver.getColor(biome, x, z) & 0xFFFFFF;
	}

	private static Biome column(Level level, Layer section, int quartX, int quartZ) {
		int i = quartX - (section.chunkX << 2) + 1 + (quartZ - (section.chunkZ << 2) + 1) * 6;
		if ((boolean) KNOWN.getAcquire(section.columnKnown, i)) return section.columns[i];
		int bottom = (section.y << 2) - 1;
		Biome biome = level.getNoiseBiome(quartX, bottom, quartZ).value();
		for (int quartY = bottom + 1; quartY <= bottom + 5; quartY++) {
			if (level.getNoiseBiome(quartX, quartY, quartZ).value() != biome) {
				biome = null;
				break;
			}
		}
		section.columns[i] = biome;
		// Release/acquire: gli altri thread non devono vedere il flag prima del bioma
		KNOWN.setRelease(section.columnKnown, i, true);
		return biome;
	}

	/** Il rumore dei bordi dei biomi sconfina nei chunk vicini, quindi si invalida un'area 3x3 come vanilla. */
	public void invalidateAround(int chunkX, int chunkZ) {
		for (int i = 0; i < SLOTS; i++) {
			Layer layer = layers.get(i);
			if (layer != null && Math.abs(layer.chunkX - chunkX) <= 1 && Math.abs(layer.chunkZ - chunkZ) <= 1) {
				layers.compareAndSet(i, layer, null);
			}
		}
	}

	public void clear() {
		for (int i = 0; i < SLOTS; i++) layers.set(i, null);
	}
}
