package dev.magnesium.client.options;

import dev.magnesium.shaders.gui.screen.ShaderPackScreen;
import dev.magnesium.startup.ShaderEngine;
import net.minecraft.ChatFormatting;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.navigation.CommonInputs;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.VideoSettingsScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Le impostazioni video di Magnesium. Disposizione, misure e controlli vengono da Sodium (JellySquid) ed Embeddium
 * (embeddedt), LGPL-3.0; le animazioni e il collegamento alle opzioni di Minecraft sono di Magnesium.
 */
public final class VideoScreen extends Screen {
	private static final int ROW = 18, GAP = 4, MIN_WIDTH = 550;
	private static final int ACCENT = 0xFFF2B866, BACK = 0x90000000, BACK_HOVER = 0xE0000000, TEXT = 0xFFFFFFFF, MUTED = 0xFFA0A0A0;

	private static int selected;

	private final Screen parent;
	private final int oldMipmaps;
	private final List<SettingPages> pages = SettingPages.create();
	private final List<Tab> tabs = new ArrayList<>();
	private final List<Row> rows = new ArrayList<>();
	private final Motion scroll = new Motion(0, 18), marker = new Motion(-1, 16);

	private EditBox search;
	private String query = "";
	private int left, top, right, bottom, pageLeft, contentHeight;
	private long openedAt = -1, pageAt, frameAt;
	private int pageDirection = 1;
	private boolean draggingBar;
	private Row hovered;
	private long hoveredAt;

	public VideoScreen(Screen parent) {
		super(Component.translatable("options.videoTitle"));
		this.parent = parent;
		oldMipmaps = Minecraft.getInstance().options.mipmapLevels().get();
		selected = Mth.clamp(selected, 0, pages.size() - 1);
	}

	private static float ease(float t) {
		t = 1 - Mth.clamp(t, 0, 1);
		return 1 - t * t * t;
	}

	private static float since(long start, float millis) {
		return (Util.getMillis() - start) / millis;
	}

	private static int blend(int from, int to, float t) {
		int color = 0;
		for (int shift = 0; shift < 32; shift += 8) color |= (int) Mth.lerp(t, from >>> shift & 255, to >>> shift & 255) << shift;
		return color;
	}

	private static int fade(int color, float alpha) {
		// Il testo quasi trasparente Minecraft lo disegna pieno
		return Math.max(4, (int) ((color >>> 24) * alpha)) << 24 | color & 0xFFFFFF;
	}

	private void click() {
		minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK.value(), 1));
	}

	@Override
	protected void init() {
		if (openedAt < 0) openedAt = pageAt = Util.getMillis();
		int panel = width;
		if (width > MIN_WIDTH && width / (float) height > 1.25F) panel = Math.max(MIN_WIDTH, (int) (height * 1.25F));
		left = (width - panel) / 2 + panel / 40;
		right = width - left;
		top = Math.max(30, height / 8);
		bottom = Math.min(height - 30, top + height * 3 / 4);

		int side = 70;
		for (SettingPages page : pages) side = Math.max(side, font.width(page.name()) + 24);
		Component shaders = Component.translatable("options.iris.shaderPackSelection");
		if (ShaderEngine.ENABLED) side = Math.max(side, font.width(shaders) + 24);
		pageLeft = left + Math.min(side, (right - left) * 2 / 5);

		search = addWidget(new EditBox(font, left + 6, top - 20, right - left - 12, 12, Component.translatable("gui.recipebook.search_hint")));
		search.setBordered(false);
		search.setHint(Component.translatable("gui.recipebook.search_hint").withStyle(ChatFormatting.GRAY));
		search.setValue(query);
		search.setResponder(text -> {
			if (text.equals(query)) return;
			query = text;
			showRows();
		});

		tabs.clear();
		for (int i = 0; i < pages.size(); i++) {
			int index = i;
			tabs.add(addWidget(new Tab(left, top + i * ROW, pageLeft - left - 4, pages.get(i).name(), true, () -> select(index))));
		}
		int extra = top + pages.size() * ROW + GAP;
		if (ShaderEngine.ENABLED) {
			tabs.add(addWidget(new Tab(left, extra, pageLeft - left - 4, shaders, true, () -> minecraft.setScreen(new ShaderPackScreen(this)))));
			extra += ROW;
		}
		// Le impostazioni di modelli e texture dei resource pack per OptiFine (ETF ed EMF)
		if (dev.magnesium.startup.EntityFeatures.ENABLED) tabs.add(addWidget(new Tab(left, extra, pageLeft - left - 4, Component.literal("ETF / EMF"), true, () -> {
			Screen screen = dev.magnesium.etf.ETF.getConfigScreen(this);
			if (screen != null) minecraft.setScreen(screen);
		})));
		int done = Math.max(65, font.width(CommonComponents.GUI_DONE) + 16);
		tabs.add(addWidget(new Tab(right - done, bottom + 5, done, CommonComponents.GUI_DONE, false, this::onClose)));
		marker.jump(top + selected * ROW);
		showRows();
	}

	private void select(int index) {
		if (index == selected && query.isEmpty()) return;
		pageDirection = index >= selected ? 1 : -1;
		selected = index;
		query = "";
		search.setValue("");
		pageAt = Util.getMillis();
		scroll.jump(0);
		showRows();
	}

	private void showRows() {
		rows.forEach(this::removeWidget);
		rows.clear();
		hovered = null;
		String wanted = query.toLowerCase(Locale.ROOT).trim();
		int y = 0;
		for (int i = 0; i < pages.size(); i++) {
			if (wanted.isEmpty() && i != selected) continue;
			for (List<Setting> group : pages.get(i).groups()) {
				int before = rows.size();
				for (Setting setting : group) {
					if (!wanted.isEmpty() && !setting.name.getString().toLowerCase(Locale.ROOT).contains(wanted)) continue;
					rows.add(addWidget(new Row(setting, y, right - pageLeft - 6)));
					y += ROW;
				}
				if (rows.size() > before) y += GAP;
			}
		}
		contentHeight = Math.max(0, y - GAP);
		scroll.target = Mth.clamp(scroll.target, 0, maxScroll());
	}

	private int maxScroll() {
		return Math.max(0, contentHeight - (bottom - top));
	}

	private long saveAt;

	@Override
	public void tick() {
		// Ogni modifica si salva da sola, poco dopo: nessun bottone da premere
		if (saveAt != 0 && Util.getMillis() >= saveAt) {
			saveAt = 0;
			minecraft.options.save();
			Extra.save();
		}
		search.tick();
	}

	@Override
	public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
		long now = Util.getNanos();
		float seconds = frameAt == 0 ? 0 : Math.min((now - frameAt) / 1e9F, 0.1F);
		frameAt = now;

		renderBackground(graphics);
		float open = ease(since(openedAt, 220));
		graphics.setColor(1, 1, 1, Math.max(open, 0.02F));
		graphics.pose().pushPose();
		graphics.pose().translate(0, (1 - open) * 10, 0);

		graphics.fill(left, top - 26, right, top - 6, search.isFocused() ? BACK_HOVER : BACK);
		search.render(graphics, mouseX, mouseY, partialTick);
		boolean searching = !query.isBlank();
		graphics.fill(left, top, pageLeft - 4, bottom, 0x50000000);
		marker.to(top + selected * ROW, seconds);
		for (Tab tab : tabs) tab.draw(graphics, mouseX, mouseY, seconds);
		if (!searching) {
			graphics.pose().pushPose();
			graphics.pose().translate(0, marker.value - (int) marker.value, 0);
			graphics.fill(left, (int) marker.value, left + 2, (int) marker.value + ROW, ACCENT);
			graphics.pose().popPose();
		}

		if (getFocused() instanceof Row row && minecraft.getLastInputType().isKeyboard()) {
			scroll.target = Mth.clamp(scroll.target, row.base + ROW - (bottom - top), row.base);
		}
		scroll.target = Mth.clamp(scroll.target, 0, maxScroll());
		scroll.step(seconds);

		Row over = null;
		graphics.enableScissor(pageLeft, top, right, bottom);
		for (int i = 0; i < rows.size(); i++) {
			Row row = rows.get(i);
			row.place(top - scroll.value);
			if (row.getY() + ROW < top || row.getY() > bottom) continue;
			float enter = searching ? 1 : ease((Util.getMillis() - pageAt - Math.min(i, 16) * 14) / 200F);
			graphics.pose().pushPose();
			graphics.pose().translate(0, top - scroll.value + row.base - row.getY() + (1 - enter) * 12 * pageDirection, 0);
			graphics.setColor(1, 1, 1, Math.max(enter * open, 0.02F));
			row.draw(graphics, mouseX, mouseY, seconds);
			graphics.pose().popPose();
			if (row.isHovered() || row.isFocused()) over = row.isHovered() || over == null ? row : over;
		}
		graphics.setColor(1, 1, 1, Math.max(open, 0.02F));
		drawScrollBar(graphics);
		graphics.disableScissor();
		graphics.pose().popPose();
		graphics.setColor(1, 1, 1, 1);

		if (over != hovered) {
			hovered = over;
			hoveredAt = Util.getMillis();
		}
		if (over != null && !isDragging()) drawTooltip(graphics, over, ease((Util.getMillis() - hoveredAt - 350) / 160F));
	}

	private void drawScrollBar(GuiGraphics graphics) {
		int max = maxScroll(), view = bottom - top;
		if (max == 0) return;
		int size = Math.max(16, view * view / contentHeight), y = top + (int) ((view - size) * scroll.value / max);
		graphics.fill(right - 4, top, right, bottom, 0x50000000);
		graphics.fill(right - 4, y, right, y + size, draggingBar ? ACCENT : 0xFFB0B0B0);
	}

	private void drawTooltip(GuiGraphics graphics, Row row, float shown) {
		if (shown <= 0.01F) return;
		Component text = row.setting.tooltip();
		if (text.getString().isEmpty()) return;
		List<FormattedCharSequence> lines = font.split(text, row.getWidth() - 10);
		int boxHeight = lines.size() * 11 + 7, y = row.getY() + ROW;
		if (y + boxHeight > bottom) y = row.getY() - boxHeight;
		if (y < 0) y = row.getY() + ROW;
		graphics.pose().pushPose();
		graphics.pose().translate(0, (1 - shown) * 4, 90);
		graphics.fill(row.getX(), y, row.getX() + row.getWidth(), y + boxHeight, fade(0xF0101010, shown));
		graphics.renderOutline(row.getX(), y, row.getWidth(), boxHeight, fade(ACCENT, shown));
		for (int i = 0; i < lines.size(); i++) graphics.drawString(font, lines.get(i), row.getX() + 5, y + 4 + i * 11, fade(TEXT, shown), false);
		graphics.pose().popPose();
	}

	@Override
	public boolean mouseClicked(double mouseX, double mouseY, int button) {
		if (maxScroll() > 0 && mouseX >= right - 6 && mouseX < right && mouseY >= top && mouseY < bottom) {
			draggingBar = true;
			dragBar(mouseY);
			return true;
		}
		boolean handled = super.mouseClicked(mouseX, mouseY, button);
		if (!handled) setFocused(null);
		return handled;
	}

	private void dragBar(double mouseY) {
		int view = bottom - top, size = Math.max(16, view * view / contentHeight);
		scroll.target = (float) Mth.clamp((mouseY - top - size / 2.0) / (view - size) * maxScroll(), 0, maxScroll());
	}

	@Override
	public boolean mouseDragged(double mouseX, double mouseY, int button, double dx, double dy) {
		if (draggingBar) {
			dragBar(mouseY);
			return true;
		}
		return super.mouseDragged(mouseX, mouseY, button, dx, dy);
	}

	@Override
	public boolean mouseReleased(double mouseX, double mouseY, int button) {
		draggingBar = false;
		return super.mouseReleased(mouseX, mouseY, button);
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double amount) {
		scroll.target = Mth.clamp(scroll.target - (float) amount * ROW * 2, 0, maxScroll());
		return true;
	}

	@Override
	public boolean keyPressed(int key, int scanCode, int modifiers) {
		if (key == GLFW.GLFW_KEY_F && hasControlDown()) {
			setFocused(search);
			return true;
		}
		return super.keyPressed(key, scanCode, modifiers);
	}

	@Override
	public void onClose() {
		minecraft.setScreen(parent);
	}

	@Override
	public void removed() {
		minecraft.options.save();
		Extra.save();
		minecraft.getWindow().changeFullscreenVideoMode();
		if (minecraft.options.mipmapLevels().get() != oldMipmaps) {
			minecraft.updateMaxMipLevel(minecraft.options.mipmapLevels().get());
			minecraft.delayTextureReload();
		}
	}

	/** Dopo ogni modifica: la scala dell'interfaccia vale subito. */
	private void changed(int oldScale) {
		saveAt = Util.getMillis() + 300;
		// Le schede che Minecraft sa avere problemi con "Favolosa" la saltano
		if (minecraft.getGpuWarnlistManager().isShowingWarning()) minecraft.getGpuWarnlistManager().dismissWarningAndSkipFabulous();
		if (minecraft.options.guiScale().get() != oldScale) minecraft.resizeDisplay();
	}

	private static void narrate(NarrationElementOutput output, Component name) {
		output.add(NarratedElementType.TITLE, name);
	}

	/** Le pagine a sinistra e i pulsanti in basso. */
	private final class Tab extends AbstractWidget {
		private final boolean flat;
		private final Runnable action;
		private final Motion hover = new Motion(0, 14);

		Tab(int x, int y, int width, Component name, boolean page, Runnable action) {
			super(x, y, width, page ? ROW : 20, name);
			this.flat = page;
			this.action = action;
		}

		void draw(GuiGraphics graphics, int mouseX, int mouseY, float seconds) {
			isHovered = isMouseOver(mouseX, mouseY);
			float lit = hover.to(isHovered || isFocused() ? 1 : 0, seconds);
			if (!flat || lit > 0) graphics.fill(getX(), getY(), getX() + width, getY() + height, flat ? fade(BACK_HOVER, lit) : blend(BACK, BACK_HOVER, lit));
			if (isFocused() && minecraft.getLastInputType().isKeyboard()) graphics.renderOutline(getX(), getY(), width, height, TEXT);
			boolean current = flat && query.isBlank() && tabs.indexOf(this) == selected;
			int y = getY() + (height - 8) / 2;
			if (!flat) graphics.drawCenteredString(font, getMessage(), getX() + width / 2, y, TEXT);
			else {
				graphics.pose().pushPose();
				graphics.pose().translate(lit * 2, 0, 0);
				graphics.drawString(font, font.substrByWidth(getMessage(), width - 12).getString(), getX() + 8, y, current ? ACCENT : TEXT);
				graphics.pose().popPose();
			}
		}

		@Override
		public void onClick(double mouseX, double mouseY) {
			action.run();
		}

		@Override
		public boolean keyPressed(int key, int scanCode, int modifiers) {
			if (!CommonInputs.selected(key)) return false;
			click();
			action.run();
			return true;
		}

		@Override
		protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
		}

		@Override
		protected void updateWidgetNarration(NarrationElementOutput output) {
			defaultButtonNarrationText(output);
		}
	}

	private final class Row extends AbstractWidget {
		private static final int TRACK = 90;

		private final Setting setting;
		private final int base;
		private final Motion hover = new Motion(0, 14), value, change = new Motion(0, 12);
		private String shown;

		Row(Setting setting, int base, int width) {
			super(pageLeft, top + base, width, ROW, setting.name);
			this.setting = setting;
			this.base = base;
			active = setting.isAvailable();
			value = new Motion(target(), 18);
		}

		private float target() {
			return setting instanceof Setting.Range range ? (float) range.position() : setting instanceof Setting.Toggle toggle && toggle.isOn() ? 1 : 0;
		}

		void place(float offset) {
			setY(Mth.floor(offset + base));
		}

		private int trackX() {
			return getX() + width - TRACK - 6;
		}

		@Override
		public boolean isMouseOver(double mouseX, double mouseY) {
			return mouseY >= top && mouseY < bottom && super.isMouseOver(mouseX, mouseY);
		}

		@Override
		protected boolean clicked(double mouseX, double mouseY) {
			return mouseY >= top && mouseY < bottom && super.clicked(mouseX, mouseY);
		}

		void draw(GuiGraphics graphics, int mouseX, int mouseY, float seconds) {
			isHovered = !draggingBar && mouseY >= top && mouseY < bottom && mouseX >= getX() && mouseX < getX() + width && mouseY >= getY() && mouseY < getY() + ROW;
			active = setting.isAvailable();
			boolean held = isDragging() && VideoScreen.this.getFocused() == this;
			float lit = hover.to(isHovered || isFocused() || held ? 1 : 0, seconds);
			int x = getX(), y = getY(), end = x + width, textY = y + 5;
			graphics.fill(x, y, end, y + ROW, blend(BACK, BACK_HOVER, lit));
			if (lit > 0) graphics.fill(x, y, x + 1, y + ROW, fade(ACCENT, lit));
			if (isFocused() && minecraft.getLastInputType().isKeyboard()) graphics.renderOutline(x, y, width, ROW, TEXT);

			int color = active ? TEXT : MUTED, taken;
			value.to(target(), seconds);
			if (setting instanceof Setting.Toggle toggle) {
				taken = 24;
				int box = end - 16, boxY = y + 4;
				graphics.renderOutline(box, boxY, 10, 10, blend(color, ACCENT, value.value));
				if (value.value > 0.01F) {
					graphics.pose().pushPose();
					graphics.pose().translate(box + 5, boxY + 5, 0);
					graphics.pose().scale(value.value, value.value, 1);
					graphics.fill(-3, -3, 3, 3, ACCENT);
					graphics.pose().popPose();
				}
			} else if (setting instanceof Setting.Range range) {
				String text = range.text();
				int textWidth = font.width(text);
				float open = active ? lit : 0;
				if (open > 0.01F) {
					int track = trackX();
					float thumb = value.value * TRACK;
					graphics.fill(track, y + 8, track + TRACK, y + 10, fade(0xFF606060, open));
					graphics.fill(track, y + 8, track + (int) thumb, y + 10, fade(ACCENT, open));
					graphics.pose().pushPose();
					graphics.pose().translate(track + thumb, y + 9, 0);
					graphics.pose().scale(1, open, 1);
					graphics.fill(-2, -5, 2, 5, held ? ACCENT : TEXT);
					graphics.pose().popPose();
				}
				float textX = Mth.lerp(open, end - 6 - textWidth, trackX() - 8 - textWidth);
				drawAt(graphics, text, textX, textY, color);
				taken = (int) (end - textX);
			} else {
				String text = ((Setting.Choice) setting).text();
				if (shown != null && !shown.equals(text)) change.jump(1);
				shown = text;
				change.to(0, seconds);
				int textWidth = font.width(text);
				graphics.pose().pushPose();
				graphics.pose().translate(0, change.value * 6, 0);
				graphics.drawString(font, text, end - 6 - textWidth, textY, fade(color, 1 - change.value));
				graphics.pose().popPose();
				taken = textWidth + 12;
			}
			int room = width - taken - 12;
			String name = setting.name.getString();
			if (font.width(name) > room) name = font.plainSubstrByWidth(name, Math.max(10, room - font.width("..."))) + "...";
			graphics.drawString(font, name, x + 6, textY, color);
		}

		private void drawAt(GuiGraphics graphics, String text, float x, int y, int color) {
			graphics.pose().pushPose();
			graphics.pose().translate(x, 0, 0);
			graphics.drawString(font, text, 0, y, color);
			graphics.pose().popPose();
		}

		private void change(Runnable action) {
			int scale = minecraft.options.guiScale().get();
			action.run();
			changed(scale);
		}

		@Override
		public void onClick(double mouseX, double mouseY) {
			if (setting instanceof Setting.Toggle toggle) change(toggle::flip);
			else if (setting instanceof Setting.Choice choice) change(() -> choice.next(hasShiftDown()));
			else if (mouseX >= trackX() - 4) slide(mouseX);
		}

		private void slide(double mouseX) {
			((Setting.Range) setting).move((mouseX - trackX()) / TRACK);
		}

		@Override
		protected void onDrag(double mouseX, double mouseY, double dx, double dy) {
			if (setting instanceof Setting.Range) slide(mouseX);
		}

		@Override
		public void onRelease(double mouseX, double mouseY) {
			if (setting instanceof Setting.Range range) change(range::commit);
		}

		@Override
		public boolean keyPressed(int key, int scanCode, int modifiers) {
			if (!active) return false;
			boolean back = key == GLFW.GLFW_KEY_LEFT, forward = key == GLFW.GLFW_KEY_RIGHT;
			if (setting instanceof Setting.Range range) {
				if (!back && !forward) return false;
				change(() -> range.step(back ? -1 : 1));
				return true;
			}
			if (!CommonInputs.selected(key)) return false;
			click();
			if (setting instanceof Setting.Toggle toggle) change(toggle::flip);
			else change(() -> ((Setting.Choice) setting).next(hasShiftDown()));
			return true;
		}

		@Override
		protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
		}

		@Override
		protected void updateWidgetNarration(NarrationElementOutput output) {
			Component state = setting instanceof Setting.Toggle toggle ? CommonComponents.optionStatus(toggle.isOn()) : Component.literal(setting instanceof Setting.Range range ? range.text() : ((Setting.Choice) setting).text());
			narrate(output, CommonComponents.optionNameValue(setting.name, state));
		}
	}
}
