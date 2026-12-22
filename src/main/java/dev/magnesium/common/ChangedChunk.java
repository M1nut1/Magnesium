package dev.magnesium.common;

/** Un ChunkHolder che sa dire se ha modifiche non ancora inviate ai giocatori. */
public interface ChangedChunk {
	boolean magnesium$hasChanges();

	void magnesium$forget();

	/** Dalla parte di chi li raccoglie: il ChunkMap. */
	interface Collector {
		void magnesium$changed(net.minecraft.server.level.ChunkHolder holder);

		Iterable<net.minecraft.server.level.ChunkHolder> magnesium$chunksToTick(Iterable<net.minecraft.server.level.ChunkHolder> all, it.unimi.dsi.fastutil.longs.LongSet forced);
	}
}
