package dev.magnesium.mixin.client;

import com.mojang.blaze3d.pipeline.RenderTarget;
import dev.magnesium.client.RenderScale;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(RenderTarget.class)
public abstract class ScaledTargetMixin implements RenderScale.Swappable {
	@Shadow
	public int width;
	@Shadow
	public int height;
	@Shadow
	public int viewWidth;
	@Shadow
	public int viewHeight;
	@Shadow
	public int frameBufferId;
	@Shadow
	protected int colorTextureId;
	@Shadow
	protected int depthBufferId;

	@Override
	public void magnesium$swap(int[] other) {
		int[] mine = {width, height, viewWidth, viewHeight, frameBufferId, colorTextureId, depthBufferId};
		width = other[0];
		height = other[1];
		viewWidth = other[2];
		viewHeight = other[3];
		frameBufferId = other[4];
		colorTextureId = other[5];
		depthBufferId = other[6];
		System.arraycopy(mine, 0, other, 0, mine.length);
	}
}
