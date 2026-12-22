package dev.magnesium.mixin.emf.rendering.attachments;

import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.entity.layers.CarriedBlockLayer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import dev.magnesium.emf.models.IEMFModel;
import dev.magnesium.emf.models.animation.EMFAttachment;

@Mixin(CarriedBlockLayer.class)
public abstract class Mixin_Enderman_BlockOffset extends RenderLayer {

    public Mixin_Enderman_BlockOffset() {
        super(null);
    }








    @Inject(method = "render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/client/renderer/entity/state/EndermanRenderState;FF)V",
            at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/PoseStack;mulPose(Lorg/joml/Quaternionf;)V", ordinal = 0))

    private void offsetBlock(CallbackInfo ci, @Local(argsOnly = true) PoseStack poseStack) {
        var model = (IEMFModel) getParentModel();
        if (model.emf$isEMFModel()) {
            var root = model.emf$getEMFRootModel();
            var positioner = root.getPositionerForAttachment(EMFAttachment.Type.ENDERMAN);
            if (positioner != null) {
                positioner.accept(poseStack);
            }
        }
    }
}