package dev.magnesium.mixin.common;

import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.SynchedEntityData;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Arrays;

/**
 * Ogni entita' legge i propri dati decine di volte per tick e per fotogramma, e vanilla prende un lock ogni volta.
 * Le voci pero' si aggiungono solo mentre l'entita' viene costruita: dopo, basta un array.
 */
@Mixin(SynchedEntityData.class)
public abstract class SynchedEntityDataMixin {
	@Shadow
	@Final
	private Int2ObjectMap<SynchedEntityData.DataItem<?>> itemsById;

	@Unique
	private volatile SynchedEntityData.DataItem<?>[] magnesium$items = new SynchedEntityData.DataItem<?>[24];

	@Inject(method = "createDataItem", at = @At("RETURN"))
	private void magnesium$store(EntityDataAccessor<?> accessor, Object value, CallbackInfo ci) {
		int id = accessor.getId();
		synchronized (itemsById) {
			SynchedEntityData.DataItem<?>[] items = magnesium$items;
			if (id >= items.length) items = Arrays.copyOf(items, Math.max(id + 1, items.length * 2));
			items[id] = itemsById.get(id);
			magnesium$items = items;
		}
	}

	/**
	 * @author Magnesium
	 * @reason Percorso caldissimo: un inject allocherebbe un oggetto a ogni lettura
	 */
	@Overwrite
	@SuppressWarnings("unchecked")
	private <T> SynchedEntityData.DataItem<T> getItem(EntityDataAccessor<T> accessor) {
		int id = accessor.getId();
		SynchedEntityData.DataItem<?>[] items = magnesium$items;
		return id < items.length ? (SynchedEntityData.DataItem<T>) items[id] : null;
	}
}
