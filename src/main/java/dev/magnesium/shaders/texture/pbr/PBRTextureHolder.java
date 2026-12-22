package dev.magnesium.shaders.texture.pbr;

import net.minecraft.client.renderer.texture.AbstractTexture;

public interface PBRTextureHolder {
	
	AbstractTexture normalTexture();

	
	AbstractTexture specularTexture();
}
