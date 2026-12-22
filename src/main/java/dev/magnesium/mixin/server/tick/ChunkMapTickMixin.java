package dev.magnesium.mixin.server.tick;

import dev.magnesium.common.ChangedChunk;
import it.unimi.dsi.fastutil.longs.Long2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongIterator;
import it.unimi.dsi.fastutil.longs.LongSet;
import it.unimi.dsi.fastutil.objects.ObjectIterator;
import it.unimi.dsi.fastutil.objects.ReferenceLinkedOpenHashSet;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ChunkHolder;
import net.minecraft.server.level.ChunkMap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

import java.util.List;

/**
 * A ogni tick vanilla visita tutti i chunk caricati, ma ne usa solo due gruppi: quelli entro 128 blocchi da un
 * giocatore, dove nascono i mob e crescono le piante, e quelli con modifiche da inviare. Con 32 chunk di distanza
 * sono qualche centinaio su piu' di quattromila. Le condizioni sui singoli chunk le controlla ancora vanilla.
 */
@Mixin(ChunkMap.class)
public abstract class ChunkMapTickMixin implements ChangedChunk.Collector {
	/** 128 blocchi dal centro del chunk, con un po' di margine. */
	@Unique
	private static final int magnesium$RADIUS = 9;

	@Shadow
	@Final
	ServerLevel level;
	@Shadow
	private volatile Long2ObjectLinkedOpenHashMap<ChunkHolder> visibleChunkMap;

	@Unique
	private final ReferenceLinkedOpenHashSet<ChunkHolder> magnesium$changedChunks = new ReferenceLinkedOpenHashSet<>();

	@Override
	public void magnesium$changed(ChunkHolder holder) {
		synchronized (magnesium$changedChunks) {
			magnesium$changedChunks.add(holder);
		}
	}

	@Override
	public Iterable<ChunkHolder> magnesium$chunksToTick(Iterable<ChunkHolder> all, LongSet forced) {
		Long2ObjectLinkedOpenHashMap<ChunkHolder> visible = visibleChunkMap;
		List<ServerPlayer> players = level.players();
		int side = magnesium$RADIUS * 2 + 1;
		// Con tanti giocatori sparsi l'elenco completo costa meno
		if ((long) players.size() * side * side + forced.size() > visible.size()) return all;

		ReferenceLinkedOpenHashSet<ChunkHolder> result = new ReferenceLinkedOpenHashSet<>(512);
		for (ServerPlayer player : players) {
			if (player.isSpectator()) continue;
			int x = SectionPos.blockToSectionCoord(player.getX()), z = SectionPos.blockToSectionCoord(player.getZ());
			for (int dx = -magnesium$RADIUS; dx <= magnesium$RADIUS; dx++) {
				for (int dz = -magnesium$RADIUS; dz <= magnesium$RADIUS; dz++) {
					ChunkHolder holder = visible.get(ChunkPos.asLong(x + dx, z + dz));
					if (holder != null) result.add(holder);
				}
			}
		}
		for (LongIterator iterator = forced.iterator(); iterator.hasNext(); ) {
			ChunkHolder holder = visible.get(iterator.nextLong());
			if (holder != null) result.add(holder);
		}
		synchronized (magnesium$changedChunks) {
			for (ObjectIterator<ChunkHolder> iterator = magnesium$changedChunks.iterator(); iterator.hasNext(); ) {
				ChunkHolder holder = iterator.next();
				// Chi e' gia' stato inviato esce; chi non e' ancora attivo aspetta il suo turno
				if (((ChangedChunk) holder).magnesium$hasChanges() && visible.get(holder.getPos().toLong()) == holder) result.add(holder);
				else {
					((ChangedChunk) holder).magnesium$forget();
					iterator.remove();
				}
			}
		}
		return result;
	}
}
