package dev.magnesium.mixin.emf.rendering;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;

import net.minecraft.client.renderer.MultiBufferSource;

import net.minecraft.client.renderer.RenderType;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import dev.magnesium.emf.EMFManager;
import dev.magnesium.emf.models.animation.state.EMFEntityRenderState;
import dev.magnesium.emf.models.animation.state.EMFState;
import dev.magnesium.etf.features.state.ETFEntityRenderState;
import dev.magnesium.etf.features.state.ETFState;
import dev.magnesium.etf.utils.ETFEntity;













































import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;

@Mixin(BlockEntityWithoutLevelRenderer.class)
public class MixinBlockEntityWithoutLevelRenderer_skull {


    @Inject(method = "renderByItem",
            at = @At(value = "INVOKE",
                    target =



    "Lnet/minecraft/client/renderer/blockentity/SkullBlockRenderer;getRenderType(Lnet/minecraft/world/level/block/SkullBlock$Type;Lcom/mojang/authlib/GameProfile;)Lnet/minecraft/client/renderer/RenderType;",

                    shift = At.Shift.BEFORE))
    private void emf$setRenderFactory(final ItemStack itemStack, final ItemDisplayContext itemDisplayContext, final PoseStack poseStack, final MultiBufferSource multiBufferSource, final int i, final int j, final CallbackInfo ci) {
        var state = EMFState.state();
        if (state != null) state.setLayerFactory(RenderType::entityCutoutNoCullZOffset);
    }


}

