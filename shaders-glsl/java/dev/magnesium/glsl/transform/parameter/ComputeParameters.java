package dev.magnesium.glsl.transform.parameter;

import it.unimi.dsi.fastutil.objects.Object2ObjectMap;
import dev.magnesium.shaders.gl.blending.AlphaTest;
import dev.magnesium.shaders.gl.texture.TextureType;
import dev.magnesium.shaders.helpers.Tri;
import dev.magnesium.glsl.transform.Patch;
import dev.magnesium.shaders.shaderpack.texture.TextureStage;

public class ComputeParameters extends TextureStageParameters {
	// WARNING: adding new fields requires updating hashCode and equals methods!

	public ComputeParameters(Patch patch, TextureStage stage,
							 Object2ObjectMap<Tri<String, TextureType, TextureStage>, String> textureMap) {
		super(patch, stage, textureMap);
	}

	@Override
	public AlphaTest getAlphaTest() {
		return AlphaTest.ALWAYS;
	}

	// since this class has no fields, hashCode() and equals() are inherited from
	// TextureStageParameters
}
