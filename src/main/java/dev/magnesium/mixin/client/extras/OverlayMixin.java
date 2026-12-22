package dev.magnesium.mixin.client.extras;

import dev.magnesium.client.options.ExtraEffects;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraftforge.client.gui.overlay.ForgeGui;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ForgeGui.class)
public abstract class OverlayMixin {
	@Inject(method = "render", at = @At("TAIL"))
	private void magnesium$overlay(GuiGraphics graphics, float partialTick, CallbackInfo ci) {
		ExtraEffects.drawOverlay(graphics);
	}
}
