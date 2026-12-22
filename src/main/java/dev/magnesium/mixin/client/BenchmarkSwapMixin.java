package dev.magnesium.mixin.client;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.magnesium.client.Benchmark;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = RenderSystem.class, remap = false)
public abstract class BenchmarkSwapMixin {
	@Inject(method = "flipFrame", at = @At("HEAD"))
	private static void magnesium$begin(long window, CallbackInfo ci) {
		Benchmark.beginSwap();
	}

	@Inject(method = "flipFrame", at = @At("RETURN"))
	private static void magnesium$end(long window, CallbackInfo ci) {
		Benchmark.endFrame();
	}
}
