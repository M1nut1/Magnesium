package dev.magnesium.mixin.client;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.magnesium.client.Toggles;
import dev.magnesium.client.terrain.BuildSchedule;
import dev.magnesium.client.terrain.PreparedLayer;
import net.minecraft.CrashReport;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ChunkBufferBuilderPack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.concurrent.CompletableFuture;

/**
 * Vanilla ha un gruppo di buffer per core, e ognuno torna libero solo quando un fotogramma ha caricato il risultato:
 * piu' di 16 sezioni per fotogramma non si costruiscono, per quanto sia veloce il processore. Se tutti gli strati
 * sono gia' stati copiati, il gruppo e' libero subito; la sezione si completa comunque dopo il caricamento.
 */
@Mixin(targets = "net.minecraft.client.renderer.chunk.ChunkRenderDispatcher$RenderChunk$RebuildTask")
public abstract class RebuildTaskMixin {
	@Inject(method = "doTask", at = @At("HEAD"))
	private void magnesium$begin(ChunkBufferBuilderPack pack, CallbackInfoReturnable<CompletableFuture<?>> cir) {
		BuildSchedule.beginTask();
	}

	@ModifyReturnValue(method = "doTask", at = @At("RETURN"))
	private CompletableFuture<?> magnesium$releaseEarly(CompletableFuture<?> result) {
		if (result.isDone() || !Toggles.enabled || BuildSchedule.packInUse() || !PreparedLayer.hasRoom()) return result;
		result.whenComplete((done, error) -> {
			if (error != null) Minecraft.getInstance().delayCrash(CrashReport.forThrowable(error, "Batching chunks"));
		});
		// Senza risultato vanilla svuota i buffer e li rimette fra quelli liberi
		return CompletableFuture.completedFuture(null);
	}
}
