package dev.magnesium.client.terrain;

import net.minecraft.client.renderer.chunk.ChunkRenderDispatcher;

/** Aggiunta a RenderChunk: i suoi buffer per numero di strato, senza passare da una mappa. */
public interface TerrainSection {
	TerrainBuffer magnesium$getBuffer(int layer);

	/** Il posto nella tabella delle sezioni, -1 se non contiene niente. */
	int magnesium$getSlot();

	void magnesium$setSlot(int slot);

	/** @return true se non era gia' in attesa di essere riletta */
	boolean magnesium$queue(boolean waiting);

	/** Aggiunta a LevelRenderer.RenderChunkInfo, che non e' visibile da fuori. */
	interface Holder {
		ChunkRenderDispatcher.RenderChunk magnesium$getChunk();
	}

	/** Aggiunta a CompiledChunk: un bit per ogni strato che contiene qualcosa. */
	interface Layers {
		int magnesium$getLayers();
	}
}
