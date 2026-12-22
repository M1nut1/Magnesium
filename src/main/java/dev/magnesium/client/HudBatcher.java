package dev.magnesium.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix4f;

import java.util.Arrays;

/**
 * Ogni cuore, cosciotto e pezzo di armatura e' un disegno a se', anche se vengono tutti dalla stessa immagine.
 * Dentro i metodi che li disegnano si accumulano e partono insieme, nello stesso ordine.
 */
public final class HudBatcher {
	private static final BufferBuilder BUILDER = new BufferBuilder(1 << 13);
	private static final float[] COLOR = new float[4];
	private static ResourceLocation texture;
	private static boolean active, flushing;

	private HudBatcher() {
	}

	public static void begin() {
		flush();
		active = Toggles.enabled;
	}

	public static void end() {
		flush();
		active = false;
	}

	public static boolean add(ResourceLocation image, Matrix4f pose, int x0, int x1, int y0, int y1, int z, float u0, float u1, float v0, float v1) {
		if (!active) return false;
		if (texture != null && (!texture.equals(image) || !Arrays.equals(COLOR, RenderSystem.getShaderColor()))) flush();
		// Lo stato che vanilla lascia impostato dopo un disegno
		RenderSystem.setShaderTexture(0, image);
		RenderSystem.setShader(GameRenderer::getPositionTexShader);
		if (texture == null) {
			texture = image;
			System.arraycopy(RenderSystem.getShaderColor(), 0, COLOR, 0, 4);
			BUILDER.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
		}
		BUILDER.vertex(pose, x0, y0, z).uv(u0, v0).endVertex();
		BUILDER.vertex(pose, x0, y1, z).uv(u0, v1).endVertex();
		BUILDER.vertex(pose, x1, y1, z).uv(u1, v1).endVertex();
		BUILDER.vertex(pose, x1, y0, z).uv(u1, v0).endVertex();
		return true;
	}

	/** Chiamato anche prima di qualsiasi altro disegno, cosi' l'ordine non cambia mai. */
	public static void flush() {
		if (texture == null || flushing) return;
		flushing = true;
		float[] current = RenderSystem.getShaderColor();
		float red = current[0], green = current[1], blue = current[2], alpha = current[3];
		int boundTexture = RenderSystem.getShaderTexture(0);
		var shader = RenderSystem.getShader();
		RenderSystem.setShaderColor(COLOR[0], COLOR[1], COLOR[2], COLOR[3]);
		RenderSystem.setShaderTexture(0, texture);
		RenderSystem.setShader(GameRenderer::getPositionTexShader);
		BufferUploader.drawWithShader(BUILDER.end());
		RenderSystem.setShaderColor(red, green, blue, alpha);
		RenderSystem.setShaderTexture(0, boundTexture);
		RenderSystem.setShader(() -> shader);
		texture = null;
		flushing = false;
	}
}
