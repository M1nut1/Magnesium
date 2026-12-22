package dev.magnesium.client.terrain;

import net.minecraft.core.BlockPos;

/** Aggiunta a VertexBuffer. Solo i buffer delle sezioni di terreno hanno un'origine. */
public interface TerrainBuffer {
	void magnesium$setOrigin(BlockPos origin, int layer, TerrainSection owner);

	void magnesium$free();

	/** Dal thread che ha costruito la sezione. @return null se deve pensarci vanilla */
	PreparedLayer magnesium$prepare(com.mojang.blaze3d.vertex.BufferBuilder.RenderedBuffer data);

	/** Dal thread di rendering. */
	void magnesium$accept(PreparedLayer layer);

	/** @return null se questo buffer va disegnato da vanilla */
	TerrainArena.Allocation magnesium$getAllocation();
}
