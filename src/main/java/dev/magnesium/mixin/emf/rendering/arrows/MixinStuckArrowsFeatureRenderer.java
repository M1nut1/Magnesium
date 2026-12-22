package dev.magnesium.mixin.emf.rendering.arrows;


import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.datafixers.util.Pair;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;

import net.minecraft.client.renderer.MultiBufferSource;

import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.layers.StuckInBodyLayer;
import org.spongepowered.asm.mixin.Final;







import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import dev.magnesium.emf.EMF;
import dev.magnesium.emf.models.IEMFModel;
import dev.magnesium.emf.models.animation.state.EMFState;
import dev.magnesium.emf.models.parts.EMFModelPartRoot;
import dev.magnesium.emf.models.parts.EMFModelPartVanilla;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

@Mixin(StuckInBodyLayer.class)
public abstract class MixinStuckArrowsFeatureRenderer





    <T extends LivingEntity, M extends PlayerModel<T>> extends RenderLayer<T, M>

{





















    public MixinStuckArrowsFeatureRenderer(final RenderLayerParent<T, M> renderer) {
        super(renderer);
    }
    @Shadow protected abstract int numStuck(final T entity);
    @Shadow protected abstract void renderStuckItem(final PoseStack poseStack, final MultiBufferSource buffer, final int packedLight, final Entity entity, final float x, final float y, final float z, final float partialTick);








    private static final String RENDER_METHOD = "render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/world/entity/LivingEntity;FFFFFF)V";



    @Inject(method = RENDER_METHOD, at = @At(value = "HEAD"), cancellable = true)
    private void emf$start(





            final PoseStack poseStack, final MultiBufferSource buffer, final int packedLight, final T livingEntity, final float limbSwing, final float limbSwingAmount, final float partialTicks, final float ageInTicks, final float netHeadYaw, final float headPitch, final CallbackInfo ci

    ) {
        EMFState.isInGroundOverride = true;
        //noinspection deprecation
        if(((IEMFModel)this.getParentModel()).emf$isEMFModel() && EMF.enableStuckArrowMixin){
            ci.cancel();

            var root = ((IEMFModel) this.getParentModel()).emf$getEMFRootModel();

            int i = this.numStuck(



                    livingEntity

                );
            RandomSource randomSource = RandomSource.create(



                    livingEntity.getId()

                );
            if (i > 0) {
                for(int j = 0; j < i; ++j) {
                    Random partRand = new Random(j);
                    poseStack.pushPose();




                    List<ModelPart> list = new ArrayList<>(root.getAllVanillaPartsEMF());


                    // For the ISMAH mod
                    if (EMFState.isInHand) {
                        for (EMFModelPartVanilla part : root.getAllVanillaPartsEMF()) {
                            if (part.isPlayerArm) {
                                list = new ArrayList<>(List.of(part));
                            }
                        }
                    }

                    Pair<ModelPart,Runnable> modelPart = emf$bestFromListMutable(list, partRand, poseStack, true);
                    if (modelPart == null) {
                        EMFState.isInGroundOverride = false;
                        poseStack.popPose();
                        return;
                    }

                    modelPart.getSecond().run();//transforms
//                    modelPart.translateAndRotate(poseStack);

                    float f = randomSource.nextFloat();
                    float g = randomSource.nextFloat();
                    float h = randomSource.nextFloat();












                    if (!modelPart.getFirst().cubes.isEmpty()) {
                        ModelPart.Cube cube = modelPart.getFirst().getRandomCube(randomSource);
                        float k = Mth.lerp(f, cube.minX, cube.maxX) / 16.0F;
                        float l = Mth.lerp(g, cube.minY, cube.maxY) / 16.0F;
                        float m = Mth.lerp(h, cube.minZ, cube.maxZ) / 16.0F;
                        poseStack.translate(k, l, m);
                    }




                    f = -1.0F * (f * 2.0F - 1.0F);
                    g = -1.0F * (g * 2.0F - 1.0F);
                    h = -1.0F * (h * 2.0F - 1.0F);





                    this.renderStuckItem(poseStack, buffer, packedLight, livingEntity, f, g, h, partialTicks);

                    poseStack.popPose();
                }
            }

        }
    }

    @Inject(method = RENDER_METHOD, at = @At(value = "RETURN"))
    private void emf$end(CallbackInfo ci) {
        EMFState.isInGroundOverride = false;
    }



    @Unique
    @Nullable
    private Pair<ModelPart,Runnable> emf$bestFromListMutable(List<ModelPart> partsMutable, Random randomSource, PoseStack poseStack, boolean firstIteration) {
        Collections.shuffle(partsMutable, randomSource);
        //try children instead
        for (ModelPart modelPart : partsMutable) {
            if (modelPart.visible) {
                if (!modelPart.cubes.isEmpty() && !modelPart.skipDraw) {
                    return Pair.of(modelPart, () -> modelPart.translateAndRotate(poseStack));
                }
                if (modelPart.children.isEmpty())continue;

                var child = emf$bestFromListMutable(new ArrayList<>(modelPart.children.values()), randomSource, poseStack, false);
                if (child != null){
                    var runnable = child.getSecond();
                    return Pair.of(child.getFirst(), () -> {
                        modelPart.translateAndRotate(poseStack);
                        runnable.run();
                    });
                }
            }
        }
        if (firstIteration && !partsMutable.isEmpty()) {
            //noinspection SequencedCollectionMethodCanBeUsed
            var part = partsMutable.get(0);
            return Pair.of(part, () -> part.translateAndRotate(poseStack));
        }
        return null;
    }
}
