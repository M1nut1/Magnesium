package dev.magnesium.mixin.client.ui;

import com.google.common.collect.ImmutableList;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.magnesium.client.UiPolicy;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraftforge.client.gui.overlay.ForgeGui;
import net.minecraftforge.client.gui.overlay.NamedGuiOverlay;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ForgeGui.class)
public abstract class HudCacheMixin {
	@WrapOperation(method = "render", at = @At(value = "INVOKE", target = "Lnet/minecraftforge/client/gui/overlay/GuiOverlayManager;getOverlays()Lcom/google/common/collect/ImmutableList;", remap = false))
	private ImmutableList<NamedGuiOverlay> magnesium$split(Operation<ImmutableList<NamedGuiOverlay>> original) {
		return UiPolicy.splitHud(original.call());
	}

	@Inject(method = "render", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/systems/RenderSystem;setShaderColor(FFFF)V", remap = false))
	private void magnesium$draw(GuiGraphics graphics, float partialTick, CallbackInfo ci) {
		ForgeGui gui = (ForgeGui) (Object) this;
		UiPolicy.drawHud(gui, graphics, partialTick, graphics.guiWidth(), graphics.guiHeight());
	}
}
