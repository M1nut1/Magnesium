package dev.magnesium.shaders.compat.dh;

import dev.magnesium.client.lod.FarTerrain;
import dev.magnesium.shaders.Iris;
import dev.magnesium.shaders.gl.framebuffer.GlFramebuffer;
import dev.magnesium.shaders.gl.texture.DepthBufferFormat;
import dev.magnesium.shaders.pipeline.IrisRenderingPipeline;
import dev.magnesium.shaders.shaderpack.programs.ProgramSource;
import dev.magnesium.shaders.targets.DepthTexture;
import dev.magnesium.shaders.uniforms.CapturedRenderingState;
import net.minecraft.client.Minecraft;
import org.joml.Matrix4f;

/**
 * Il terreno lontano di Magnesium visto dagli shader come Distant Horizons: molti pacchetti (Photon, Complementary,
 * BSL...) hanno programmi appositi, "dh_terrain", che lo disegnano con la loro luce e la loro nebbia. Ha una
 * profondita' sua, che i pacchetti leggono come dhDepthTex.
 */
public class DHCompat {
	private static final float NEAR = 16;

	private final IrisRenderingPipeline pipeline;
	private IrisLodRenderProgram program;
	private GlFramebuffer framebuffer;
	private DepthTexture depth;
	private int width, height;

	public DHCompat(IrisRenderingPipeline pipeline, boolean renderDHShadow) {
		this.pipeline = pipeline;
		if (pipeline == null || !hasRenderingEnabled()) return;
		ProgramSource terrain = pipeline.getDHTerrainShader().orElse(null);
		if (terrain == null) {
			Iris.logger.info("This shader pack has no program for distant terrain: it pauses while the pack is on");
			return;
		}
		program = IrisLodRenderProgram.createProgram(terrain.getName(), false, false, terrain, pipeline.getCustomUniforms(), pipeline);
		framebuffer = pipeline.createDHFramebuffer(terrain, false);
	}

	/** Il pacchetto sa disegnare il terreno lontano. */
	public boolean isReady() {
		return program != null;
	}

	/** Prima di disegnare: la profondita' va rifatta se la finestra ha cambiato misura. */
	public GlFramebuffer begin() {
		var main = Minecraft.getInstance().getMainRenderTarget();
		if (depth == null || width != main.width || height != main.height) {
			if (depth != null) depth.destroy();
			width = main.width;
			height = main.height;
			depth = new DepthTexture("Magnesium distant terrain depth", width, height, DepthBufferFormat.DEPTH32F);
			framebuffer.addDepthAttachment(depth.getTextureId());
		}
		return framebuffer;
	}

	public IrisLodRenderProgram getProgram() {
		return program;
	}

	/** La stessa formula di Iris, cosi' i pacchetti ricavano le distanze giuste da dhDepthTex. */
	public static Matrix4f getProjection() {
		Matrix4f projection = new Matrix4f(CapturedRenderingState.INSTANCE.getGbufferProjection());
		if (!hasRenderingEnabled()) return projection;
		return new Matrix4f().setPerspective(projection.perspectiveFov(), projection.m11() / projection.m00(), getNearPlane(), getFarPlane());
	}

	public static boolean lastPackIncompatible() {
		return false;
	}

	public static float getFarPlane() {
		return hasRenderingEnabled() ? (float) ((getRenderDistance() + 512) * Math.sqrt(2)) : 0.01F;
	}

	public static float getNearPlane() {
		return hasRenderingEnabled() ? NEAR : 0.01F;
	}

	/** Come Iris: in blocchi se il terreno lontano c'e', altrimenti in chunk. */
	public static int getRenderDistance() {
		return hasRenderingEnabled() ? FarTerrain.getDistance() * 16 : Minecraft.getInstance().options.getEffectiveRenderDistance();
	}

	public static boolean hasRenderingEnabled() {
		return FarTerrain.wantsShaderVersion();
	}

	public void clearPipeline() {
		if (program != null) program.free();
		if (depth != null) depth.destroy();
		program = null;
		depth = null;
	}

	public int getDepthTex() {
		return depth == null ? -1 : depth.getTextureId();
	}

	public int getDepthTexNoTranslucent() {
		return getDepthTex();
	}
}
