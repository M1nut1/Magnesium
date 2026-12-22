package dev.magnesium.shaders.texture.pbr;


public interface TextureAtlasExtension {
	
	PBRAtlasHolder getPBRHolder();

	PBRAtlasHolder getOrCreatePBRHolder();
}
