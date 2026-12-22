package dev.magnesium.mixin.client.extras;

import dev.magnesium.client.options.Extra;
import net.minecraft.client.gui.components.toasts.AdvancementToast;
import net.minecraft.client.gui.components.toasts.RecipeToast;
import net.minecraft.client.gui.components.toasts.Toast;
import net.minecraft.client.gui.components.toasts.ToastComponent;
import net.minecraft.client.gui.components.toasts.TutorialToast;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Gli avvisi del gioco, come un pacchetto di risorse rotto, si vedono sempre. */
@Mixin(ToastComponent.class)
public abstract class ToastSwitchMixin {
	@Inject(method = "addToast", at = @At("HEAD"), cancellable = true)
	private void magnesium$skip(Toast toast, CallbackInfo ci) {
		if (Extra.TOASTS.isOff() && (toast instanceof AdvancementToast || toast instanceof RecipeToast || toast instanceof TutorialToast)) ci.cancel();
	}
}
