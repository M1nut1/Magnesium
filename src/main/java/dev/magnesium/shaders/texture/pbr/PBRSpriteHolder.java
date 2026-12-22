package dev.magnesium.shaders.texture.pbr;

import net.minecraft.client.renderer.texture.TextureAtlasSprite;

public class PBRSpriteHolder {
	protected TextureAtlasSprite normalSprite;
	protected TextureAtlasSprite specularSprite;

	
	public TextureAtlasSprite getNormalSprite() {
		return normalSprite;
	}

	public void setNormalSprite(TextureAtlasSprite sprite) {
		normalSprite = sprite;
	}

	
	public TextureAtlasSprite getSpecularSprite() {
		return specularSprite;
	}

	public void setSpecularSprite(TextureAtlasSprite sprite) {
		specularSprite = sprite;
	}

	public void close() {
		if (normalSprite != null) {
			normalSprite.contents().close();

		}
		if (specularSprite != null) {
			specularSprite.contents().close();
		}
	}
}
