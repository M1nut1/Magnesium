package dev.magnesium.mixin.server.tick;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.server.level.DistanceManager;
import net.minecraft.server.level.Ticket;
import net.minecraft.server.level.TickingTracker;
import net.minecraft.util.SortedArraySet;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(DistanceManager.class)
public interface DistanceManagerAccessor {
	/** Aggiunto da Forge: il nome e' lo stesso ovunque. */
	@Accessor(value = "forcedTickets", remap = false)
	Long2ObjectOpenHashMap<SortedArraySet<Ticket<?>>> magnesium$getForcedTickets();

	@Accessor("tickingTicketsTracker")
	TickingTracker magnesium$getTickingTracker();
}
