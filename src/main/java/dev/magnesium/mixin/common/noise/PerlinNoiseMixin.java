package dev.magnesium.mixin.common.noise;

import dev.magnesium.natives.NativeNoise;
import dev.magnesium.natives.NoiseOctaves;
import it.unimi.dsi.fastutil.doubles.DoubleList;
import net.minecraft.world.level.levelgen.synth.ImprovedNoise;
import net.minecraft.world.level.levelgen.synth.PerlinNoise;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

import java.util.ArrayList;
import java.util.List;

@Mixin(PerlinNoise.class)
public abstract class PerlinNoiseMixin implements NoiseOctaves {
	@Shadow
	@Final
	private ImprovedNoise[] noiseLevels;
	@Shadow
	@Final
	private DoubleList amplitudes;
	@Shadow
	@Final
	private double lowestFreqInputFactor;
	@Shadow
	@Final
	private double lowestFreqValueFactor;

	@Override
	public List<NativeNoise.Octave> magnesium$octaves() {
		List<NativeNoise.Octave> result = new ArrayList<>();
		double input = lowestFreqInputFactor, value = lowestFreqValueFactor;
		for (int i = 0; i < noiseLevels.length; i++) {
			ImprovedNoise noise = noiseLevels[i];
			if (noise != null) result.add(new NativeNoise.Octave(((ImprovedNoiseAccessor) (Object) noise).magnesium$getTable(), noise.xo, noise.yo, noise.zo, input, amplitudes.getDouble(i), value));
			input *= 2;
			value /= 2;
		}
		return result;
	}
}
