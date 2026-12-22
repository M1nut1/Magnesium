package dev.magnesium.common;

import net.minecraft.world.level.chunk.DataLayer;

import java.util.Arrays;

/** Una sezione di cielo aperto sono 2048 byte tutti uguali: basta ricordare il numero. */
public final class LightData {
	private static final byte[] FULL = new byte[DataLayer.SIZE], EMPTY = new byte[DataLayer.SIZE];

	static {
		Arrays.fill(FULL, (byte) -1);
	}

	private LightData() {
	}

	/** Solo il massimo: per vanilla una sezione scritta tutta a zero e una assente non sono la stessa cosa. */
	public static DataLayer compactFull(DataLayer layer) {
		return layer != null && !layer.isDefinitelyHomogenous() && Arrays.equals(layer.getData(), FULL) ? new DataLayer(15) : layer;
	}

	/** Sul client, che non salva niente, anche il buio. */
	public static DataLayer compact(DataLayer layer) {
		if (layer == null || layer.isDefinitelyHomogenous()) return layer;
		return Arrays.equals(layer.getData(), EMPTY) ? new DataLayer(0) : compactFull(layer);
	}
}
