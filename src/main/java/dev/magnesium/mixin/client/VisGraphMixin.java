package dev.magnesium.mixin.client;

import dev.magnesium.client.FastVisGraph;
import dev.magnesium.client.Toggles;
import dev.magnesium.natives.Natives;
import net.minecraft.client.renderer.chunk.VisGraph;
import net.minecraft.client.renderer.chunk.VisibilitySet;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.BitSet;

@Mixin(VisGraph.class)
public abstract class VisGraphMixin {
	@Shadow
	@Final
	private BitSet bitSet;
	@Shadow
	private int empty;

	@Inject(method = "resolve", at = @At("HEAD"), cancellable = true)
	private void magnesium$resolve(CallbackInfoReturnable<VisibilitySet> cir) {
		// Gli altri due casi (quasi vuota, tutta piena) sono gia' immediati in vanilla
		if (Natives.AVAILABLE && Toggles.enabled && 4096 - empty >= 256 && empty != 0) cir.setReturnValue(FastVisGraph.resolve(bitSet));
	}
}
