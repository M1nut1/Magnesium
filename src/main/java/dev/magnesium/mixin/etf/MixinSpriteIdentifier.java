package dev.magnesium.mixin.etf;

import com.llamalad7.mixinextras.sugar.Local;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import dev.magnesium.etf.features.ETFManager;
import dev.magnesium.etf.features.state.ETFState;
import dev.magnesium.etf.features.texture_handlers.ETFTexture;
import com.mojang.blaze3d.vertex.VertexConsumer;

import java.util.function.Function;

import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.SpriteCoordinateExpander;
import net.minecraft.client.resources.model.Material;
import net.minecraft.resources.ResourceLocation;
import dev.magnesium.etf.utils.ETFUtils2;



@Mixin(Material.class)

public class MixinSpriteIdentifier {
// 26.2+ no longer creates the buffer here, see Mixin_ModelRenderer for the 26.2+ equivalent

    @Inject(method =








            "buffer(Lnet/minecraft/client/renderer/MultiBufferSource;Ljava/util/function/Function;)Lcom/mojang/blaze3d/vertex/VertexConsumer;",

            at = @At(value = "RETURN"), cancellable = true)
    private void etf$modifyIfRequired(CallbackInfoReturnable<VertexConsumer> cir,
                                      @Local(argsOnly = true) net.minecraft.client.renderer.MultiBufferSource vertexConsumers,
                                      @Local(argsOnly = true) Function<ResourceLocation, RenderType> layerFactory) {

        if (cir.getReturnValue() instanceof SpriteCoordinateExpander spriteTexturedVertexConsumer) {
            //infer actual texture
            ResourceLocation actualTexture = ETFUtils2.getTextureOfSprite(spriteTexturedVertexConsumer.sprite.contents().name());

            ETFTexture texture = ETFManager.getInstance().getETFTextureVariant(actualTexture, ETFState.state());

            //if texture is emissive or a variant then replace with a non sprite vertex consumer like regular entities
            if (!actualTexture.equals(texture.thisIdentifier) || texture.isEmissive() || texture.isEnchanted()) {
                ETFState.pushRenderLayerModifyState(false);
                RenderType layer = layerFactory.apply(texture.thisIdentifier);
                ETFState.popRenderLayerModifyState();
                if (layer != null) {
                    VertexConsumer consumer = vertexConsumers.getBuffer(layer);
                    //noinspection ConstantValue
                    if (consumer != null) {
                        cir.setReturnValue(consumer);
                    }
                }
            }
        }
    }

}
