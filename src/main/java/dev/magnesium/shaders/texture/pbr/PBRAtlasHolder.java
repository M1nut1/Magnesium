package dev.magnesium.shaders.texture.pbr;


public class PBRAtlasHolder {
	protected PBRAtlasTexture normalAtlas;
	protected PBRAtlasTexture specularAtlas;

	
	public PBRAtlasTexture getNormalAtlas() {
		return normalAtlas;
	}

	public void setNormalAtlas(PBRAtlasTexture atlas) {
		normalAtlas = atlas;
	}

	
	public PBRAtlasTexture getSpecularAtlas() {
		return specularAtlas;
	}

	public void setSpecularAtlas(PBRAtlasTexture atlas) {
		specularAtlas = atlas;
	}

	public void cycleAnimationFrames() {
		if (normalAtlas != null) {
			normalAtlas.cycleAnimationFrames();
		}
		if (specularAtlas != null) {
			specularAtlas.cycleAnimationFrames();
		}
	}
}
