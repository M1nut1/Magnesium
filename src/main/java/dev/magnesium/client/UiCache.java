package dev.magnesium.client;

import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.GameRenderer;
import org.joml.Matrix4f;

/**
 * Disegna un pezzo di interfaccia su un'immagine trasparente e la riusa per piu' fotogrammi.
 * Durante la cattura l'opacita' si accumula invece di essere sovrascritta, cosi' sovrapporre l'immagine al mondo
 * da' lo stesso risultato che disegnare ogni pezzo direttamente.
 */
public final class UiCache {
	private static boolean capturing;

	private TextureTarget target;
	private long drawnAt;
	private long key;

	/** Letto da GlStateManagerBlendMixin. */
	public static boolean isCapturing() {
		return capturing;
	}

	/** @param interval nanosecondi per cui l'immagine resta valida se la chiave non cambia */
	public void draw(GuiGraphics graphics, long newKey, long interval, Runnable content) {
		Minecraft minecraft = Minecraft.getInstance();
		int width = minecraft.getWindow().getWidth(), height = minecraft.getWindow().getHeight();
		long now = System.nanoTime();
		boolean resized = target == null || target.width != width || target.height != height;
		if (resized || key != newKey || now - drawnAt >= interval) {
			graphics.flush();
			if (target == null) target = new TextureTarget(width, height, true, Minecraft.ON_OSX);
			else if (resized) target.resize(width, height, Minecraft.ON_OSX);
			target.setClearColor(0, 0, 0, 0);
			target.clear(Minecraft.ON_OSX);
			target.bindWrite(true);
			capturing = true;
			try {
				content.run();
				graphics.flush();
			} finally {
				capturing = false;
				minecraft.getMainRenderTarget().bindWrite(true);
			}
			// Mantiene la cadenza media invece di allungarla di un fotogramma ogni volta
			drawnAt = resized || key != newKey || now - drawnAt > interval * 2 ? now : drawnAt + interval;
			key = newKey;
		}
		blit(minecraft);
	}

	private void blit(Minecraft minecraft) {
		float width = (float) (target.width / minecraft.getWindow().getGuiScale()), height = (float) (target.height / minecraft.getWindow().getGuiScale());
		RenderSystem.disableDepthTest();
		RenderSystem.depthMask(false);
		RenderSystem.enableBlend();
		RenderSystem.blendFuncSeparate(GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA, GlStateManager.SourceFactor.ZERO, GlStateManager.DestFactor.ONE);
		RenderSystem.setShaderColor(1, 1, 1, 1);
		RenderSystem.setShaderTexture(0, target.getColorTextureId());
		RenderSystem.setShader(GameRenderer::getPositionTexShader);
		Matrix4f pose = new Matrix4f();
		BufferBuilder builder = Tesselator.getInstance().getBuilder();
		builder.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
		builder.vertex(pose, 0, height, 0).uv(0, 0).endVertex();
		builder.vertex(pose, width, height, 0).uv(1, 0).endVertex();
		builder.vertex(pose, width, 0, 0).uv(1, 1).endVertex();
		builder.vertex(pose, 0, 0, 0).uv(0, 1).endVertex();
		BufferUploader.drawWithShader(builder.end());
		RenderSystem.defaultBlendFunc();
		RenderSystem.disableBlend();
		RenderSystem.depthMask(true);
		RenderSystem.enableDepthTest();
	}
}
