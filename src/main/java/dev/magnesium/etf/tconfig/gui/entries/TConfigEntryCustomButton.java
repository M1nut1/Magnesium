package dev.magnesium.etf.tconfig.gui.entries;

import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;

public class TConfigEntryCustomButton extends TConfigEntry {


    private final Button button;

    public TConfigEntryCustomButton(final String text, final String tooltip, Button.OnPress action) {
        super(text, tooltip);
        this.button = Button.builder(getText(), action).bounds(0, 0, 0, 0).tooltip(getTooltip()).build();
    }

    @SuppressWarnings("unused")
    public TConfigEntryCustomButton(final String text, Button.OnPress button) {
        this(text, null, button);
    }

    @Override
    public AbstractWidget getWidget(final int x, final int y, final int width, final int height) {



        button.setX(x);
        button.setY(y);
        button.setWidth(width);
        button.height = height;

        return button;
    }

    @Override
    boolean saveValuesToConfig() {
        return false;
    }

    @Override
    void setValuesToDefault() {
    }

    @Override
    void resetValuesToInitial() {
    }

    @Override
    boolean hasChangedFromInitial() {
        return false;
    }
}
