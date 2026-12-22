package dev.magnesium.mixin.server.tick;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.magnesium.common.ServerToggles;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongIterator;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.server.level.DistanceManager;
import net.minecraft.server.level.Ticket;
import net.minecraft.util.SortedArraySet;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A ogni tick vanilla cerca fra tutti i chunk prenotati quelli scaduti; ma quasi nessuno ha una scadenza. */
@Mixin(DistanceManager.class)
public abstract class DistanceManagerMixin {
	@Shadow
	private long ticketTickCounter;
	@Shadow
	@Final
	Long2ObjectOpenHashMap<SortedArraySet<Ticket<?>>> tickets;

	@Unique
	private final LongOpenHashSet magnesium$expiring = new LongOpenHashSet();

	@Inject(method = "addTicket(JLnet/minecraft/server/level/Ticket;)V", at = @At("HEAD"))
	private void magnesium$added(long pos, Ticket<?> ticket, CallbackInfo ci) {
		if (ticket.getType().timeout() != 0) magnesium$expiring.add(pos);
	}

	/** Il ciclo resta quello di vanilla, ma vede solo le posizioni con almeno una scadenza. */
	@WrapOperation(method = "purgeStaleTickets", at = @At(value = "INVOKE", target = "Lit/unimi/dsi/fastutil/longs/Long2ObjectOpenHashMap;long2ObjectEntrySet()Lit/unimi/dsi/fastutil/longs/Long2ObjectMap$FastEntrySet;", remap = false))
	private Long2ObjectMap.FastEntrySet<SortedArraySet<Ticket<?>>> magnesium$onlyExpiring(Long2ObjectOpenHashMap<SortedArraySet<Ticket<?>>> all, Operation<Long2ObjectMap.FastEntrySet<SortedArraySet<Ticket<?>>>> original) {
		// Ogni tanto si passa comunque da tutte, per togliere gli insiemi rimasti vuoti
		if (!ServerToggles.enabled || (ticketTickCounter & 255) == 0) return original.call(all);
		Long2ObjectOpenHashMap<SortedArraySet<Ticket<?>>> some = new Long2ObjectOpenHashMap<>(magnesium$expiring.size());
		for (LongIterator iterator = magnesium$expiring.iterator(); iterator.hasNext(); ) {
			long pos = iterator.nextLong();
			SortedArraySet<Ticket<?>> here = all.get(pos);
			if (here != null) some.put(pos, here);
		}
		return original.call(some);
	}

	@Inject(method = "purgeStaleTickets", at = @At("RETURN"))
	private void magnesium$purged(CallbackInfo ci) {
		magnesium$expiring.removeIf((long pos) -> {
			SortedArraySet<Ticket<?>> here = tickets.get(pos);
			if (here == null) return true;
			if (here.isEmpty()) {
				tickets.remove(pos);
				return true;
			}
			for (Ticket<?> ticket : here) if (ticket.getType().timeout() != 0) return false;
			return true;
		});
	}
}
