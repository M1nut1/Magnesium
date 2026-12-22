package dev.magnesium.mixin.etf.vertexconsumers;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.SpriteCoordinateExpander;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;
import dev.magnesium.etf.ETF;
import dev.magnesium.etf.features.ETFManager;
import dev.magnesium.etf.features.texture_handlers.ETFPalettedTextures;
import dev.magnesium.etf.utils.ETFUtils2;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import dev.magnesium.etf.features.texture_handlers.ETFTexture;
import dev.magnesium.etf.utils.ETFVertexConsumer;

import net.minecraft.client.renderer.RenderType;
import dev.magnesium.etf.utils.URenderTypeToVertexConsumer;

@Mixin(SpriteCoordinateExpander.class)
public class MixinSpriteCoordExpander implements ETFVertexConsumer {

    @Shadow
    @Final
    private VertexConsumer delegate;

    @Unique
    private @Nullable ETFVertexConsumer etfDelegate() {
        if (delegate instanceof ETFVertexConsumer etfDelegate) {
            return etfDelegate;
        } else {
            return null;
        }
    }






    @Shadow
    @Final
    public TextureAtlasSprite sprite;


    /**
     * Maps a sprite name to the texture identifier ETF should treat it as, or {@link #etf$NOT_TRIM} for sprites that
     * are not armor trims.
     */
    @Unique
    private static final Map<ResourceLocation, ResourceLocation> etf$TRIM_TEXTURE_IDS = new ConcurrentHashMap<>();
    @Unique
    private static final ResourceLocation etf$NOT_TRIM = ETFUtils2.res("etf", "not_trim");

    /**
     * Armor trims are rendered from a shared atlas, so the delegate buffer only knows the atlas texture.
     * Resolve the trim back to its own texture identifier so emissive and enchanted trim textures can be found and
     * rendered by the regular model part logic.
     */
    @Unique
    private @Nullable ETFTexture etf$getTrimTexture() {
        if (!ETF.config().getConfig().enableArmorAndTrims) return null;













        if (sprite == null) return null;

        ResourceLocation spriteName = sprite.contents().name();
        ResourceLocation textureId = etf$TRIM_TEXTURE_IDS.computeIfAbsent(spriteName, name -> {
            String path = name.getPath();
            //1.21.2+ "trims/entity/<layer>/<pattern>_<material>", prior "trims/models/armor/<pattern>_<material>"
            if (path.startsWith("trims/entity/") || path.startsWith("trims/models/armor/")) {
                return ETFUtils2.res(name.getNamespace(), "textures/" + path + ".png");
            }
            return etf$NOT_TRIM;
        });
        if (textureId == etf$NOT_TRIM) return null;


        ETFTexture texture = ETFManager.getInstance().getETFTextureNoVariation(textureId);
        return texture.isEmissive() || texture.isEnchanted() ? texture : null;
    }

    @Override
    public ETFTexture etf$getETFTexture() {
        ETFTexture trim = etf$getTrimTexture();
        if (trim != null) return trim;

        var etf = etfDelegate();
        if (etf != null) {
            return etf.etf$getETFTexture();
        }
        return null;
    }

    @Override
    public URenderTypeToVertexConsumer etf$getProvider() {
        var etf = etfDelegate();
        if (etf != null) {
            return etf.etf$getProvider();

        }
        return null;
    }

    @Override
    public RenderType etf$getRenderLayer() {
        var etf = etfDelegate();
        if (etf != null) {
            return etf.etf$getRenderLayer();
        }
        return null;
    }

    @Override
    public void etf$initETFVertexConsumer(URenderTypeToVertexConsumer provider, RenderType renderLayer) {
        var etf = etfDelegate();
        if (etf != null) {
            etf.etf$initETFVertexConsumer(provider, renderLayer);
        }
    }
}
