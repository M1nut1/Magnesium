package dev.magnesium.mixin.shaders.states;

import dev.magnesium.shaders.gl.GlStates;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(targets = "com.mojang.blaze3d.platform.GlStateManager$ColorMask")
public abstract class ColorMaskMixin implements GlStates.Color {
	@Shadow
	public boolean red;

	@Shadow
	public boolean green;

	@Shadow
	public boolean blue;

	@Shadow
	public boolean alpha;

	@Override
	public boolean red() {
		return red;
	}

	@Override
	public boolean green() {
		return green;
	}

	@Override
	public boolean blue() {
		return blue;
	}

	@Override
	public boolean alpha() {
		return alpha;
	}
}
