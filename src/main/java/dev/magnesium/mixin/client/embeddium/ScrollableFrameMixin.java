package dev.magnesium.mixin.client.embeddium;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.magnesium.client.options.EmbeddiumMotion;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = "org.embeddedt.embeddium.gui.frame.ScrollableFrame", remap = false)
public abstract class ScrollableFrameMixin {
	private EmbeddiumMotion.Scroll magnesium$scroll;

	@ModifyExpressionValue(method = {"render", "m_88315_"}, require = 0, remap = false,
			at = @At(value = "INVOKE", target = "applyOffset(Lorg/embeddedt/embeddium/gui/frame/components/ScrollBarComponent;DZ)D", ordinal = 1))
	private double magnesium$smooth(double offset) {
		if (magnesium$scroll == null) magnesium$scroll = new EmbeddiumMotion.Scroll();
		return magnesium$scroll.next(offset);
	}
}
