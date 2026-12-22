package dev.magnesium.mixin.common;

import com.google.common.collect.Table;
import dev.magnesium.common.CompactNeighbours;
import net.minecraft.world.level.block.state.StateHolder;
import net.minecraft.world.level.block.state.properties.Property;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Map;

@Mixin(StateHolder.class)
public abstract class StateHolderMixin<O, S> {
	@Shadow
	private Table<Property<?>, Comparable<?>, S> neighbours;

	@Inject(method = "populateNeighbours", at = @At("HEAD"), cancellable = true)
	@SuppressWarnings("unchecked")
	private void magnesium$compact(Map<Map<Property<?>, Comparable<?>>, S> all, CallbackInfo ci) {
		if (neighbours != null) return;
		neighbours = CompactNeighbours.create((StateHolder<?, S>) (Object) this, all);
		ci.cancel();
	}
}
