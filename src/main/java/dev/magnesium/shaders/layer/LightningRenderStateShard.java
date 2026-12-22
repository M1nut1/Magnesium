package dev.magnesium.shaders.layer;

import dev.magnesium.shaders.shaderpack.materialmap.NamespacedId;
import dev.magnesium.shaders.shaderpack.materialmap.WorldRenderingSettings;
import dev.magnesium.shaders.uniforms.CapturedRenderingState;
import net.minecraft.client.renderer.RenderStateShard;

public class LightningRenderStateShard extends RenderStateShard {
	public static final LightningRenderStateShard INSTANCE = new LightningRenderStateShard();
	private static final NamespacedId LIGHT = new NamespacedId("minecraft", "lightning_bolt");
	private static int backupValue = 0;

	public LightningRenderStateShard() {
		super("iris:lightning", () -> {
			if (WorldRenderingSettings.INSTANCE.getEntityIds() != null) {
				backupValue = CapturedRenderingState.INSTANCE.getCurrentRenderedEntity();
				CapturedRenderingState.INSTANCE.setCurrentEntity(WorldRenderingSettings.INSTANCE.getEntityIds().applyAsInt(LIGHT));
				GbufferPrograms.runFallbackEntityListener();
			}
		}, () -> {
			if (WorldRenderingSettings.INSTANCE.getEntityIds() != null) {
				CapturedRenderingState.INSTANCE.setCurrentEntity(backupValue);
				backupValue = 0;
				GbufferPrograms.runFallbackEntityListener();
			}
		});
	}
}
