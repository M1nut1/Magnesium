package dev.magnesium.mixin.client;

import dev.magnesium.client.terrain.TerrainSection;
import net.minecraft.client.renderer.chunk.ChunkRenderDispatcher;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(targets = "net.minecraft.client.renderer.LevelRenderer$RenderChunkInfo")
public abstract class RenderChunkInfoMixin implements TerrainSection.Holder {
	@Shadow
	@Final
	ChunkRenderDispatcher.RenderChunk chunk;

	@Override
	public ChunkRenderDispatcher.RenderChunk magnesium$getChunk() {
		return chunk;
	}
}
