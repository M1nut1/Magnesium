package dev.magnesium.mixin.client.ui;

import dev.magnesium.client.options.FlatUi;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Nelle schermate di ETF/EMF dentro Magnesium i pulsanti hanno lo stesso aspetto piatto del menu video. */
@Mixin(AbstractButton.class)
public abstract class EntityScreenButtonMixin extends AbstractWidget {
	private EntityScreenButtonMixin(int x, int y, int width, int height, Component message) {
		super(x, y, width, height, message);
	}

	@Inject(method = "renderWidget", at = @At("HEAD"), cancellable = true)
	private void magnesium$flat(GuiGraphics graphics, int mouseX, int mouseY, float partialTick, CallbackInfo ci) {
		if (!((Object) this instanceof Button) || !(Minecraft.getInstance().screen instanceof dev.magnesium.etf.tconfig.gui.TConfigScreen)) return;
		var font = Minecraft.getInstance().font;
		// Il modello del giocatore disegnato prima lascia la trasparenza spenta
		com.mojang.blaze3d.systems.RenderSystem.enableBlend();
		graphics.fill(getX(), getY(), getX() + width, getY() + height, !active ? 0x18FFFFFF : isHoveredOrFocused() ? 0x48FFFFFF : 0x28FFFFFF);
		if (active && isHoveredOrFocused()) graphics.fill(getX(), getY(), getX() + 1, getY() + height, FlatUi.ACCENT);
		graphics.drawCenteredString(font, font.plainSubstrByWidth(getMessage().getString(), width - 6), getX() + width / 2, getY() + (height - 8) / 2,
			active ? FlatUi.TEXT : FlatUi.MUTED);
		ci.cancel();
	}
}
