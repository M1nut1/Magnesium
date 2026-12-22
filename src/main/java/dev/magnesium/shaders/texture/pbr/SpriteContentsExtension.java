package dev.magnesium.shaders.texture.pbr;


public interface SpriteContentsExtension {
	
	PBRSpriteHolder getPBRHolder();

	PBRSpriteHolder getOrCreatePBRHolder();
}
