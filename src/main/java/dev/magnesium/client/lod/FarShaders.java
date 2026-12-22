package dev.magnesium.client.lod;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.VertexBuffer;
import dev.magnesium.client.terrain.DrawList;
import dev.magnesium.mixin.shaders.ShaderInstanceStateAccessor;
import dev.magnesium.shaders.Iris;
import dev.magnesium.shaders.compat.dh.DHCompat;
import dev.magnesium.shaders.compat.dh.IrisLodRenderProgram;
import dev.magnesium.shaders.pipeline.IrisRenderingPipeline;
import dev.magnesium.shaders.uniforms.CapturedRenderingState;
import dev.magnesium.startup.ShaderEngine;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11C;
import org.lwjgl.opengl.GL30C;

/** Il terreno lontano disegnato dal programma "dh_terrain" del pacchetto di shader, con la sua profondita'. */
final class FarShaders {
	private FarShaders() {
	}

	private static DHCompat compat() {
		if (!ShaderEngine.ENABLED || !(Iris.getPipelineManager().getPipelineNullable() instanceof IrisRenderingPipeline pipeline)) return null;
		DHCompat compat = pipeline.getDHCompat();
		return compat != null && compat.isReady() ? compat : null;
	}

	/** C'e' un pacchetto attivo che sa disegnare il terreno lontano. */
	static boolean isReady() {
		return compat() != null;
	}

	/**
	 * A ogni fotogramma la profondita' si cancella, anche quando non c'e' niente da disegnare: i pacchetti la leggono.
	 * @param draw null se non c'e' niente da disegnare
	 */
	static void render(Matrix4f view, Vec3 camera, Runnable prepare, DrawList[] lists) {
		DHCompat compat = compat();
		if (compat == null) return;
		int previous = dev.magnesium.client.gl.TextureFilters.trackingFramebuffer ? dev.magnesium.client.gl.TextureFilters.drawFramebuffer
			: GL11C.glGetInteger(GL30C.GL_DRAW_FRAMEBUFFER_BINDING);
		compat.begin().bind();
		RenderSystem.depthMask(true);
		RenderSystem.clearDepth(1);
		GL11C.glClear(GL11C.GL_DEPTH_BUFFER_BIT);
		if (prepare != null) {
			prepare.run();
			boolean any = false;
			for (DrawList list : lists) any |= !list.isEmpty();
			if (any) {
				IrisLodRenderProgram program = compat.getProgram();
				RenderSystem.enableDepthTest();
				RenderSystem.depthFunc(GL11C.GL_LEQUAL);
				RenderSystem.enableCull();
				RenderSystem.disableBlend();
				program.bind();
				program.fillUniformData(DHCompat.getProjection(), view, 0, CapturedRenderingState.INSTANCE.getTickDelta());
				BufferUploader.invalidate();
				// Le altezze sono salvate con 1024 in piu', per restare positive
				DrawList.Origin origin = (x, y, z) -> program.setModelPos(x, y - 1024, z);
				for (DrawList list : lists) list.draw(origin, camera.x, camera.y, camera.z);
				program.unbind();
				ShaderInstanceStateAccessor.magnesium$setLastProgramId(-1);
				ShaderInstanceStateAccessor.magnesium$setLastAppliedShader(null);
				VertexBuffer.unbind();
			}
		}
		GlStateManager._glBindFramebuffer(GL30C.GL_FRAMEBUFFER, previous);
	}
}
