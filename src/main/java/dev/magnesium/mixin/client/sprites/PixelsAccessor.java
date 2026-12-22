package dev.magnesium.mixin.client.sprites;

import com.mojang.blaze3d.platform.NativeImage;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(NativeImage.class)
public interface PixelsAccessor {
	@Accessor("pixels")
	long magnesium$getPixels();
}
