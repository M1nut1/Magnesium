package dev.magnesium.shaders.texture;

import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import dev.magnesium.shaders.Iris;
import dev.magnesium.shaders.gl.IrisRenderSystem;
import dev.magnesium.shaders.gl.state.StateUpdateNotifiers;
import dev.magnesium.shaders.gl.texture.TextureType;
import dev.magnesium.shaders.pipeline.WorldRenderingPipeline;
import net.minecraft.client.renderer.texture.AbstractTexture;

public class TextureTracker {
	public static final TextureTracker INSTANCE = new TextureTracker();

	private static Runnable bindTextureListener;

	static {
		StateUpdateNotifiers.bindTextureNotifier = listener -> bindTextureListener = listener;
	}

	private final Int2ObjectMap<AbstractTexture> textures = new Int2ObjectOpenHashMap<>();

	private boolean lockBindCallback;

	private TextureTracker() {
	}

	public void trackTexture(int id, AbstractTexture texture) {
		textures.put(id, texture);
	}

	
	public AbstractTexture getTexture(int id) {
		return textures.get(id);
	}

	public void onSetShaderTexture(int unit, int id) {
		if (lockBindCallback) {
			return;
		}
		if (unit == 0) {
			lockBindCallback = true;
			if (bindTextureListener != null) {
				bindTextureListener.run();
			}
			WorldRenderingPipeline pipeline = Iris.getPipelineManager().getPipelineNullable();
			if (pipeline != null) {
				pipeline.onSetShaderTexture(id);
			}
			// Reset texture state
			IrisRenderSystem.bindTextureToUnit(TextureType.TEXTURE_2D.getGlType(), 0, id);
			lockBindCallback = false;
		}
	}

	public void onDeleteTexture(int id) {
		IrisRenderSystem.forgetTexture(id);
		textures.remove(id);
	}
}
