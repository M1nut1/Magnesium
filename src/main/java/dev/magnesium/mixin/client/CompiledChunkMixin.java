package dev.magnesium.mixin.client;

import dev.magnesium.client.terrain.TerrainArena;
import dev.magnesium.client.terrain.TerrainSection;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.chunk.ChunkRenderDispatcher;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

/** Quando arriva al thread di rendering una sezione compilata non cambia piu': gli strati si contano una volta. */
@Mixin(ChunkRenderDispatcher.CompiledChunk.class)
public abstract class CompiledChunkMixin implements TerrainSection.Layers {
	@Unique
	private int magnesium$layers = -1;

	@Shadow
	public abstract boolean isEmpty(RenderType type);

	@Override
	public int magnesium$getLayers() {
		if (magnesium$layers < 0) {
			int layers = 0;
			for (int i = 0; i < TerrainArena.LAYERS.length; i++) if (!isEmpty(TerrainArena.LAYERS[i])) layers |= 1 << i;
			magnesium$layers = layers;
		}
		return magnesium$layers;
	}
}
