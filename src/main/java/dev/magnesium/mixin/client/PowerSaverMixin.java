package dev.magnesium.mixin.client;

import dev.magnesium.client.GlErrorTracer;
import dev.magnesium.client.PowerSaver;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Minecraft.class)
public abstract class PowerSaverMixin {
	@Inject(method = "getFramerateLimit", at = @At("RETURN"), cancellable = true)
	private void magnesium$savePower(CallbackInfoReturnable<Integer> cir) {
		int limit = cir.getReturnValueI(), lower = PowerSaver.limit((Minecraft) (Object) this, limit);
		if (lower < limit) cir.setReturnValue(lower);
	}

	@Inject(method = "tick", at = @At("HEAD"))
	private void magnesium$traceErrors(CallbackInfo ci) {
		GlErrorTracer.tick();
	}
}
