package dev.magnesium.mixin.emf;


import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import dev.magnesium.emf.EMF;
import dev.magnesium.emf.models.animation.state.EMFState;
import dev.magnesium.emf.utils.EMFLODHandler;

/**
 * This mixin is used to get the current FOV value from the game renderer.
 * less impactful than collecting all the values required and calling the method itself
 */
@Mixin(GameRenderer.class)
public class MixinGameRenderer {


    @Inject(method = "getFov",
            at = @At(value = "RETURN"))
    private void emf$captureFov(final CallbackInfoReturnable<



                    Double

                    > cir) {
        if (EMF.config().getConfig().animationLODDistance != 0) {
            EMFLODHandler.lastFOV = (double) cir.getReturnValue();
        }
    }


    @Inject(method = "render",
            at = @At(value = "HEAD"))
    private void emf$injectCounter(final CallbackInfo ci) {
        EMFState.incFrameCount();
    }
}