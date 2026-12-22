package dev.magnesium.mixin.client;

import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.magnesium.client.EntityBatcher;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Map;
import java.util.Optional;

@Mixin(MultiBufferSource.BufferSource.class)
public abstract class BufferSourceMixin {
	@Shadow
	@Final
	protected Map<RenderType, BufferBuilder> fixedBuffers;
	@Shadow
	protected Optional<RenderType> lastState;

	@Shadow
	public abstract void endLastBatch();

	@Inject(method = "getBuffer", at = @At("HEAD"), cancellable = true)
	private void magnesium$batch(RenderType type, CallbackInfoReturnable<VertexConsumer> cir) {
		// I tipi "fissi" vengono comunque disegnati alla fine: non interrompono niente
		if (!magnesium$isTarget() || fixedBuffers.containsKey(type)) return;
		if (!EntityBatcher.canBatch(type)) {
			EntityBatcher.flush();
			return;
		}
		if (lastState.isPresent() && !fixedBuffers.containsKey(lastState.get())) endLastBatch();
		cir.setReturnValue(EntityBatcher.getBuffer(type));
	}

	@Inject(method = {"endLastBatch", "endBatch()V", "endBatch(Lnet/minecraft/client/renderer/RenderType;)V"}, at = @At("HEAD"))
	private void magnesium$flush(CallbackInfo ci) {
		if (magnesium$isTarget()) EntityBatcher.flush();
	}

	private boolean magnesium$isTarget() {
		return EntityBatcher.isTarget((MultiBufferSource.BufferSource) (Object) this);
	}
}
