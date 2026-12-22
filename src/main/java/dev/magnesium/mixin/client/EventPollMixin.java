package dev.magnesium.mixin.client;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.systems.RenderSystem;
import dev.magnesium.client.Toggles;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Vanilla legge i comandi due volte di fila, prima e dopo aver mostrato il fotogramma: conta solo la seconda. */
@Mixin(value = RenderSystem.class, remap = false)
public abstract class EventPollMixin {
	@WrapOperation(method = "flipFrame", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/systems/RenderSystem;pollEvents()V", ordinal = 0))
	private static void magnesium$skip(Operation<Void> original) {
		if (!Toggles.enabled) original.call();
	}
}
