package dev.magnesium.mixin.shaders.states;

import dev.magnesium.shaders.gl.GlStates;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(targets = "com.mojang.blaze3d.platform.GlStateManager$TextureState")
public abstract class TextureStateMixin implements GlStates.Texture {
	@Shadow
	public int binding;

	@Override
	public int getBinding() {
		return binding;
	}

	@Override
	public void setBinding(int value) {
		binding = value;
	}
}
