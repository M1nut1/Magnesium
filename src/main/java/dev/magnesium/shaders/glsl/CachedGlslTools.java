package dev.magnesium.shaders.glsl;

import dev.magnesium.shaders.batching.impl.ordering.RenderOrderManager;
import dev.magnesium.shaders.gl.blending.AlphaTest;
import dev.magnesium.shaders.gl.blending.AlphaTests;
import dev.magnesium.shaders.gl.state.ShaderAttributeInputs;
import dev.magnesium.shaders.gl.texture.TextureType;
import dev.magnesium.shaders.helpers.StringPair;
import dev.magnesium.shaders.helpers.Tri;
import dev.magnesium.shaders.pipeline.transform.PatchShaderType;
import dev.magnesium.shaders.shaderpack.option.ShaderPackOptions;
import dev.magnesium.shaders.shaderpack.texture.TextureStage;
import it.unimi.dsi.fastutil.objects.Object2ObjectMap;

import java.util.EnumMap;
import java.util.Map;
import java.util.TreeSet;

/** {@link GlslTools} che prima guarda se il lavoro e' gia' stato fatto; le librerie si caricano solo se serve. */
final class CachedGlslTools implements GlslTools {
	private static final PatchShaderType[] TYPES = PatchShaderType.values();
	private GlslTools tools;

	private synchronized GlslTools tools() {
		if (tools == null) tools = GlslTools.load();
		return tools;
	}

	private static GlslCache.Key textures(GlslCache.Key key, TextureStage stage, Object2ObjectMap<Tri<String, TextureType, TextureStage>, String> textures) {
		TreeSet<String> sorted = new TreeSet<>();
		if (textures != null) textures.forEach((from, to) -> sorted.add(from + " = " + to));
		return key.add(String.valueOf(stage)).add(String.join("\n", sorted));
	}

	private static String[] pack(Map<PatchShaderType, String> sources) {
		if (sources == null) return null;
		String[] result = new String[TYPES.length];
		for (PatchShaderType type : TYPES) result[type.ordinal()] = sources.get(type);
		return result;
	}

	private static Map<PatchShaderType, String> unpack(String[] sources) {
		if (sources == null) return null;
		Map<PatchShaderType, String> result = new EnumMap<>(PatchShaderType.class);
		for (PatchShaderType type : TYPES) if (sources[type.ordinal()] != null) result.put(type, sources[type.ordinal()]);
		return result;
	}

	@Override
	public Map<PatchShaderType, String> patchVanilla(String name, String vertex, String geometry, String tessControl, String tessEval, String fragment, AlphaTest alpha, boolean isLines, boolean hasChunkOffset, ShaderAttributeInputs inputs, Object2ObjectMap<Tri<String, TextureType, TextureStage>, String> textureMap) {
		if (!GlslCache.isUsable()) return tools().patchVanilla(name, vertex, geometry, tessControl, tessEval, fragment, alpha, isLines, hasChunkOffset, inputs, textureMap);
		GlslCache.Key key = new GlslCache.Key("vanilla").add(vertex).add(geometry).add(tessControl).add(tessEval).add(fragment)
				.add(alpha == null ? null : alpha.function() + " " + Float.floatToIntBits(alpha.reference()) + " " + (alpha == AlphaTests.VERTEX_ALPHA))
				.add(isLines + " " + hasChunkOffset + " " + inputs.hasColor() + " " + inputs.hasTex() + " " + inputs.hasOverlay() + " " + inputs.hasLight() + " " + inputs.hasNormal() + " " + inputs.isNewLines() + " " + inputs.isGlint() + " " + inputs.isText());
		return unpack(GlslCache.get(textures(key, null, textureMap), TYPES.length, () -> pack(tools().patchVanilla(name, vertex, geometry, tessControl, tessEval, fragment, alpha, isLines, hasChunkOffset, inputs, textureMap))));
	}

	@Override
	public Map<PatchShaderType, String> patchComposite(String name, String vertex, String geometry, String fragment, TextureStage stage, Object2ObjectMap<Tri<String, TextureType, TextureStage>, String> textureMap) {
		if (!GlslCache.isUsable()) return tools().patchComposite(name, vertex, geometry, fragment, stage, textureMap);
		GlslCache.Key key = new GlslCache.Key("composite").add(vertex).add(geometry).add(fragment);
		return unpack(GlslCache.get(textures(key, stage, textureMap), TYPES.length, () -> pack(tools().patchComposite(name, vertex, geometry, fragment, stage, textureMap))));
	}

	@Override
	public Map<PatchShaderType, String> patchDHTerrain(String name, String vertex, String tessControl, String tessEval, String geometry, String fragment, Object2ObjectMap<Tri<String, TextureType, TextureStage>, String> textureMap) {
		if (!GlslCache.isUsable()) return tools().patchDHTerrain(name, vertex, tessControl, tessEval, geometry, fragment, textureMap);
		GlslCache.Key key = new GlslCache.Key("dh_terrain").add(vertex).add(tessControl).add(tessEval).add(geometry).add(fragment);
		return unpack(GlslCache.get(textures(key, null, textureMap), TYPES.length, () -> pack(tools().patchDHTerrain(name, vertex, tessControl, tessEval, geometry, fragment, textureMap))));
	}

	@Override
	public String patchCompute(String name, String compute, TextureStage stage, Object2ObjectMap<Tri<String, TextureType, TextureStage>, String> textureMap) {
		if (compute == null || !GlslCache.isUsable()) return tools().patchCompute(name, compute, stage, textureMap);
		GlslCache.Key key = new GlslCache.Key("compute").add(compute);
		return GlslCache.get(textures(key, stage, textureMap), 1, () -> new String[]{tools().patchCompute(name, compute, stage, textureMap)})[0];
	}

	@Override
	public String preprocessGlsl(String source, Iterable<StringPair> defines) {
		if (!GlslCache.isUsable()) return tools().preprocessGlsl(source, defines);
		GlslCache.Key key = new GlslCache.Key("preprocess").add(source);
		for (StringPair define : defines) key.add(define.key()).add(define.value());
		return GlslCache.get(key, 1, () -> new String[]{tools().preprocessGlsl(source, defines)})[0];
	}

	@Override
	public String preprocessProperties(String source, ShaderPackOptions options, Iterable<StringPair> defines) {
		return tools().preprocessProperties(source, options, defines);
	}

	@Override
	public String preprocessProperties(String source, Iterable<StringPair> defines) {
		return tools().preprocessProperties(source, defines);
	}

	@Override
	public RenderOrderManager createOrderManager() {
		return tools().createOrderManager();
	}

	@Override
	public void release() {
		if (tools != null) tools.release();
	}
}
