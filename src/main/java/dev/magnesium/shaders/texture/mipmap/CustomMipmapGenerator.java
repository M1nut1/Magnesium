package dev.magnesium.shaders.texture.mipmap;

import com.mojang.blaze3d.platform.NativeImage;

public interface CustomMipmapGenerator {
	NativeImage[] generateMipLevels(NativeImage[] image, int mipLevel);

	interface Provider {
		
		CustomMipmapGenerator getMipmapGenerator();
	}
}
