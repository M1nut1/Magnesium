package dev.magnesium.shaders.pipeline;

import dev.magnesium.shaders.pipeline.programs.ShaderMap;
import dev.magnesium.shaders.uniforms.FrameUpdateNotifier;

public interface ShaderRenderingPipeline extends WorldRenderingPipeline {
	ShaderMap getShaderMap();

	FrameUpdateNotifier getFrameUpdateNotifier();

	boolean shouldOverrideShaders();
}
