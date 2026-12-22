package dev.magnesium.mixin.emf;

import org.spongepowered.asm.mixin.Mixin;
import dev.magnesium.emf.models.animation.state.EMFState;


import net.minecraft.client.model.PlayerModel;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;

import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import dev.magnesium.emf.EMF;
import dev.magnesium.emf.models.parts.EMFModelPartRoot;
import dev.magnesium.emf.models.EMFModelHandler;
import dev.magnesium.emf.utils.EMFEntity;
import dev.magnesium.emf.utils.EMFUtils;




@Mixin(value = net.minecraft.client.model.PlayerModel.class, priority = 2000)//higher priority to allow other mods to cancel



public abstract class MixinCapeModels {
    // unneeded now

    @Unique
    private ModelPart emf$capeModelPart = null;

    @Inject(method = "<init>", at = @At("TAIL"))
    private void setEmf$Model(CallbackInfo ci) {
        if (EMF.testForForgeLoadingError()) return;

        var layer = new ModelLayerLocation(EMFUtils.res("minecraft", "player"), "cape");
        ModelPart capeModel = EMFModelHandler.getInstance().injectIntoModelRootGetter(layer, PlayerModel.createMesh(CubeDeformation.NONE,false).getRoot().bake(64,64));

        //separate cape model, if it has a custom jem model
        if (capeModel instanceof EMFModelPartRoot && capeModel.hasChild("cloak")) {
            emf$capeModelPart = capeModel.getChild("cloak");
        }
    }

    @Inject(method = "renderCloak",
            at = @At("HEAD"),
            cancellable = true)
    private void emf$RenderCustomModelOnly(final PoseStack poseStack, final VertexConsumer vertexConsumer, final int i, final int j, final CallbackInfo ci) {
        if (emf$capeModelPart != null) {

            //reset to last pose
            poseStack.popPose();
            poseStack.pushPose();

            EMFEntity emfEntity = EMFState.emfEntity();
            if (!(emfEntity instanceof Player)) return;
            Player player = (Player) emfEntity;

            //if chestplate move cape back
            if (



                 !player.getItemBySlot(EquipmentSlot.CHEST).isEmpty()

            ) {
                poseStack.translate(0.0f, -0.0625f, 0.1875f);
            }else{
                poseStack.translate(0.0f, 0.0f, 0.125f);
            }
            //flip cape
            poseStack.mulPose(Axis.YP.rotationDegrees(180));

            emf$capeModelPart.render(poseStack, vertexConsumer, i, j);

            ci.cancel();
        }
    }


}
