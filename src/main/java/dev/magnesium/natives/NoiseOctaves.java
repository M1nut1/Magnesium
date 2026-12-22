package dev.magnesium.natives;

import java.util.List;

/** Le ottave di un PerlinNoise, dalla piu' larga alla piu' fine, senza quelle mancanti. */
public interface NoiseOctaves {
	List<NativeNoise.Octave> magnesium$octaves();
}
