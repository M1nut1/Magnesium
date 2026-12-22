package dev.magnesium.mixin.common.noise;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.magnesium.natives.NativeNoise;
import dev.magnesium.natives.Natives;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.synth.BlendedNoise;
import net.minecraft.world.level.levelgen.synth.ImprovedNoise;
import net.minecraft.world.level.levelgen.synth.PerlinNoise;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.ArrayList;
import java.util.List;

/** La forma di base del terreno: fino a 40 ottave in una chiamata sola. */
@Mixin(BlendedNoise.class)
public abstract class BlendedNoiseMixin {
	@Shadow
	@Final
	private PerlinNoise minLimitNoise;
	@Shadow
	@Final
	private PerlinNoise maxLimitNoise;
	@Shadow
	@Final
	private PerlinNoise mainNoise;
	@Shadow
	@Final
	private double xzMultiplier;
	@Shadow
	@Final
	private double yMultiplier;
	@Shadow
	@Final
	private double xzFactor;
	@Shadow
	@Final
	private double yFactor;
	@Shadow
	@Final
	private double smearScaleMultiplier;

	@Unique
	private long magnesium$native;

	@Inject(method = "<init>(Lnet/minecraft/world/level/levelgen/synth/PerlinNoise;Lnet/minecraft/world/level/levelgen/synth/PerlinNoise;Lnet/minecraft/world/level/levelgen/synth/PerlinNoise;DDDDD)V", at = @At("RETURN"))
	private void magnesium$copy(CallbackInfo ci) {
		if (!Natives.AVAILABLE) return;
		List<NativeNoise.Octave> octaves = new ArrayList<>();
		if (!magnesium$add(octaves, mainNoise, 8) || !magnesium$add(octaves, minLimitNoise, 16) || !magnesium$add(octaves, maxLimitNoise, 16)) return;
		magnesium$native = NativeNoise.blended(this, new double[]{xzMultiplier, yMultiplier, xzFactor, yFactor, smearScaleMultiplier}, octaves);
	}

	@Unique
	private static boolean magnesium$add(List<NativeNoise.Octave> octaves, PerlinNoise noise, int count) {
		double input = 1;
		for (int i = 0; i < count; i++) {
			ImprovedNoise octave = noise.getOctaveNoise(i);
			if (octave == null) return false;
			octaves.add(new NativeNoise.Octave(((ImprovedNoiseAccessor) (Object) octave).magnesium$getTable(), octave.xo, octave.yo, octave.zo, input, 1, 1));
			input /= 2;
		}
		return true;
	}

	@WrapMethod(method = "compute")
	private double magnesium$compute(DensityFunction.FunctionContext context, Operation<Double> original) {
		if (magnesium$native == 0) return original.call(context);
		double value = Natives.blendedNoise(magnesium$native, context.blockX(), context.blockY(), context.blockZ());
		java.lang.ref.Reference.reachabilityFence(this);
		return value;
	}
}
