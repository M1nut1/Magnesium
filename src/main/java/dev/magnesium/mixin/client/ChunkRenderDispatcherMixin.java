package dev.magnesium.mixin.client;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalBooleanRef;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.VertexBuffer;
import dev.magnesium.client.Toggles;
import dev.magnesium.client.terrain.BuildSchedule;
import dev.magnesium.client.terrain.PreparedLayer;
import dev.magnesium.client.terrain.TerrainBuffer;
import net.minecraft.client.renderer.chunk.ChunkRenderDispatcher;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Queue;
import java.util.concurrent.CompletableFuture;

/** Le sezioni pronte si caricano sulla scheda video un po' per fotogramma: le altre restano in coda, nello stesso ordine. */
@Mixin(ChunkRenderDispatcher.class)
public abstract class ChunkRenderDispatcherMixin {
	@Inject(method = "uploadAllPendingUploads", at = @At("HEAD"))
	private void magnesium$begin(CallbackInfo ci) {
		BuildSchedule.beginUpload();
	}

	@WrapOperation(method = "uploadAllPendingUploads", at = @At(value = "INVOKE", target = "Ljava/util/Queue;poll()Ljava/lang/Object;", remap = false))
	private Object magnesium$next(Queue<?> uploads, Operation<Object> original, @Share("started") LocalBooleanRef started) {
		if (Toggles.enabled && started.get() && BuildSchedule.uploadTimeOver()) return null;
		started.set(true);
		return original.call(uploads);
	}

	@Inject(method = "uploadAllPendingUploads", at = @At("RETURN"))
	private void magnesium$end(CallbackInfo ci) {
		BuildSchedule.endUpload();
	}

	@Shadow
	@Final
	private Queue<Runnable> toUpload;

	/** Strato pronto: la copia per la scheda video si fa qui, sul thread che l'ha costruito, e i suoi buffer sono di nuovo liberi. */
	@Inject(method = "uploadChunkLayer", at = @At("HEAD"), cancellable = true)
	private void magnesium$prepare(BufferBuilder.RenderedBuffer data, VertexBuffer buffer, CallbackInfoReturnable<CompletableFuture<Void>> cir) {
		PreparedLayer layer = Toggles.enabled ? ((TerrainBuffer) buffer).magnesium$prepare(data) : null;
		if (layer == null) {
			BuildSchedule.usesPack();
			return;
		}
		data.release();
		cir.setReturnValue(CompletableFuture.runAsync(() -> ((TerrainBuffer) buffer).magnesium$accept(layer), toUpload::add));
	}

	/** Si esce dal mondo: gli strati in attesa liberano la loro memoria. */
	@Inject(method = "dispose", at = @At("HEAD"))
	private void magnesium$dispose(CallbackInfo ci) {
		for (Runnable upload; (upload = toUpload.poll()) != null; ) upload.run();
	}
}
