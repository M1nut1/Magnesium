package dev.magnesium.mixin.client;

import dev.magnesium.client.EntityBatcher;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.RenderBuffers;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LevelRenderer.class)
public abstract class EntityBatchLevelRendererMixin {
	@Shadow
	@Final
	private RenderBuffers renderBuffers;

	@Inject(method = "renderLevel", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/ClientLevel;entitiesForRendering()Ljava/lang/Iterable;"))
	private void magnesium$begin(CallbackInfo ci) {
		EntityBatcher.begin(renderBuffers.bufferSource());
	}

	@Inject(method = "renderEntity", at = @At("HEAD"))
	private void magnesium$next(CallbackInfo ci) {
		EntityBatcher.nextEntity();
	}

	@Inject(method = "renderLevel", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/MultiBufferSource$BufferSource;endLastBatch()V", ordinal = 0))
	private void magnesium$end(CallbackInfo ci) {
		EntityBatcher.end();
	}
}
