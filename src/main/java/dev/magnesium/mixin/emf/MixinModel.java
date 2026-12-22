package dev.magnesium.mixin.emf;


import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.RenderType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import dev.magnesium.emf.EMF;
import dev.magnesium.emf.models.animation.state.EMFState;
import dev.magnesium.emf.models.parts.EMFModelPart;
import dev.magnesium.emf.models.parts.EMFModelPartRoot;
import dev.magnesium.emf.models.parts.EMFModelPartVanilla;
import dev.magnesium.emf.models.IEMFModel;
import dev.magnesium.emf.EMFManager;

import java.util.function.Function;


@Mixin(Model.class)
public class MixinModel implements IEMFModel {
    @Unique
    private EMFModelPartRoot emf$thisEMFModelRoot = null;






















    @Inject(method = "<init>",
            at = @At(value = "TAIL"))
    private void emf$discoverEMFModel(CallbackInfo ci) {
        if (EMF.testForForgeLoadingError()) return;
        emf$thisEMFModelRoot = EMFManager.lastCreatedRootModelPart;
        EMFManager.lastCreatedRootModelPart = null;
    }



    @Override
    public boolean emf$isEMFModel() {
        return emf$thisEMFModelRoot != null;
    }

    @Override
    public EMFModelPartRoot emf$getEMFRootModel() {
        return emf$thisEMFModelRoot;
    }


    @Inject(method = "renderType",
            at = @At(value = "HEAD"))
    private void emf$discoverEMFModel(CallbackInfoReturnable<RenderType> cir) {
        var state = EMFState.state();
        if (state == null) return;
        state.setLayerFactory(((Model) ((Object) this)).renderType);
    }
}
