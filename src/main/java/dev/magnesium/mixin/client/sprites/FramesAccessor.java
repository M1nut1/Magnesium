package dev.magnesium.mixin.client.sprites;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.renderer.texture.SpriteContents;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(SpriteContents.class)
public interface FramesAccessor {
	@Accessor("byMipLevel")
	NativeImage[] magnesium$getImages();
}
