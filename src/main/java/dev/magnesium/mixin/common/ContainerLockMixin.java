package dev.magnesium.mixin.common;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.util.ThreadingDetector;
import net.minecraft.world.level.chunk.PalettedContainer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Ogni sezione di chunk ha due contenitori, e ognuno si porta dietro due lucchetti che servono solo a scoprire mod
 * che scrivono da piu' thread: con tanti chunk sono centinaia di MB, piu' un costo a ogni blocco cambiato.
 */
@Mixin(PalettedContainer.class)
public abstract class ContainerLockMixin {
	private static final ThreadingDetector MAGNESIUM$SHARED = new ThreadingDetector("PalettedContainer");

	@WrapOperation(method = "*", at = @At(value = "NEW", target = "(Ljava/lang/String;)Lnet/minecraft/util/ThreadingDetector;"))
	private ThreadingDetector magnesium$share(String name, Operation<ThreadingDetector> original) {
		return MAGNESIUM$SHARED;
	}

	@Inject(method = "acquire", at = @At("HEAD"), cancellable = true)
	private void magnesium$skipAcquire(CallbackInfo ci) {
		ci.cancel();
	}

	@Inject(method = "release", at = @At("HEAD"), cancellable = true)
	private void magnesium$skipRelease(CallbackInfo ci) {
		ci.cancel();
	}
}
