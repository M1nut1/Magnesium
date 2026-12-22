package dev.magnesium.mixin.server.tick;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.magnesium.common.ServerToggles;
import dev.magnesium.common.TickRange;
import it.unimi.dsi.fastutil.longs.Long2LongMap;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import net.minecraft.world.ticks.LevelTicks;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.function.LongPredicate;

/**
 * Acqua, lava e piante in attesa in un chunk fuori dalla zona attiva vengono ricontrollate da vanilla a ogni tick,
 * e con una distanza grande sono migliaia. La risposta cambia solo quando cambia la zona: fino ad allora stanno da
 * parte, poi tornano tutte in elenco e vanilla decide come sempre.
 */
@Mixin(LevelTicks.class)
public abstract class LevelTicksMixin implements TickRange.User {
	@Shadow
	@Final
	private Long2LongMap nextTickForContainer;

	@Unique
	private LongPredicate magnesium$active;
	@Unique
	private TickRange magnesium$range;
	@Unique
	private int magnesium$seen;
	/** Posizioni messe da parte, e quelle scoperte in questo giro. */
	@Unique
	private final LongArrayList magnesium$parked = new LongArrayList(), magnesium$found = new LongArrayList();

	@Override
	public void magnesium$setRange(LongPredicate active, TickRange range) {
		magnesium$active = active;
		magnesium$range = range;
	}

	@Inject(method = "sortContainersToTick", at = @At("HEAD"))
	private void magnesium$unpark(long time, CallbackInfo ci) {
		if (magnesium$range == null || magnesium$parked.isEmpty() || ServerToggles.enabled && magnesium$seen == magnesium$range.magnesium$version()) return;
		for (int i = 0; i < magnesium$parked.size(); i++) {
			// L'evento in testa e' gia' scaduto: `time` basta a farlo riguardare. Se intanto il chunk non c'e' piu', vanilla lo toglie
			long pos = magnesium$parked.getLong(i);
			if (!nextTickForContainer.containsKey(pos)) nextTickForContainer.put(pos, time);
		}
		magnesium$parked.clear();
	}

	@WrapOperation(method = "sortContainersToTick", at = @At(value = "INVOKE", target = "Ljava/util/function/LongPredicate;test(J)Z", remap = false))
	private boolean magnesium$check(LongPredicate check, long pos, Operation<Boolean> original) {
		if (magnesium$range != null && ServerToggles.enabled && !magnesium$active.test(pos)) {
			magnesium$found.add(pos);
			return false;
		}
		return original.call(check, pos);
	}

	@Inject(method = "sortContainersToTick", at = @At("RETURN"))
	private void magnesium$park(long time, CallbackInfo ci) {
		if (magnesium$range == null) return;
		magnesium$seen = magnesium$range.magnesium$version();
		for (int i = 0; i < magnesium$found.size(); i++) {
			long pos = magnesium$found.getLong(i);
			nextTickForContainer.remove(pos);
			magnesium$parked.add(pos);
		}
		magnesium$found.clear();
	}
}
