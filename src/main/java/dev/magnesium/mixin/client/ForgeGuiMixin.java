package dev.magnesium.mixin.client;

import dev.magnesium.client.HudBatcher;
import net.minecraftforge.client.gui.overlay.ForgeGui;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = ForgeGui.class, remap = false)
public abstract class ForgeGuiMixin {
	@Inject(method = {"renderHealth", "renderFood", "renderArmor", "renderAir", "renderHealthMount"}, at = @At("HEAD"))
	private void magnesium$begin(CallbackInfo ci) {
		HudBatcher.begin();
	}

	// Prima di spegnere la trasparenza, non dopo
	@Inject(method = {"renderHealth", "renderFood", "renderArmor", "renderAir", "renderHealthMount"}, at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/systems/RenderSystem;disableBlend()V"))
	private void magnesium$flush(CallbackInfo ci) {
		HudBatcher.flush();
	}

	@Inject(method = {"renderHealth", "renderFood", "renderArmor", "renderAir", "renderHealthMount"}, at = @At("RETURN"))
	private void magnesium$end(CallbackInfo ci) {
		HudBatcher.end();
	}
}
