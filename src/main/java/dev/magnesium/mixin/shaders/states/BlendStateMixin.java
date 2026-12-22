package dev.magnesium.mixin.shaders.states;

import dev.magnesium.shaders.gl.GlStates;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(targets = "com.mojang.blaze3d.platform.GlStateManager$BlendState")
public abstract class BlendStateMixin implements GlStates.Blend {
	@Shadow
	public int srcRgb;

	@Shadow
	public int dstRgb;

	@Shadow
	public int srcAlpha;

	@Shadow
	public int dstAlpha;

	@Override
	public int srcRgb() {
		return srcRgb;
	}

	@Override
	public int dstRgb() {
		return dstRgb;
	}

	@Override
	public int srcAlpha() {
		return srcAlpha;
	}

	@Override
	public int dstAlpha() {
		return dstAlpha;
	}
}
