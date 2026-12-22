package dev.magnesium.mixin.client.embeddium;

import dev.magnesium.client.options.EmbeddiumMotion;
import net.minecraft.client.gui.GuiGraphics;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "org.embeddedt.embeddium.gui.frame.OptionPageFrame", remap = false)
public abstract class OptionPageFrameMixin {
	private Object magnesium$page;

	@Inject(method = "<init>", at = @At("RETURN"), require = 0, remap = false)
	private void magnesium$remember(CallbackInfo ci) {
		try {
			var field = Class.forName("org.embeddedt.embeddium.gui.frame.OptionPageFrame").getDeclaredField("page");
			field.setAccessible(true);
			magnesium$page = field.get(this);
		} catch (ReflectiveOperationException | RuntimeException e) {
			magnesium$page = this;
		}
	}

	@Inject(method = {"render", "m_88315_"}, at = @At("HEAD"), require = 0, remap = false)
	private void magnesium$begin(GuiGraphics graphics, int mouseX, int mouseY, float delta, CallbackInfo ci) {
		EmbeddiumMotion.beginPage(magnesium$page, graphics);
	}

	@Inject(method = {"render", "m_88315_"}, at = @At("RETURN"), require = 0, remap = false)
	private void magnesium$end(GuiGraphics graphics, int mouseX, int mouseY, float delta, CallbackInfo ci) {
		EmbeddiumMotion.endPage(graphics);
	}
}
