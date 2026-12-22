package dev.magnesium.mixin.client;

import com.mojang.blaze3d.vertex.VertexBuffer;
import dev.magnesium.client.terrain.BuildSchedule;
import dev.magnesium.client.terrain.SectionTable;
import dev.magnesium.client.terrain.TerrainArena;
import dev.magnesium.client.terrain.TerrainBuffer;
import dev.magnesium.client.terrain.TerrainSection;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.chunk.ChunkRenderDispatcher;
import net.minecraft.core.BlockPos;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Map;

@Mixin(ChunkRenderDispatcher.RenderChunk.class)
public abstract class RenderChunkMixin implements TerrainSection {
	@Shadow
	@Final
	private Map<RenderType, VertexBuffer> buffers;
	@Shadow
	@Final
	BlockPos.MutableBlockPos origin;

	@Unique
	private TerrainBuffer[] magnesium$buffers;
	@Unique
	private int magnesium$slot = -1;
	@Unique
	private volatile boolean magnesium$waiting;

	@Inject(method = "<init>", at = @At("RETURN"))
	private void magnesium$init(CallbackInfo ci) {
		RenderType[] layers = {RenderType.solid(), RenderType.cutoutMipped(), RenderType.cutout(), RenderType.translucent()};
		magnesium$buffers = new TerrainBuffer[layers.length];
		for (int i = 0; i < layers.length; i++) {
			magnesium$buffers[i] = (TerrainBuffer) buffers.get(layers[i]);
			magnesium$buffers[i].magnesium$setOrigin(origin, i, this);
		}
	}

	@Override
	public TerrainBuffer magnesium$getBuffer(int layer) {
		return magnesium$buffers[layer];
	}

	@Override
	public int magnesium$getSlot() {
		return magnesium$slot;
	}

	@Override
	public void magnesium$setSlot(int slot) {
		magnesium$slot = slot;
	}

	@Override
	public boolean magnesium$queue(boolean waiting) {
		boolean changed = magnesium$waiting != waiting;
		magnesium$waiting = waiting;
		return changed;
	}

	/** Dopo questo il contenuto e' "da costruire": va tolta dalla tabella. */
	@Inject(method = "reset", at = @At("RETURN"))
	private void magnesium$reset(CallbackInfo ci) {
		SectionTable.changed(this);
	}

	@Inject(method = "setOrigin", at = @At("HEAD"))
	private void magnesium$move(int x, int y, int z, CallbackInfo ci) {
		for (VertexBuffer buffer : buffers.values()) ((TerrainBuffer) buffer).magnesium$free();
		// La sezione torna vuota e da ricostruire, anche se non aveva niente da liberare
		TerrainArena.changed();
		BuildSchedule.dirty();
	}

	@Inject(method = "setDirty", at = @At("HEAD"))
	private void magnesium$dirty(boolean fromPlayer, CallbackInfo ci) {
		BuildSchedule.dirty();
	}
}
