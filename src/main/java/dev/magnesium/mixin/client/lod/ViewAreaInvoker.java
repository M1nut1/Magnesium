package dev.magnesium.mixin.client.lod;

import net.minecraft.client.renderer.ViewArea;
import net.minecraft.client.renderer.chunk.ChunkRenderDispatcher;
import net.minecraft.core.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(ViewArea.class)
public interface ViewAreaInvoker {
	@Invoker("getRenderChunkAt")
	ChunkRenderDispatcher.RenderChunk magnesium$getRenderChunkAt(BlockPos pos);
}
