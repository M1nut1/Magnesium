package dev.magnesium.mixin.emf;

import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import dev.magnesium.emf.EMF;
import dev.magnesium.emf.EMFManager;

@Mixin(Minecraft.class)
public abstract class MixinResourceReloadStart {

    @Inject(







            method = "reloadResourcePacks(Z)Ljava/util/concurrent/CompletableFuture;",

            at = @At("HEAD"))
    private void emf$reloadStart(CallbackInfoReturnable<Float> cir) {
        EMF.isLoadingPhase = true;
        if (EMF.testForForgeLoadingError()) return;
        EMFManager.resetInstance();
    }

}


