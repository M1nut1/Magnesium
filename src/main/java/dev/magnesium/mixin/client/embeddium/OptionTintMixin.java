package dev.magnesium.mixin.client.embeddium;

import dev.magnesium.client.options.EmbeddiumMotion;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Pseudo
@Mixin(targets = {"me.jellysquid.mods.sodium.client.gui.options.control.ControlElement", "me.jellysquid.mods.sodium.client.gui.widgets.FlatButtonWidget"}, remap = false)
public abstract class OptionTintMixin {
	private EmbeddiumMotion.Tint magnesium$tint;

	@ModifyArg(method = {"render", "m_88315_"}, require = 0, index = 5, remap = false,
			at = @At(value = "INVOKE", target = "drawRect(Lnet/minecraft/client/gui/GuiGraphics;IIIII)V", ordinal = 0))
	private int magnesium$fade(int color) {
		if (magnesium$tint == null) magnesium$tint = new EmbeddiumMotion.Tint();
		return magnesium$tint.next(color);
	}
}
