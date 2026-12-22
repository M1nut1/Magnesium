package dev.magnesium.mixin.emf.rendering;

import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import dev.magnesium.emf.EMF;
import dev.magnesium.emf.EMFManager;
import dev.magnesium.emf.models.IEMFModel;
import dev.magnesium.emf.models.animation.math.EMFMath;
import dev.magnesium.emf.models.animation.state.EMFEntityRenderState;
import dev.magnesium.emf.models.animation.state.EMFState;
import dev.magnesium.emf.models.parts.EMFModelPartVanilla;
import dev.magnesium.emf.utils.EMFEntity;
import dev.magnesium.etf.features.state.ETFEntityRenderState;
import dev.magnesium.etf.features.state.ETFState;
import dev.magnesium.etf.features.state.HoldsETFRenderState;
import dev.magnesium.etf.utils.ETFEntity;


import net.minecraft.client.renderer.entity.player.PlayerRenderer;

























@Mixin(PlayerRenderer.class)
public abstract class MixinPlayerEntityRenderer {



    @Inject(method = "renderHand", at = @At(value = "HEAD"))
    private void emf$setHandAnimState(CallbackInfo ci, @Local(argsOnly = true, ordinal = 0) ModelPart modelPart) {
        // Before visibility checks
        var state = EMFEntityRenderState.manualPlayerState();
        state.setIsFirstPersonHand(true);
        ETFState.mount(state);
        if (modelPart instanceof EMFModelPartVanilla vanilla) {
            // flag this for later submit render (also used for pre 1.21.9 identification)
            vanilla.isPlayerArm = true;
        }
    }

















    @Inject(method = "renderHand", at = @At(value = "RETURN"))
    private void emf$unsetHand(final CallbackInfo ci) {
        var state = EMFState.state();
        if (state == null || !state.isManualPlayerState()) return;
        ETFState.unMount();
    }


}