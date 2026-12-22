package dev.magnesium.mixin.common.noise;

import dev.magnesium.natives.NativeNoise;
import dev.magnesium.natives.Natives;
import dev.magnesium.natives.NoiseOctaves;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.synth.NormalNoise;
import net.minecraft.world.level.levelgen.synth.PerlinNoise;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Quasi tutto il tempo con cui si genera un mondo passa di qui. Stesso risultato di vanilla, bit per bit. */
@Mixin(NormalNoise.class)
public abstract class NormalNoiseMixin {
	@Shadow
	@Final
	private double valueFactor;
	@Shadow
	@Final
	private PerlinNoise first;
	@Shadow
	@Final
	private PerlinNoise second;

	@Unique
	private long magnesium$native;

	@Inject(method = "<init>", at = @At("RETURN"))
	private void magnesium$copy(RandomSource random, NormalNoise.NoiseParameters parameters, boolean modern, CallbackInfo ci) {
		if (Natives.AVAILABLE) magnesium$native = NativeNoise.normal(this, valueFactor, ((NoiseOctaves) first).magnesium$octaves(), ((NoiseOctaves) second).magnesium$octaves());
	}

	/**
	 * @author Magnesium
	 * @reason chiamato milioni di volte per chunk: un'iniezione costerebbe piu' di quanto fa guadagnare
	 */
	@Overwrite
	public double getValue(double x, double y, double z) {
		if (magnesium$native != 0) {
			double value = Natives.normalNoise(magnesium$native, x, y, z);
			// Finche' Rust legge la copia, l'originale non deve sparire
			java.lang.ref.Reference.reachabilityFence(this);
			return value;
		}
		double x2 = x * 1.0181268882175227, y2 = y * 1.0181268882175227, z2 = z * 1.0181268882175227;
		return (first.getValue(x, y, z) + second.getValue(x2, y2, z2)) * valueFactor;
	}
}
