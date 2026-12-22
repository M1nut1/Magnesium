package dev.magnesium.shaders.glsl;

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
import dev.magnesium.shaders.batching.impl.ordering.RenderOrderManager;
import dev.magnesium.shaders.helpers.StringPair;
import dev.magnesium.shaders.pipeline.transform.PatchShaderType;
import dev.magnesium.shaders.shaderpack.option.ShaderPackOptions;

/**
 * Le parti del motore degli shader che usano librerie esterne (lettura e riscrittura del GLSL). Sono gia' compilate
 * in src/main/resources/dev/magnesium/glsl, coi sorgenti nella cartella "shaders-glsl" del progetto: cosi' MCreator
 * compila il resto senza dover scaricare quelle librerie.
 */
public interface GlslTools {
	GlslTools INSTANCE = new CachedGlslTools();

	Map<PatchShaderType, String> patchVanilla(String name, String vertex, String geometry, String tessControl, String tessEval, String fragment, AlphaTest alpha, boolean isLines, boolean hasChunkOffset, ShaderAttributeInputs inputs, Object2ObjectMap<Tri<String, TextureType, TextureStage>, String> textureMap);

	Map<PatchShaderType, String> patchComposite(String name, String vertex, String geometry, String fragment, TextureStage stage, Object2ObjectMap<Tri<String, TextureType, TextureStage>, String> textureMap);

	Map<PatchShaderType, String> patchDHTerrain(String name, String vertex, String tessControl, String tessEval, String geometry, String fragment, Object2ObjectMap<Tri<String, TextureType, TextureStage>, String> textureMap);

	String patchCompute(String name, String compute, TextureStage stage, Object2ObjectMap<Tri<String, TextureType, TextureStage>, String> textureMap);

	String preprocessGlsl(String source, Iterable<StringPair> defines);

	String preprocessProperties(String source, ShaderPackOptions options, Iterable<StringPair> defines);

	String preprocessProperties(String source, Iterable<StringPair> defines);

	RenderOrderManager createOrderManager();

	/** Il pacchetto e' pronto: quello che serviva a leggerlo puo' liberare la memoria. */
	void release();

	static GlslTools load() {
		try {
			return (GlslTools) Class.forName("dev.magnesium.glsl.GlslToolsImpl").getDeclaredConstructor().newInstance();
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException("Magnesium's shader tools are missing", e);
		}
	}
}
