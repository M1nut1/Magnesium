package dev.magnesium.glsl.transform.parameter;

import it.unimi.dsi.fastutil.objects.Object2ObjectMap;
import dev.magnesium.shaders.gl.texture.TextureType;
import dev.magnesium.shaders.helpers.Tri;
import dev.magnesium.glsl.transform.Patch;
import dev.magnesium.shaders.shaderpack.texture.TextureStage;

public class DHParameters extends Parameters {
	public DHParameters(Patch patch, Object2ObjectMap<Tri<String, TextureType, TextureStage>, String> textureMap) {
		super(patch, textureMap);
	}

	@Override
	public TextureStage getTextureStage() {
		return TextureStage.GBUFFERS_AND_SHADOW;
	}


}
