package dev.magnesium.shaders.gui.screen;

import net.minecraft.client.gui.components.Renderable;
import dev.magnesium.client.options.FlatUi;
import com.mojang.blaze3d.platform.InputConstants;
import dev.magnesium.shaders.Iris;
import dev.magnesium.shaders.api.v0.IrisApi;
import dev.magnesium.shaders.gui.GuiUtil;
import dev.magnesium.shaders.gui.NavigationController;
import dev.magnesium.shaders.gui.OldImageButton;
import dev.magnesium.shaders.gui.element.ShaderPackOptionList;
import dev.magnesium.shaders.gui.element.ShaderPackSelectionList;
import dev.magnesium.shaders.gui.element.widget.AbstractElementWidget;
import dev.magnesium.shaders.gui.element.widget.CommentedElementWidget;
import dev.magnesium.shaders.shaderpack.ShaderPack;
import net.minecraft.ChatFormatting;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.util.FormattedCharSequence;
import net.minecraftforge.fml.loading.FMLEnvironment;
import org.lwjgl.glfw.GLFW;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Properties;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Collectors;

public class ShaderPackScreen extends Screen implements HudHideable {
	/**
	 * Queue rendering to happen on top of all elements. Useful for tooltips or dialogs.
	 */
	public static final Set<Runnable> TOP_LAYER_RENDER_QUEUE = new HashSet<>();

	private static final Component SELECT_TITLE = Component.translatable("pack.iris.select.title").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC);
	private static final Component CONFIGURE_TITLE = Component.translatable("pack.iris.configure.title").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC);
	private static final String development = "Development Environment";
	private final Screen parent;
	private final MutableComponent irisTextComponent;
	private ShaderPackSelectionList shaderPackList;
	private ShaderPackOptionList shaderOptionList = null;
	private NavigationController navigation = null;
	private String navigationPack;
	/** Quando qualcosa e' cambiato: si applica da solo poco dopo, senza bottone. */
	private long changedAt;
	private String pendingKey;
	private FlatUi.FlatButton packsTab, settingsTab;
	private int left, top, right, bottom, pageLeft;
	private long openedAt = -1, pageAt;
	private Component notificationDialog = null;
	private int notificationDialogTimer = 0;
	private AbstractElementWidget<?> hoveredElement = null;
	private Optional<Component> hoveredElementCommentTitle = Optional.empty();
	private List<FormattedCharSequence> hoveredElementCommentBody = new ArrayList<>();
	private int hoveredElementCommentTimer = 0;
	private boolean optionMenuOpen = false;
	private boolean dropChanges = false;
	private MutableComponent developmentComponent;
	private MutableComponent updateComponent;

	private boolean guiHidden = false;
	private float guiButtonHoverTimer = 0.0f;
	private FlatUi.FlatButton openFolderButton;

	public ShaderPackScreen(Screen parent) {
		super(Component.translatable("options.iris.shaderPackSelection.title"));

		this.parent = parent;

		String irisName = Iris.MODNAME + " " + Iris.getVersion();

		if (!FMLEnvironment.production) {
			this.developmentComponent = Component.literal("Development Environment").withStyle(ChatFormatting.GOLD);
		}

		this.irisTextComponent = Component.literal(irisName).withStyle(ChatFormatting.GRAY);

		refreshForChangedPack();
	}

	@Override
	public void render(GuiGraphics guiGraphics, int mouseX, int mouseY, float delta) {
		FlatUi.beginFrame();
		if (!this.guiHidden) this.renderBackground(guiGraphics);

		if (Screen.hasControlDown() && InputConstants.isKeyDown(Minecraft.getInstance().getWindow().getWindow(), GLFW.GLFW_KEY_D)) {
			Minecraft.getInstance().setScreen(new ConfirmScreen((option) -> {
				Iris.setDebug(option);
				Minecraft.getInstance().setScreen(this);
			}, Component.literal("Shader debug mode toggle"),
				Component.literal("Debug mode helps investigate problems and shows shader errors. Would you like to enable it?"),
				Component.literal("Yes"),
				Component.literal("No")));
		}

		float open = FlatUi.ease(FlatUi.since(openedAt, 220)), page = FlatUi.ease(FlatUi.since(pageAt, 220)) * open;
		float previousHoverTimer = this.guiButtonHoverTimer;
		guiGraphics.setColor(1, 1, 1, Math.max(open, 0.02F));
		guiGraphics.pose().pushPose();
		guiGraphics.pose().translate(0, (1 - open) * 10, 0);
		if (!this.guiHidden) {
			guiGraphics.fill(left, top - 26, right, top - 6, FlatUi.BACK);
			boolean notify = notificationDialog != null && notificationDialogTimer > 0;
			guiGraphics.drawString(this.font, notify ? notificationDialog : this.title, left + 6, top - 20, 0xFFFFFFFF);
			guiGraphics.fill(left, top, pageLeft - 4, bottom, FlatUi.SIDE);
		}
		for (Renderable widget : flatWidgets) widget.render(guiGraphics, mouseX, mouseY, delta);
		guiGraphics.pose().popPose();
		if (!this.guiHidden) {
			guiGraphics.setColor(1, 1, 1, Math.max(page, 0.02F));
			guiGraphics.pose().pushPose();
			guiGraphics.pose().translate(0, (1 - page) * 12, 0);
			if (optionMenuOpen && this.shaderOptionList != null) {
				this.shaderOptionList.render(guiGraphics, mouseX, mouseY, delta);
			} else {
				this.shaderPackList.render(guiGraphics, mouseX, mouseY, delta);
			}
			guiGraphics.pose().popPose();
		}
		guiGraphics.setColor(1, 1, 1, 1);
		if (previousHoverTimer == this.guiButtonHoverTimer) {
			this.guiButtonHoverTimer = 0.0f;
		}

		if (!this.guiHidden) {
			// Draw the comment panel
			if (this.isDisplayingComment()) {
				// Determine panel height and position
				int panelHeight = Math.max(50, 18 + (this.hoveredElementCommentBody.size() * 10));
				int x = pageLeft + (right - pageLeft - panelWidth()) / 2;
				int y = bottom - panelHeight;
				// Draw panel
				guiGraphics.pose().pushPose();
				guiGraphics.pose().translate(0, 0, 90);
				GuiUtil.drawPanel(guiGraphics, x, y, panelWidth(), panelHeight);
				// Draw text
				guiGraphics.drawString(font, this.hoveredElementCommentTitle.orElse(Component.empty()), x + 4, y + 4, 0xFFFFFF);
				for (int i = 0; i < this.hoveredElementCommentBody.size(); i++) {
					guiGraphics.drawString(font, this.hoveredElementCommentBody.get(i), x + 4, (y + 16) + (i * 10), 0xFFFFFF);
				}
				guiGraphics.pose().popPose();
			}
		}

		// Render everything queued to render last
		for (Runnable render : TOP_LAYER_RENDER_QUEUE) {
			render.run();
		}
		TOP_LAYER_RENDER_QUEUE.clear();
	}

	@Override
	protected void init() {
		super.init();
		if (openedAt < 0) openedAt = pageAt = Util.getMillis();
		boolean inWorld = this.minecraft.level != null;
		int panel = width;
		if (width > 550 && width / (float) height > 1.25F) panel = Math.max(550, (int) (height * 1.25F));
		left = (width - panel) / 2 + panel / 40;
		right = width - left;
		top = Math.max(30, height / 8);
		bottom = Math.min(height - 30, top + height * 3 / 4);
		Component packs = Component.translatable("options.iris.shaderPackList"), settings = Component.translatable("options.iris.shaderPackSettings"), folder = Component.translatable("options.iris.openShaderPackFolder");
		int side = Math.max(70, Math.max(font.width(packs), Math.max(font.width(settings), font.width(folder))) + 24);
		pageLeft = left + Math.min(side, (right - left) / 3);

		this.removeWidget(this.shaderPackList);
		this.removeWidget(this.shaderOptionList);

		this.shaderPackList = new ShaderPackSelectionList(this, this.minecraft, right - pageLeft, this.height, top, bottom, pageLeft, right);

		if (Iris.getCurrentPack().isPresent() && this.navigation != null) {
			ShaderPack currentPack = Iris.getCurrentPack().get();

			this.shaderOptionList = new ShaderPackOptionList(this, this.navigation, currentPack, this.minecraft, right - pageLeft, this.height, top, bottom, pageLeft, right);
			this.navigation.setActiveOptionList(this.shaderOptionList);

			this.shaderOptionList.rebuild();
		} else {
			optionMenuOpen = false;
			this.shaderOptionList = null;
		}

		this.clearWidgets();
		flatWidgets.clear();

		if (!this.guiHidden) {
			this.addWidget(optionMenuOpen && shaderOptionList != null ? shaderOptionList : shaderPackList);

			int sideWidth = pageLeft - left - 4;
			packsTab = flat(left, top, sideWidth, 18, packs, true, () -> showSettings(false));
			settingsTab = flat(left, top + 18, sideWidth, 18, settings, true, () -> showSettings(true));
			openFolderButton = flat(left, top + 40, sideWidth, 18, folder, true, this::openShaderPackFolder);

			int at = right;
			// Le modifiche si applicano da sole: resta solo "Fatto"
			int width = Math.max(65, font.width(CommonComponents.GUI_DONE) + 16);
			flat(at - width, bottom + 5, width, 20, CommonComponents.GUI_DONE, false, this::onClose);
			refreshScreenSwitchButton();
		}

		if (inWorld) {
			Component showOrHide = this.guiHidden
				? Component.translatable("options.iris.gui.show")
				: Component.translatable("options.iris.gui.hide");
			flat(left, bottom + 5, Math.max(65, font.width(showOrHide) + 16), 20, showOrHide, false, () -> {
				this.guiHidden = !this.guiHidden;
				this.init();
			});
		}

		// NB: Don't let comment remain when exiting options screen
		// https://github.com/IrisShaders/Iris/issues/1494
		this.hoveredElement = null;
		this.hoveredElementCommentTimer = 0;
	}

	private final List<Renderable> flatWidgets = new ArrayList<>();

	private FlatUi.FlatButton flat(int x, int y, int width, int height, Component text, boolean page, Runnable action) {
		FlatUi.FlatButton button = addWidget(new FlatUi.FlatButton(x, y, width, height, text, page, action));
		flatWidgets.add(button);
		return button;
	}

	private int panelWidth() {
		return Math.min(314, right - pageLeft - 4);
	}

	private void showSettings(boolean settings) {
		if (settings == optionMenuOpen) return;
		optionMenuOpen = settings;
		pageAt = Util.getMillis();
		// Prima si applica: altrimenti si vedrebbero le impostazioni del pacchetto di prima
		applyChanges();
		setFocused(shaderPackList.getFocused());
		init();
	}

	public void refreshForChangedPack() {
		if (Iris.getCurrentPack().isPresent()) {
			ShaderPack currentPack = Iris.getCurrentPack().get();

			// Stesso pacchetto con opzioni nuove: si resta sulla stessa pagina e allo stesso punto
			boolean samePack = this.navigation != null && Objects.equals(navigationPack, Iris.getCurrentPackName());
			if (!samePack) this.navigation = new NavigationController(currentPack.getMenuContainer());
			navigationPack = Iris.getCurrentPackName();

			if (this.shaderOptionList != null) {
				double scrolled = this.shaderOptionList.getScrollAmount();
				this.shaderOptionList.applyShaderPack(currentPack);
				this.shaderOptionList.rebuild();
				if (samePack) this.shaderOptionList.setScrollAmount(scrolled);
			}
		} else {
			this.navigation = null;
		}

		refreshScreenSwitchButton();
	}

	public void refreshScreenSwitchButton() {
		if (settingsTab != null) {
			packsTab.selected = !optionMenuOpen;
			settingsTab.selected = optionMenuOpen;
			settingsTab.active = optionMenuOpen || shaderPackList.getTopButtonRow().shadersEnabled;
		}
	}

	@Override
	public void tick() {
		super.tick();
		autoApply();

		if (this.notificationDialogTimer > 0) {
			this.notificationDialogTimer--;
		}

		if (this.hoveredElement != null) {
			this.hoveredElementCommentTimer++;
		} else {
			this.hoveredElementCommentTimer = 0;
		}
	}

	@Override
	public boolean keyPressed(int key, int j, int k) {
		if (key == GLFW.GLFW_KEY_ESCAPE) {
			if (this.guiHidden) {
				this.guiHidden = false;
				this.init();

				return true;
			} else if (this.navigation != null && this.navigation.hasHistory()) {
				this.navigation.back();

				return true;
			} else if (this.optionMenuOpen) {
				this.optionMenuOpen = false;
				this.init();

				return true;
			}
		} else if (key == GLFW.GLFW_KEY_TAB) {
			if (!optionMenuOpen) {
				shaderPackList.keyPressed(GLFW.GLFW_KEY_ENTER, 0, 0);
			}

			this.optionMenuOpen = !this.optionMenuOpen;

			// UX: Apply changes before switching screens to avoid unintuitive behavior
			//
			// Not doing this leads to unintuitive behavior, since selecting a pack in the
			// list (but not applying) would open the settings for the previous pack, rather
			// than opening the settings for the selected (but not applied) pack.
			this.applyChanges();

			this.init();

			this.setFocused(null);
		}

		return this.guiHidden || super.keyPressed(key, j, k);
	}

	@Override
	public void onFilesDrop(List<Path> paths) {
		if (this.optionMenuOpen) {
			onOptionMenuFilesDrop(paths);
		} else {
			onPackListFilesDrop(paths);
		}
	}

	public void onPackListFilesDrop(List<Path> paths) {
		List<Path> packs = paths.stream().filter(Iris::isValidShaderpack).toList();

		for (Path pack : packs) {
			String fileName = pack.getFileName().toString();

			try {
				Iris.getShaderpacksDirectoryManager().copyPackIntoDirectory(fileName, pack);
			} catch (FileAlreadyExistsException e) {
				this.notificationDialog = Component.translatable(
					"options.iris.shaderPackSelection.copyErrorAlreadyExists",
					fileName
				).withStyle(ChatFormatting.ITALIC, ChatFormatting.RED);

				this.notificationDialogTimer = 100;
				this.shaderPackList.refresh();

				return;
			} catch (IOException e) {
				Iris.logger.warn("Error copying dragged shader pack", e);

				this.notificationDialog = Component.translatable(
					"options.iris.shaderPackSelection.copyError",
					fileName
				).withStyle(ChatFormatting.ITALIC, ChatFormatting.RED);

				this.notificationDialogTimer = 100;
				this.shaderPackList.refresh();

				return;
			}
		}

		// After copying the relevant files over to the folder, make sure to refresh the shader pack list.
		this.shaderPackList.refresh();

		if (packs.isEmpty()) {
			// If zero packs were added, then notify the user that the files that they added weren't actually shader
			// packs.

			if (paths.size() == 1) {
				// If a single pack could not be added, provide a message with that pack in the file name
				String fileName = paths.get(0).getFileName().toString();

				this.notificationDialog = Component.translatable(
					"options.iris.shaderPackSelection.failedAddSingle",
					fileName
				).withStyle(ChatFormatting.ITALIC, ChatFormatting.RED);
			} else {
				// Otherwise, show a generic message.

				this.notificationDialog = Component.translatable(
					"options.iris.shaderPackSelection.failedAdd"
				).withStyle(ChatFormatting.ITALIC, ChatFormatting.RED);
			}

		} else if (packs.size() == 1) {
			// In most cases, users will drag a single pack into the selection menu. So, let's special case it.
			String packName = packs.get(0).getFileName().toString();

			this.notificationDialog = Component.translatable(
				"options.iris.shaderPackSelection.addedPack",
				packName
			).withStyle(ChatFormatting.ITALIC, ChatFormatting.YELLOW);

			// Select the pack that the user just added, since if a user just dragged a pack in, they'll probably want
			// to actually use that pack afterwards.
			this.shaderPackList.select(packName);
		} else {
			// We also support multiple packs being dragged and dropped at a time. Just show a generic success message
			// in that case.
			this.notificationDialog = Component.translatable(
				"options.iris.shaderPackSelection.addedPacks",
				packs.size()
			).withStyle(ChatFormatting.ITALIC, ChatFormatting.YELLOW);
		}

		// Show the relevant message for 5 seconds (100 ticks)
		this.notificationDialogTimer = 100;
	}

	public void displayNotification(Component component) {
		this.notificationDialog = component;
		this.notificationDialogTimer = 100;
	}

	public void onOptionMenuFilesDrop(List<Path> paths) {
		// If more than one option file has been dragged, display an error
		// as only one option file should be imported at a time
		if (paths.size() != 1) {
			this.notificationDialog = Component.translatable(
				"options.iris.shaderPackOptions.tooManyFiles"
			).withStyle(ChatFormatting.ITALIC, ChatFormatting.RED);
			this.notificationDialogTimer = 100; // 5 seconds (100 ticks)

			return;
		}

		this.importPackOptions(paths.get(0));
	}

	public void importPackOptions(Path settingFile) {
		try (InputStream in = Files.newInputStream(settingFile)) {
			Properties properties = new Properties();
			properties.load(in);

			Iris.queueShaderPackOptionsFromProperties(properties);

			this.notificationDialog = Component.translatable(
				"options.iris.shaderPackOptions.importedSettings",
				settingFile.getFileName().toString()
			).withStyle(ChatFormatting.ITALIC, ChatFormatting.YELLOW);
			this.notificationDialogTimer = 100; // 5 seconds (100 ticks)

			if (this.navigation != null) {
				this.navigation.refresh();
			}
		} catch (Exception e) {
			// If the file could not be properly parsed or loaded,
			// log the error and display a message to the user
			Iris.logger.error("Error importing shader settings file \"" + settingFile.toString() + "\"", e);

			this.notificationDialog = Component.translatable(
				"options.iris.shaderPackOptions.failedImport",
				settingFile.getFileName().toString()
			).withStyle(ChatFormatting.ITALIC, ChatFormatting.RED);
			this.notificationDialogTimer = 100; // 5 seconds (100 ticks)
		}
	}

	@Override
	public void onClose() {
		if (!dropChanges) {
			applyChanges();
		} else {
			discardChanges();
		}

		try {
			shaderPackList.close();
		} catch (IOException e) {
			Iris.logger.error("Failed to safely close shaderpack selection!", e);
		}

		this.minecraft.setScreen(parent);
	}

	private void dropChangesAndClose() {
		dropChanges = true;
		onClose();
	}

	public void applyChanges() {
		ShaderPackSelectionList.BaseEntry base = this.shaderPackList.getSelected();
		boolean enabled = this.shaderPackList.getTopButtonRow().shadersEnabled;
		boolean previousShadersEnabled = Iris.getIrisConfig().areShadersEnabled();

		if (enabled != previousShadersEnabled) {
			IrisApi.getInstance().getConfig().setShadersEnabledAndApply(enabled);
		}

		if (!(base instanceof ShaderPackSelectionList.ShaderPackEntry entry)) {
			return;
		}

		this.shaderPackList.setApplied(entry);

		String name = entry.getPackName();

		// If the pack is being changed, clear pending options from the previous pack to
		// avoid possible undefined behavior from applying one pack's options to another pack
		if (!name.equals(Iris.getCurrentPackName())) {
			Iris.clearShaderPackOptionQueue();
		}

		String previousPackName = Iris.getIrisConfig().getShaderPackName().orElse(null);

		// Only reload if the pack would be different from before, or shaders were toggled, or options were changed, or if we're about to reset options.
		if (!name.equals(previousPackName) || !Iris.getShaderPackOptionQueue().isEmpty() || Iris.shouldResetShaderPackOptionsOnNextReload()) {
			Iris.getIrisConfig().setShaderPackName(name);
			IrisApi.getInstance().getConfig().setShadersEnabledAndApply(enabled);
		}

		refreshForChangedPack();
	}

	/** Cosa e' cambiato rispetto al pacchetto in uso; null se niente. */
	private String pending() {
		boolean enabled = shaderPackList.getTopButtonRow().shadersEnabled;
		String key = "";
		if (enabled != Iris.getIrisConfig().areShadersEnabled()) key += "e" + enabled;
		if (shaderPackList.getSelected() instanceof ShaderPackSelectionList.ShaderPackEntry entry
			&& !entry.getPackName().equals(Iris.getIrisConfig().getShaderPackName().orElse(null))) key += "p" + entry.getPackName();
		if (!Iris.getShaderPackOptionQueue().isEmpty()) key += "o" + Iris.getShaderPackOptionQueue().hashCode();
		if (Iris.shouldResetShaderPackOptionsOnNextReload()) key += "r";
		return key.isEmpty() ? null : key;
	}

	/** Dopo mezzo secondo senza altre modifiche, e mai mentre si trascina uno slider, il pacchetto si ricarica. */
	private void autoApply() {
		String key = pending();
		if (key == null) {
			pendingKey = null;
			return;
		}
		long now = Util.getMillis();
		if (!key.equals(pendingKey)) {
			pendingKey = key;
			changedAt = now;
			return;
		}
		if (now - changedAt < 500 || GLFW.glfwGetMouseButton(minecraft.getWindow().getWindow(), GLFW.GLFW_MOUSE_BUTTON_LEFT) == GLFW.GLFW_PRESS) return;
		pendingKey = null;
		applyChanges();
	}

	private void discardChanges() {
		Iris.clearShaderPackOptionQueue();
	}

	private void openShaderPackFolder() {
		CompletableFuture.runAsync(() -> {
			Util.getPlatform().openUri(Iris.getShaderpacksDirectoryManager().getDirectoryUri());
		});
	}

	// Let the screen know if an element is hovered or not, allowing for accurately updating which element is hovered
	public void setElementHoveredStatus(AbstractElementWidget<?> widget, boolean hovered) {
		if (hovered && widget != this.hoveredElement) {
			this.hoveredElement = widget;

			if (widget instanceof CommentedElementWidget) {
				this.hoveredElementCommentTitle = ((CommentedElementWidget<?>) widget).getCommentTitle();

				Optional<Component> commentBody = ((CommentedElementWidget<?>) widget).getCommentBody();
				if (!commentBody.isPresent()) {
					this.hoveredElementCommentBody.clear();
				} else {
					String rawCommentBody = commentBody.get().getString();

					// Strip any trailing "."s
					if (rawCommentBody.endsWith(".")) {
						rawCommentBody = rawCommentBody.substring(0, rawCommentBody.length() - 1);
					}
					// Split comment body into lines by separator ". "
					List<MutableComponent> splitByPeriods = Arrays.stream(rawCommentBody.split("\\. [ ]*")).map(Component::literal).toList();
					// Line wrap
					this.hoveredElementCommentBody = new ArrayList<>();
					for (MutableComponent text : splitByPeriods) {
						this.hoveredElementCommentBody.addAll(this.font.split(text, panelWidth() - 8));
					}
				}
			} else {
				this.hoveredElementCommentTitle = Optional.empty();
				this.hoveredElementCommentBody.clear();
			}

			this.hoveredElementCommentTimer = 0;
		} else if (!hovered && widget == this.hoveredElement) {
			this.hoveredElement = null;
			this.hoveredElementCommentTitle = Optional.empty();
			this.hoveredElementCommentBody.clear();
			this.hoveredElementCommentTimer = 0;
		}
	}

	public boolean isDisplayingComment() {
		return this.hoveredElementCommentTimer > 20 &&
			this.hoveredElementCommentTitle.isPresent() &&
			!this.hoveredElementCommentBody.isEmpty();
	}

	public FlatUi.FlatButton getBottomRowOption() {
		return openFolderButton;
	}
}
