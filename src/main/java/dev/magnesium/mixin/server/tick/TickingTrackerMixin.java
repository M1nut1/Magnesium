package dev.magnesium.mixin.server.tick;

import dev.magnesium.common.TickRange;
import net.minecraft.server.level.TickingTracker;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(TickingTracker.class)
public abstract class TickingTrackerMixin implements TickRange {
	@Unique
	private int magnesium$version;

	@Inject(method = "setLevel", at = @At("HEAD"))
	private void magnesium$changed(CallbackInfo ci) {
		magnesium$version++;
	}

	@Override
	public int magnesium$version() {
		return magnesium$version;
	}
}
