package dev.magnesium.client.terrain;

import dev.magnesium.MagnesiumConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.chunk.ChunkStatus;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;

/**
 * Le grotte dove non arriva luce dal cielo stanno dietro al terreno anche per il sole: disegnarle nella mappa delle
 * ombre non cambia niente, e sono piu' della meta' del mondo.
 */
public final class CaveSections {
	static boolean ENABLED = !MagnesiumConfig.enabled("cave_shadows");

	private CaveSections() {
	}

	/** Nel Nether e nell'End la luce del cielo non c'e', quindi non dice niente. */
	static boolean isUsable() {
		ClientLevel level = Minecraft.getInstance().level;
		return ENABLED && level != null && level.dimensionType().hasSkyLight();
	}

	/** L'acqua spegne la luce ma il sole la attraversa: vicino ai liquidi non ci si puo' fidare. Da qualsiasi thread. */
	static boolean isClosed(BlockPos origin) {
		ClientLevel level = ENABLED ? Minecraft.getInstance().level : null;
		if (level == null || hasFluid(level, origin.getX() >> 4, origin.getY() >> 4, origin.getZ() >> 4)) return false;
		for (Direction side : Direction.values()) {
			if (hasFluid(level, (origin.getX() >> 4) + side.getStepX(), (origin.getY() >> 4) + side.getStepY(), (origin.getZ() >> 4) + side.getStepZ())) return false;
		}
		return true;
	}

	/** true anche se non si sa. */
	private static boolean hasFluid(ClientLevel level, int x, int y, int z) {
		if (y < level.getMinSection() || y >= level.getMaxSection()) return false;
		LevelChunk chunk = level.getChunkSource().getChunk(x, z, ChunkStatus.FULL, false);
		if (chunk == null) return true;
		LevelChunkSection section = chunk.getSection(level.getSectionIndexFromSectionY(y));
		return !section.hasOnlyAir() && section.getStates().maybeHas(state -> !state.getFluidState().isEmpty());
	}

	/** Lo stesso per le creature. */
	public static boolean hidesShadow(BlockGetter world, Entity entity) {
		if (!(world instanceof ClientLevel level) || entity.isInWater()) return false;
		BlockPos feet = entity.blockPosition();
		return level.getBrightness(LightLayer.SKY, feet) == 0 && level.getBrightness(LightLayer.SKY, BlockPos.containing(entity.getX(), entity.getEyeY(), entity.getZ())) == 0;
	}
}
