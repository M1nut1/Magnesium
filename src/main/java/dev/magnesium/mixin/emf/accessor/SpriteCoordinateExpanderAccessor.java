package dev.magnesium.mixin.emf.accessor;

import org.spongepowered.asm.mixin.Mixin;

import net.minecraft.client.renderer.SpriteCoordinateExpander;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import org.spongepowered.asm.mixin.gen.Accessor;

/// Used to re-wrap a replacement vertex consumer with the same sprite, see EMFModelPart.testForBuildingException()
@Mixin(SpriteCoordinateExpander.class)
public interface SpriteCoordinateExpanderAccessor {
    @Accessor("sprite")
    TextureAtlasSprite emf$getSprite();
}





