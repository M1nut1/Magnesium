package dev.magnesium.etf.config.screens;

import dev.magnesium.etf.ETF;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.ImageButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.resources.ResourceLocation;

/** A named class: javac can't build an anonymous one from this constructor with Forge's parameter names. */
public class ETFPackScreenButton extends ImageButton {
    private final ResourceLocation normal, focused;

    public ETFPackScreenButton(int x, int y, ResourceLocation normal, ResourceLocation focused, OnPress press) {
        super(x, y, 24, 20, 0, 0, 20, normal, press);
        this.normal = normal;
        this.focused = focused;
        setTooltip(Tooltip.create(ETF.getTextFromTranslation("config.entity_features.button_tooltip")));
    }

    //override required because textured button widget just doesnt work
    @Override
    public void renderWidget(GuiGraphics context, int mouseX, int mouseY, float delta) {
        context.blit(this.isHoveredOrFocused() ? focused : normal, this.getX(), this.getY(), 0, 0, this.width, this.height, this.width, this.height);
    }
}
