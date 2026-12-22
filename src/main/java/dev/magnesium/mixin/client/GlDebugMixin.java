package dev.magnesium.mixin.client;

import com.mojang.blaze3d.platform.GlDebug;
import dev.magnesium.client.GlErrorTracer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GlDebug.class)
public abstract class GlDebugMixin {
	@Inject(method = "printDebugLog", at = @At("RETURN"))
	private static void magnesium$trace(int source, int type, int id, int severity, int length, long message, long user, CallbackInfo ci) {
		GlErrorTracer.onMessage(type);
	}
}
