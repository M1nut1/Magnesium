package dev.magnesium.mixin.client.ui;

import dev.magnesium.client.UiPolicy;
import net.minecraft.client.KeyboardHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(KeyboardHandler.class)
public abstract class KeyboardInputMixin {
	@Inject(method = {"keyPress", "charTyped"}, at = @At("HEAD"))
	private void magnesium$input(CallbackInfo ci) {
		UiPolicy.onInput();
	}
}
