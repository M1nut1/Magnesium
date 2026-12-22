package dev.magnesium.mixin.etf.vertexconsumers;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import dev.magnesium.etf.features.ETFManager;
import dev.magnesium.etf.features.texture_handlers.ETFTexture;
import dev.magnesium.etf.utils.ETFRenderLayerWithTexture;
import dev.magnesium.etf.utils.ETFVertexConsumer;
import com.mojang.blaze3d.vertex.BufferBuilder;

import java.util.Optional;

import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import dev.magnesium.etf.utils.URenderTypeToVertexConsumer;

@Mixin(BufferBuilder.class)
public class MixinBufferBuilder implements ETFVertexConsumer {

    @Unique
    private URenderTypeToVertexConsumer etf$provider = null;
    @Unique
    private RenderType etf$renderLayer = null;
    @Unique
    private ETFTexture etf$ETFTexture = null;

    @Override
    public ETFTexture etf$getETFTexture() {
        return etf$ETFTexture;
    }

    @Override
    public URenderTypeToVertexConsumer etf$getProvider() {
        return etf$provider;
    }

    @Override
    public RenderType etf$getRenderLayer() {
        return etf$renderLayer;
    }

    @Override
    public void etf$initETFVertexConsumer(URenderTypeToVertexConsumer provider, RenderType renderLayer) {
        etf$provider = provider;

        etf$renderLayer = renderLayer;

        //todo sprites give atlas texture here
        if (renderLayer instanceof ETFRenderLayerWithTexture etfRenderLayerWithTexture) {
            Optional<ResourceLocation> possibleId = etfRenderLayerWithTexture.etf$getId();
            possibleId.ifPresent(identifier -> etf$ETFTexture = ETFManager.getInstance().parseETFTexture(identifier));
        }
//        else {
//            etf$ETFTexture = null;
//        }
    }
}
