package dev.magnesium.shaders.gui.element.widget;

import dev.magnesium.client.options.FlatUi;
import dev.magnesium.shaders.gui.GuiUtil;
import dev.magnesium.shaders.shaderpack.option.menu.OptionMenuStringOptionElement;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.navigation.ScreenAxis;
import net.minecraft.client.gui.navigation.ScreenDirection;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.util.Mth;
import org.lwjgl.glfw.GLFW;

public class SliderElementWidget extends StringElementWidget {
	private static final int PREVIEW_SLIDER_WIDTH = 4;
	private static final int ACTIVE_SLIDER_WIDTH = 6;

	private boolean mouseDown = false;

	public SliderElementWidget(OptionMenuStringOptionElement element) {
		super(element);
	}

	@Override
	public void render(GuiGraphics guiGraphics, int mouseX, int mouseY, float tickDelta, boolean hovered) {
		this.updateRenderParams(35);


		if (!hovered && !isFocused()) {
			if (usedKeyboard) {
				usedKeyboard = false;
				mouseDown = false;
			}
			this.renderOptionWithValue(guiGraphics, false, (float) valueIndex / (valueCount - 1), PREVIEW_SLIDER_WIDTH);
		} else {
			this.renderSlider(guiGraphics);
		}

		if (usedKeyboard) {
			if (Screen.hasShiftDown()) {
				renderTooltip(guiGraphics, SET_TO_DEFAULT, bounds.getBoundInDirection(ScreenDirection.RIGHT), bounds.position().y(), hovered);
			} else if (!this.screen.isDisplayingComment()) {
				renderTooltip(guiGraphics, this.unmodifiedLabel, bounds.getBoundInDirection(ScreenDirection.RIGHT), bounds.position().y(), hovered);
			}
		} else {
			if (Screen.hasShiftDown()) {
				renderTooltip(guiGraphics, SET_TO_DEFAULT, mouseX, mouseY, hovered);
			} else if (!this.screen.isDisplayingComment()) {
				renderTooltip(guiGraphics, this.unmodifiedLabel, mouseX, mouseY, hovered);
			}
		}

		if (usedKeyboard) {
			if (!isFocused()) {
				usedKeyboard = false;
				this.onReleased();
			}
		}

		if (this.mouseDown && !usedKeyboard) {
			// Release if the mouse went off the slider
			if (!hovered) {
				this.onReleased();
			}

			whileDragging(mouseX);
		}
	}

	private void renderSlider(GuiGraphics guiGraphics) {
		Font font = Minecraft.getInstance().font;
		int x = bounds.position().x(), y = bounds.position().y(), middle = y + bounds.height() / 2;
		GuiUtil.drawButton(guiGraphics, x, y, bounds.width(), bounds.height(), true, false);
		guiGraphics.drawString(font, this.valueLabel, x + 6, middle - 4, 0xFFFFFFFF);
		int track = trackX(), width = trackWidth();
		float target = valueCount < 2 ? 0 : (float) valueIndex / (valueCount - 1);
		thumb += (target - thumb) * (1 - (float) Math.exp(-FlatUi.seconds() * 18));
		int at = track + (int) (thumb * width);
		guiGraphics.fill(track, middle - 1, track + width, middle + 1, 0xFF606060);
		guiGraphics.fill(track, middle - 1, at, middle + 1, FlatUi.ACCENT);
		guiGraphics.fill(at - 2, middle - 5, at + 2, middle + 5, this.mouseDown ? FlatUi.ACCENT : FlatUi.TEXT);
	}

	private float thumb;

	private int trackWidth() {
		return Math.min(120, bounds.width() / 2);
	}

	private int trackX() {
		return bounds.position().x() + bounds.width() - trackWidth() - 8;
	}

	private void whileDragging(int mouseX) {
		// Un clic sul nome non deve cambiare il valore
		if (mouseX < trackX() - 6) return;
		float position = Mth.clamp((float) (mouseX - trackX()) / trackWidth(), 0, 1);
		int newValueIndex = Math.round(position * (valueCount - 1));

		if (valueIndex != newValueIndex) {
			this.valueIndex = newValueIndex;

			this.updateLabels();
		}
	}

	private void onReleased() {
		mouseDown = false;

		this.queue();
		this.navigation.refresh();

		GuiUtil.playButtonClickSound();
	}

	@Override
	public boolean mouseClicked(double mx, double my, int button) {
		if (button == GLFW.GLFW_MOUSE_BUTTON_1) {
			if (Screen.hasShiftDown()) {
				if (this.applyOriginalValue()) {
					this.navigation.refresh();
				}
				GuiUtil.playButtonClickSound();

				return true;
			}

			mouseDown = true;
			GuiUtil.playButtonClickSound();

			return true;
		}

		// Do not use base widget's button click behavior
		return false;
	}

	@Override
	public boolean keyPressed(int keycode, int scancode, int modifiers) {
		if (keycode == GLFW.GLFW_KEY_ENTER) {
			if (Screen.hasShiftDown()) {
				if (this.applyOriginalValue()) {
					this.navigation.refresh();
				}
				GuiUtil.playButtonClickSound();

				return true;
			}

			mouseDown = !mouseDown;
			usedKeyboard = true;
			GuiUtil.playButtonClickSound();

			return true;
		}

		if (mouseDown && usedKeyboard) {
			if (keycode == GLFW.GLFW_KEY_LEFT) {
				valueIndex = Math.max(0, valueIndex - 1);
				this.updateLabels();
				return true;
			} else if (keycode == GLFW.GLFW_KEY_RIGHT) {
				valueIndex = Math.min(valueCount - 1, valueIndex + 1);
				this.updateLabels();
				return true;
			}
		}

		return false;
	}

	@Override
	public boolean mouseReleased(double mx, double my, int button) {
		if (button == GLFW.GLFW_MOUSE_BUTTON_1) {
			this.onReleased();

			return true;
		}
		return super.mouseReleased(mx, my, button);
	}
}
