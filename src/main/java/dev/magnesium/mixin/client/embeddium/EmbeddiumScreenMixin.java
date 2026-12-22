package dev.magnesium.mixin.client.embeddium;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.magnesium.client.options.EmbeddiumMotion;
import net.minecraft.client.gui.GuiGraphics;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;

@Pseudo
@Mixin(targets = "org.embeddedt.embeddium.gui.EmbeddiumVideoOptionsScreen", remap = false)
public abstract class EmbeddiumScreenMixin {
	@WrapOperation(method = {"render", "m_88315_"}, require = 0, at = {
			@At(value = "INVOKE", target = "Lorg/embeddedt/embeddium/gui/frame/AbstractFrame;m_88315_(Lnet/minecraft/client/gui/GuiGraphics;IIF)V"),
			@At(value = "INVOKE", target = "Lorg/embeddedt/embeddium/gui/frame/AbstractFrame;render(Lnet/minecraft/client/gui/GuiGraphics;IIF)V")}, remap = false)
	private void magnesium$open(@Coerce Object frame, GuiGraphics graphics, int mouseX, int mouseY, float delta, Operation<Void> original) {
		EmbeddiumMotion.beginScreen(this, graphics);
		original.call(frame, graphics, mouseX, mouseY, delta);
		EmbeddiumMotion.endScreen(graphics);
	}
}
