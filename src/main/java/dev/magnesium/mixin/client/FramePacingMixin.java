package dev.magnesium.mixin.client;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.magnesium.client.Benchmark;
import dev.magnesium.client.FrameLimiter;
import dev.magnesium.client.Toggles;
import net.minecraft.client.Minecraft;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Minecraft.class)
public abstract class FramePacingMixin {
	@Unique
	private long magnesium$countedAt;

	/** Sotto i 30 (finestra in secondo piano) conta di piu' lasciare libera la CPU. */
	@WrapOperation(method = "runTick", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/systems/RenderSystem;limitDisplayFPS(I)V", remap = false))
	private void magnesium$limit(int limit, Operation<Void> original) {
		if (Benchmark.isRunning()) return;
		if (limit >= 30 && Toggles.enabled) FrameLimiter.await(limit);
		else original.call(limit);
	}

	/** Con la CPU occupata a caricare chunk, cedere il turno a ogni fotogramma costa un quinto degli FPS. */
	@WrapOperation(method = "runTick", at = @At(value = "INVOKE", target = "Ljava/lang/Thread;yield()V", remap = false))
	private void magnesium$doNotYield(Operation<Void> original) {
		if (!Toggles.enabled) original.call();
	}

	/**
	 * Vanilla conta i fotogrammi caduti in un secondo di orologio: uno a cavallo del confine fa oscillare il
	 * numero. Qui si divide per il tempo davvero trascorso.
	 */
	@ModifyExpressionValue(method = "runTick", at = @At(value = "FIELD", target = "Lnet/minecraft/client/Minecraft;frames:I", opcode = Opcodes.GETFIELD, ordinal = 1))
	private int magnesium$countFps(int frames) {
		long now = System.nanoTime(), elapsed = now - magnesium$countedAt;
		magnesium$countedAt = now;
		return elapsed > 100_000_000L && elapsed < 2_000_000_000L ? (int) Math.round(frames * 1e9 / elapsed) : frames;
	}
}
