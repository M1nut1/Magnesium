package dev.magnesium.mixin.client;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.magnesium.client.Benchmark;
import dev.magnesium.client.Toggles;
import dev.magnesium.client.terrain.BuildSchedule;
import dev.magnesium.client.terrain.SectionTable;
import dev.magnesium.client.terrain.ShadowTerrain;
import dev.magnesium.client.terrain.TerrainArena;
import dev.magnesium.client.terrain.TerrainSection;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectIterators;
import it.unimi.dsi.fastutil.objects.ObjectListIterator;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.client.renderer.chunk.ChunkRenderDispatcher;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;
import java.util.concurrent.BlockingQueue;

@Mixin(LevelRenderer.class)
public abstract class TerrainLevelRendererMixin {
	@Unique
	private long magnesium$lastPartialUpdate;

	@Inject(method = "applyFrustum", at = @At("RETURN"))
	private void magnesium$visibleChanged(CallbackInfo ci) {
		TerrainArena.visibleChanged();
	}

	/** Il contenuto nuovo di una sezione vale da qui. */
	@Inject(method = "addRecentlyCompiledChunk", at = @At("HEAD"))
	private void magnesium$compiled(ChunkRenderDispatcher.RenderChunk chunk, CallbackInfo ci) {
		SectionTable.changed((TerrainSection) chunk);
		TerrainArena.changed();
	}

	/** Bauli e simili: si visitano solo le sezioni che ne hanno. */
	@WrapOperation(method = "renderLevel", at = @At(value = "INVOKE", target = "Lit/unimi/dsi/fastutil/objects/ObjectArrayList;iterator()Lit/unimi/dsi/fastutil/objects/ObjectListIterator;", remap = false))
	private ObjectListIterator<?> magnesium$blockEntities(ObjectArrayList<?> visible, Operation<ObjectListIterator<?>> original) {
		List<?> sections = Toggles.enabled ? TerrainArena.withBlockEntities(visible) : null;
		return sections == null ? original.call(visible) : ObjectIterators.asObjectIterator(sections.listIterator());
	}

	@Inject(method = "compileChunks", at = @At("HEAD"))
	private void magnesium$beginSchedule(CallbackInfo ci) {
		BuildSchedule.begin();
	}

	@WrapOperation(method = "compileChunks", at = @At(value = "INVOKE", target = "Lit/unimi/dsi/fastutil/objects/ObjectArrayList;iterator()Lit/unimi/dsi/fastutil/objects/ObjectListIterator;", remap = false))
	private ObjectListIterator<?> magnesium$schedule(ObjectArrayList<?> visible, Operation<ObjectListIterator<?>> original) {
		return Toggles.enabled ? ObjectIterators.asObjectIterator(BuildSchedule.choose(visible).listIterator()) : original.call(visible);
	}

	@Inject(method = "compileChunks", at = @At("RETURN"))
	private void magnesium$endSchedule(CallbackInfo ci) {
		BuildSchedule.end();
	}

	/** Allargare l'elenco delle sezioni raggiungibili a ogni fotogramma costa; a pochi millisecondi di distanza non si nota. */
	@WrapOperation(method = "setupRender", at = @At(value = "INVOKE", target = "Ljava/util/concurrent/BlockingQueue;isEmpty()Z", ordinal = 0, remap = false))
	private boolean magnesium$partialUpdate(BlockingQueue<?> compiled, Operation<Boolean> original) {
		if (original.call(compiled)) return true;
		long now = System.nanoTime();
		if (Toggles.enabled && now - magnesium$lastPartialUpdate < 12_000_000L) return true;
		magnesium$lastPartialUpdate = now;
		return false;
	}

	@Inject(method = "renderChunkLayer", at = @At("HEAD"))
	private void magnesium$begin(CallbackInfo ci) {
		Benchmark.beginTerrain();
	}

	/** Se tutto lo strato e' nell'arena, a vanilla si passa una lista vuota: non ha piu' niente da scorrere. */
	@WrapOperation(method = "renderChunkLayer", at = @At(value = "INVOKE", target = "Lit/unimi/dsi/fastutil/objects/ObjectArrayList;listIterator(I)Lit/unimi/dsi/fastutil/objects/ObjectListIterator;", remap = false))
	private ObjectListIterator<?> magnesium$prepare(ObjectArrayList<?> visible, int index, Operation<ObjectListIterator<?>> original, @Local(argsOnly = true) RenderType type,
			@Local(argsOnly = true, ordinal = 0) double camX, @Local(argsOnly = true, ordinal = 1) double camY, @Local(argsOnly = true, ordinal = 2) double camZ) {
		int layer = TerrainArena.layerOf(type);
		if (layer < 0 || TerrainArena.prepare(layer, visible, camX, camY, camZ)) return original.call(visible, index);
		return ObjectIterators.EMPTY_ITERATOR;
	}

	/** Qui si arriva solo se qualche sezione e' rimasta a vanilla: le altre si fanno passare per vuote. */
	@WrapOperation(method = "renderChunkLayer", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/chunk/ChunkRenderDispatcher$CompiledChunk;isEmpty(Lnet/minecraft/client/renderer/RenderType;)Z"))
	private boolean magnesium$skip(ChunkRenderDispatcher.CompiledChunk compiled, RenderType type, Operation<Boolean> original, @Local ChunkRenderDispatcher.RenderChunk chunk) {
		if (original.call(compiled, type)) return true;
		int layer = TerrainArena.layerOf(type);
		return layer >= 0 && layer <= TerrainArena.TRANSLUCENT && ((TerrainSection) chunk).magnesium$getBuffer(layer).magnesium$getAllocation() != null;
	}

	@Inject(method = "renderChunkLayer", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/ShaderInstance;clear()V"))
	private void magnesium$flush(RenderType type, PoseStack pose, double camX, double camY, double camZ, Matrix4f projection, CallbackInfo ci) {
		int layer = TerrainArena.layerOf(type);
		if (layer >= 0) {
			ShaderInstance shader = RenderSystem.getShader();
			TerrainArena.flush(layer, shader.CHUNK_OFFSET, camX, camY, camZ);
			if (layer < TerrainArena.TRIPWIRE) ShadowTerrain.drawLeftovers(layer, type, shader.CHUNK_OFFSET, camX, camY, camZ);
			if (shader.CHUNK_OFFSET != null) shader.CHUNK_OFFSET.set(0.0F, 0.0F, 0.0F);
		}
	}

	@Inject(method = "renderChunkLayer", at = @At("RETURN"))
	private void magnesium$end(CallbackInfo ci) {
		Benchmark.endTerrain();
	}
}
