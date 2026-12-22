package dev.magnesium.client;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferUploader;
import dev.magnesium.MagnesiumConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.network.chat.Component;
import org.lwjgl.opengl.GL11C;
import org.lwjgl.opengl.GL20C;
import org.lwjgl.opengl.GL30C;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

/**
 * Il mondo disegnato con meno pixel e poi ingrandito seguendo i bordi: con gli shader il lavoro della scheda video
 * dipende quasi solo da quanti pixel ci sono. Il bersaglio principale resta lo stesso oggetto, si scambiano solo le
 * sue parti: cosi' shader ed effetti, anche di altre mod, vedono semplicemente una finestra piu' piccola.
 */
public final class RenderScale {
	/** Su {@link RenderTarget}. */
	public interface Swappable {
		/** width, height, viewWidth, viewHeight, frameBufferId, colorTextureId, depthBufferId */
		void magnesium$swap(int[] other);
	}

	public static final int LOWEST = 50, STEP = 5;
	public static final Component NAME = Component.translatable("magnesium.options.render_scale"), TOOLTIP = Component.translatable("magnesium.options.render_scale.tooltip");
	/** Nitidezza del secondo passo, da 0 a 1. */
	private static final float SHARPNESS = 0.7F;

	private static final int[] SPARE = {0, 0, 0, 0, -1, -1, -1};
	private static int percent = Math.max(LOWEST, Math.min(100, MagnesiumConfig.getInt("render_scale", 100)));
	private static boolean broken;
	private static TextureTarget middle;
	private static int vertexArray, enlarge, sharpen;

	private RenderScale() {
	}

	public static int getPercent() {
		return percent;
	}

	public static void setPercent(int value) {
		if (value == percent) return;
		percent = value;
		MagnesiumConfig.set("render_scale", Integer.toString(value));
	}

	/** @return true se poi serve {@link #end} */
	public static boolean begin() {
		Minecraft minecraft = Minecraft.getInstance();
		RenderTarget main = minecraft.getMainRenderTarget();
		if (percent >= 100 || broken) {
			if (SPARE[4] != -1) {
				((Swappable) main).magnesium$swap(SPARE);
				main.destroyBuffers();
				((Swappable) main).magnesium$swap(SPARE);
				for (int i = 0; i < SPARE.length; i++) SPARE[i] = i < 4 ? 0 : -1;
				if (middle != null) middle.destroyBuffers();
				middle = null;
				main.bindWrite(true);
			}
			matchOutlines(minecraft, main);
			return false;
		}
		int width = Math.max(1, Math.round(main.width * percent / 100F)), height = Math.max(1, Math.round(main.height * percent / 100F));
		((Swappable) main).magnesium$swap(SPARE);
		if (main.width != width || main.height != height) main.resize(width, height, Minecraft.ON_OSX);
		matchOutlines(minecraft, main);
		main.bindWrite(true);
		return true;
	}

	/** Il contorno luminoso delle entita' ha un'immagine sua, che deve restare grande come il mondo. */
	private static void matchOutlines(Minecraft minecraft, RenderTarget main) {
		RenderTarget outlines = minecraft.levelRenderer.entityTarget();
		if (outlines != null && (outlines.width != main.width || outlines.height != main.height)) minecraft.levelRenderer.resize(main.width, main.height);
	}

	public static void end() {
		RenderTarget main = Minecraft.getInstance().getMainRenderTarget();
		int small = main.getColorTextureId(), width = main.width, height = main.height;
		((Swappable) main).magnesium$swap(SPARE);
		try {
			draw(small, width, height, main);
		} catch (IOException | RuntimeException e) {
			broken = true;
			MagnesiumConfig.LOGGER.warn("Render scale does not work on this computer, back to full resolution", e);
		}
		main.bindWrite(true);
	}

	private static void draw(int small, int width, int height, RenderTarget main) throws IOException {
		if (vertexArray == 0) {
			enlarge = program("enlarge.fsh");
			sharpen = program("sharpen.fsh");
			vertexArray = GL30C.glGenVertexArrays();
		}
		if (middle == null) middle = new TextureTarget(main.width, main.height, false, Minecraft.ON_OSX);
		else if (middle.width != main.width || middle.height != main.height) middle.resize(main.width, main.height, Minecraft.ON_OSX);

		RenderSystem.disableBlend();
		RenderSystem.disableDepthTest();
		RenderSystem.disableCull();
		RenderSystem.colorMask(true, true, true, true);
		RenderSystem.depthMask(false);
		BufferUploader.invalidate();
		GlStateManager._glBindVertexArray(vertexArray);
		RenderSystem.activeTexture(GL20C.GL_TEXTURE0);

		middle.bindWrite(true);
		GlStateManager._glUseProgram(enlarge);
		GL20C.glUniform4f(GL20C.glGetUniformLocation(enlarge, "Scale"), (float) width / main.width, (float) height / main.height, width, height);
		RenderSystem.bindTexture(small);
		GL11C.glDrawArrays(GL11C.GL_TRIANGLES, 0, 3);

		main.bindWrite(true);
		GlStateManager._glUseProgram(sharpen);
		GL20C.glUniform1f(GL20C.glGetUniformLocation(sharpen, "Sharpness"), SHARPNESS);
		RenderSystem.bindTexture(middle.getColorTextureId());
		GL11C.glDrawArrays(GL11C.GL_TRIANGLES, 0, 3);

		RenderSystem.bindTexture(0);
		GlStateManager._glBindVertexArray(0);
		GlStateManager._glUseProgram(0);
		// Il gioco ricorda l'ultimo programma usato, e non deve fidarsi piu'
		ShaderInstance shader = GameRenderer.getPositionTexShader();
		if (shader != null) shader.clear();
		RenderSystem.depthMask(true);
		RenderSystem.enableDepthTest();
		RenderSystem.enableCull();
	}

	private static int program(String fragment) throws IOException {
		int program = GL20C.glCreateProgram();
		int[] shaders = {compile(GL20C.GL_VERTEX_SHADER, "screen.vsh"), compile(GL20C.GL_FRAGMENT_SHADER, fragment)};
		for (int shader : shaders) GL20C.glAttachShader(program, shader);
		GL20C.glLinkProgram(program);
		for (int shader : shaders) GL20C.glDeleteShader(shader);
		if (GL20C.glGetProgrami(program, GL20C.GL_LINK_STATUS) == 0) throw new IOException(fragment + ": " + GL20C.glGetProgramInfoLog(program));
		return program;
	}

	private static int compile(int type, String name) throws IOException {
		try (InputStream in = RenderScale.class.getResourceAsStream("/assets/magnesium_mod/scale/" + name)) {
			if (in == null) throw new IOException("Missing " + name);
			int shader = GL20C.glCreateShader(type);
			GL20C.glShaderSource(shader, new String(in.readAllBytes(), StandardCharsets.UTF_8));
			GL20C.glCompileShader(shader);
			if (GL20C.glGetShaderi(shader, GL20C.GL_COMPILE_STATUS) == 0) throw new IOException(name + ": " + GL20C.glGetShaderInfoLog(shader));
			return shader;
		}
	}
}
