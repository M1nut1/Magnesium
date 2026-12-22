package dev.magnesium.mixin.client;

import dev.magnesium.client.Benchmark;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameRenderer.class)
public abstract class BenchmarkGameRendererMixin {
	@Inject(method = "renderLevel", at = @At("HEAD"))
	private void magnesium$begin(CallbackInfo ci) {
		Benchmark.beginSection();
	}

	@Inject(method = "renderLevel", at = @At("RETURN"))
	private void magnesium$end(CallbackInfo ci) {
		Benchmark.endWorld();
	}
}
