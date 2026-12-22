package dev.magnesium.mixin.shaders.states;

import dev.magnesium.shaders.gl.GlStates;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(targets = "com.mojang.blaze3d.platform.GlStateManager$DepthState")
public abstract class DepthStateMixin implements GlStates.Depth {
	@Shadow
	public boolean mask;

	@Override
	public boolean mask() {
		return mask;
	}
}
