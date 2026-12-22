package dev.magnesium.mixin.client.load;

import dev.magnesium.client.LoadTimes;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.worldselection.WorldOpenFlows;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(WorldOpenFlows.class)
public abstract class WorldOpenFlowsMixin {
	@Inject(method = "loadLevel", at = @At("HEAD"))
	private void magnesium$open(Screen lastScreen, String level, CallbackInfo ci) {
		LoadTimes.openingWorld();
	}
}
