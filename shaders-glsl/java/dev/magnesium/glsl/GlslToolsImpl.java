package dev.magnesium.glsl;

import dev.magnesium.shaders.gl.IrisLimits;
import dev.magnesium.shaders.gl.blending.AlphaTest;
import dev.magnesium.shaders.gl.shader.ShaderCompileException;
import dev.magnesium.shaders.gl.state.ShaderAttributeInputs;
import dev.magnesium.shaders.gl.texture.TextureType;
import dev.magnesium.shaders.helpers.Tri;
import dev.magnesium.shaders.shaderpack.texture.TextureStage;
import it.unimi.dsi.fastutil.objects.Object2ObjectMap;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import dev.magnesium.glsl.order.GraphTranslucencyRenderOrderManager;
import dev.magnesium.glsl.preprocess.JcppProcessor;
import dev.magnesium.glsl.preprocess.PropertiesPreprocessor;
import dev.magnesium.glsl.transform.TransformPatcher;
import dev.magnesium.shaders.batching.impl.ordering.RenderOrderManager;
import dev.magnesium.shaders.glsl.GlslTools;
import dev.magnesium.shaders.helpers.StringPair;
import dev.magnesium.shaders.pipeline.transform.PatchShaderType;
import dev.magnesium.shaders.shaderpack.option.ShaderPackOptions;

public final class GlslToolsImpl implements GlslTools {
	@Override
	public Map<PatchShaderType, String> patchVanilla(String name, String vertex, String geometry, String tessControl, String tessEval, String fragment, AlphaTest alpha, boolean isLines, boolean hasChunkOffset, ShaderAttributeInputs inputs, Object2ObjectMap<Tri<String, TextureType, TextureStage>, String> textureMap) {
		return TransformPatcher.patchVanilla(name, vertex, geometry, tessControl, tessEval, fragment, alpha, isLines, hasChunkOffset, inputs, textureMap);
	}

	@Override
	public Map<PatchShaderType, String> patchComposite(String name, String vertex, String geometry, String fragment, TextureStage stage, Object2ObjectMap<Tri<String, TextureType, TextureStage>, String> textureMap) {
		return TransformPatcher.patchComposite(name, vertex, geometry, fragment, stage, textureMap);
	}

	@Override
	public Map<PatchShaderType, String> patchDHTerrain(String name, String vertex, String tessControl, String tessEval, String geometry, String fragment, Object2ObjectMap<Tri<String, TextureType, TextureStage>, String> textureMap) {
		return TransformPatcher.patchDHTerrain(name, vertex, tessControl, tessEval, geometry, fragment, textureMap);
	}

	@Override
	public String patchCompute(String name, String compute, TextureStage stage, Object2ObjectMap<Tri<String, TextureType, TextureStage>, String> textureMap) {
		return TransformPatcher.patchCompute(name, compute, stage, textureMap);
	}

	@Override
	public String preprocessGlsl(String source, Iterable<StringPair> defines) {
		return JcppProcessor.glslPreprocessSource(source, defines);
	}

	@Override
	public String preprocessProperties(String source, ShaderPackOptions options, Iterable<StringPair> defines) {
		return PropertiesPreprocessor.preprocessSource(source, options, defines);
	}

	@Override
	public String preprocessProperties(String source, Iterable<StringPair> defines) {
		return PropertiesPreprocessor.preprocessSource(source, defines);
	}

	@Override
	public void release() {
		TransformPatcher.release();
	}

	@Override
	public RenderOrderManager createOrderManager() {
		return new GraphTranslucencyRenderOrderManager();
	}
}
