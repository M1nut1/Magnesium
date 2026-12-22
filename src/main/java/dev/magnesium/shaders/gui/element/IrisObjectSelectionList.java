package dev.magnesium.shaders.gui.element;

import dev.magnesium.client.options.FlatUi;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.ObjectSelectionList;
import net.minecraft.client.gui.narration.NarrationElementOutput;

public class IrisObjectSelectionList<E extends ObjectSelectionList.Entry<E>> extends ObjectSelectionList<E> {
	public IrisObjectSelectionList(Minecraft client, int width, int height, int top, int bottom, int left, int right, int itemHeight) {
		super(client, width, height, top, bottom, itemHeight);

		this.x0 = left;
		this.x1 = right;
		setRenderBackground(false);
		setRenderTopAndBottom(false);
	}

	private final FlatUi.SmoothScroll smooth = new FlatUi.SmoothScroll();

	@Override
	protected int getScrollbarPosition() {
		return x1 - 6;
	}

	@Override
	public int getRowWidth() {
		return x1 - x0 - 14;
	}

	@Override
	public int getRowLeft() {
		return x0 + 3;
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double amount) {
		smooth.wheel(getScrollAmount(), -amount * itemHeight * 1.5, getMaxScroll());
		return true;
	}

	@Override
	public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
		setScrollAmount(smooth.next(getScrollAmount()));
		smooth.applied(getScrollAmount());
		super.render(graphics, mouseX, mouseY, partialTick);
	}

	/** Quello scelto lo segnala la voce stessa. */
	@Override
	protected void renderSelection(GuiGraphics graphics, int y, int width, int height, int outer, int inner) {
	}

	public void select(int entry) {
		setSelected(this.getEntry(entry));
	}

	@Override
	public void updateNarration(NarrationElementOutput p0) {

	}
}
