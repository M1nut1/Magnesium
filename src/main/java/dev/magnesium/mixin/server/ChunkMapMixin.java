package dev.magnesium.mixin.server;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import it.unimi.dsi.fastutil.objects.ObjectCollection;
import it.unimi.dsi.fastutil.objects.ObjectIterator;
import it.unimi.dsi.fastutil.objects.ObjectIterators;
import net.minecraft.server.level.ChunkHolder;
import net.minecraft.server.level.ChunkMap;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;


/**
 * A ogni tick vanilla ripassa tutti i chunk caricati cercando quelli da salvare, ma ognuno si puo' salvare al
 * massimo ogni 10 secondi. Basta guardare due volte al secondo; se c'e' lavoro arretrato si torna a ogni tick.
 */
@Mixin(ChunkMap.class)
public abstract class ChunkMapMixin {
	@Unique
	private int magnesium$ticksToScan;
	@Unique
	private int magnesium$saved;

	@WrapOperation(method = "processUnloads", at = @At(value = "INVOKE", target = "Lit/unimi/dsi/fastutil/objects/ObjectCollection;iterator()Lit/unimi/dsi/fastutil/objects/ObjectIterator;", remap = false))
	private ObjectIterator<?> magnesium$scan(ObjectCollection<?> holders, Operation<ObjectIterator<?>> original) {
		if (--magnesium$ticksToScan > 0) return ObjectIterators.EMPTY_ITERATOR;
		magnesium$ticksToScan = 10;
		magnesium$saved = 0;
		return original.call(holders);
	}

	@Inject(method = "saveChunkIfNeeded", at = @At("RETURN"))
	private void magnesium$count(ChunkHolder holder, CallbackInfoReturnable<Boolean> cir) {
		// Vanilla ne salva al massimo 20 per giro: se ci si arriva, probabilmente ce ne sono altri
		if (cir.getReturnValueZ() && ++magnesium$saved >= 20) magnesium$ticksToScan = 0;
	}
}
