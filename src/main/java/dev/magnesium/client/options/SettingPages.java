package dev.magnesium.client.options;

import com.mojang.blaze3d.platform.Monitor;
import com.mojang.blaze3d.platform.Window;
import dev.magnesium.client.PowerSaver;
import dev.magnesium.client.RenderScale;
import dev.magnesium.client.leaves.Leaves;
import dev.magnesium.client.lod.FarOptions;
import dev.magnesium.client.lod.FarTerrain;
import dev.magnesium.mixin.client.extras.VideoSettingsAccessor;
import dev.magnesium.shaders.gui.option.IrisVideoSettings;
import dev.magnesium.startup.ExtraSwitches;
import dev.magnesium.startup.ShaderEngine;
import net.minecraft.client.Minecraft;
import net.minecraft.client.OptionInstance;
import net.minecraft.client.Options;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/** Le pagine del menu, divise come quelle di Sodium ed Embeddium. */
record SettingPages(Component name, List<List<Setting>> groups) {
	private static Component text(String key) {
		return Component.translatable("magnesium.video." + key + ".tooltip");
	}

	private static List<Setting> extras(Extra... extras) {
		return Arrays.stream(extras).<Setting>map(Setting.Toggle::new).toList();
	}

	static List<SettingPages> create() {
		Minecraft minecraft = Minecraft.getInstance();
		Options options = minecraft.options;
		Set<OptionInstance<?>> used = Collections.newSetFromMap(new IdentityHashMap<>());
		List<SettingPages> pages = new ArrayList<>();

		// Tutto cio' che e' una distanza sta insieme
		List<Setting> distances = new ArrayList<>();
		add(distances, used, options.renderDistance(), "view_distance");
		add(distances, used, options.simulationDistance(), "simulation_distance");
		if (ShaderEngine.ENABLED) {
			OptionInstance<Integer> shadows = IrisVideoSettings.RENDER_DISTANCE;
			used.add(shadows);
			distances.add(Setting.of(shadows, Component.empty(), IrisVideoSettings::isShadowDistanceSliderEnabled));
		}
		if (FarTerrain.isSupported()) {
			distances.add(new Setting.Whole(FarOptions.DISTANCE, () -> FarOptions.TOOLTIP, 0, FarOptions.LAST_STEP, FarOptions::distanceText, FarOptions::getStep, FarOptions::setStep, () -> true));
			distances.add(new Setting.Whole(FarOptions.DETAIL, () -> FarOptions.TOOLTIP, 0, FarTerrain.MAX_DETAIL, value -> Component.literal(FarOptions.detailPercent(value) + "%"), FarTerrain::getDetail, FarTerrain::setDetail, () -> true));
			distances.add(new Setting.Toggle(FarOptions.FACE_COLORS, () -> FarOptions.FACE_COLORS_TOOLTIP, FarTerrain::faceColors, FarTerrain::setFaceColors));
		}

		List<Setting> window = new ArrayList<>();
		add(window, used, options.gamma(), "brightness");
		add(window, used, options.guiScale(), "gui_scale");
		add(window, used, options.fullscreen(), "fullscreen");
		window.add(resolution(minecraft.getWindow()));
		add(window, used, options.enableVsync(), "v_sync");
		add(window, used, options.framerateLimit(), "fps_limit");
		window.add(new Setting.Whole(RenderScale.NAME, () -> RenderScale.TOOLTIP, RenderScale.LOWEST / RenderScale.STEP, 100 / RenderScale.STEP, value -> Component.literal(value * RenderScale.STEP + "%"),
				() -> RenderScale.getPercent() / RenderScale.STEP, value -> RenderScale.setPercent(value * RenderScale.STEP), () -> true));
		window.add(Setting.Choice.of(PowerSaver.NAME, () -> PowerSaver.TOOLTIP, List.of(PowerSaver.Mode.values()), PowerSaver.Mode::text, PowerSaver::getMode, PowerSaver::setMode));

		List<Setting> play = new ArrayList<>();
		add(play, used, options.bobView(), "view_bobbing");
		add(play, used, options.attackIndicator(), "attack_indicator");
		add(play, used, options.showAutosaveIndicator(), "autosave_indicator");
		if (ExtraSwitches.ENABLED) play.addAll(extras(Extra.TOASTS, Extra.SHOW_FPS, Extra.SHOW_COORDINATES));
		pages.add(new SettingPages(Component.translatable("stat.generalButton"), List.of(distances, window, play)));

		List<Setting> quality = new ArrayList<>(), looks = new ArrayList<>(), others = new ArrayList<>();
		add(quality, used, options.graphicsMode(), "graphics_quality");
		if (Leaves.supported) quality.add(Setting.Choice.of(Leaves.NAME, () -> Leaves.TOOLTIP, List.of(Leaves.Mode.values()), Leaves.Mode::text, Leaves::getMode, Leaves::setMode));
		add(quality, used, options.cloudStatus(), "clouds_quality");
		add(quality, used, options.particles(), "particle_quality");
		add(quality, used, options.ambientOcclusion(), "smooth_lighting");
		add(quality, used, options.biomeBlendRadius(), "biome_blend");
		add(looks, used, options.entityDistanceScaling(), "entity_distance");
		add(looks, used, options.entityShadows(), "entity_shadows");
		add(looks, used, options.mipmapLevels(), "mipmap_levels");
		// Il resto del menu di Minecraft, comprese le voci aggiunte da altre mod
		for (OptionInstance<?> option : VideoSettingsAccessor.magnesium$options(options)) {
			if (used.add(option) && !FarOptions.isOurs(option)) add(others, used, option, null);
		}
		pages.add(new SettingPages(Component.translatable("options.graphics"), List.of(quality, looks, others)));

		if (!ExtraSwitches.ENABLED) return pages;
		pages.add(new SettingPages(Component.translatable("magnesium.options.details"), List.of(
				extras(Extra.SKY, Extra.STARS, Extra.SUN_MOON, Extra.WEATHER, Extra.FOG),
				extras(Extra.BEACON_BEAM, Extra.ENCHANTING_TABLE, Extra.ITEM_FRAMES, Extra.ARMOR_STANDS, Extra.PAINTINGS, Extra.NAME_TAGS))));
		pages.add(new SettingPages(Component.translatable("magnesium.options.animations"), List.of(
				extras(Extra.WATER, Extra.LAVA, Extra.FIRE, Extra.PORTAL, Extra.BLOCK_ANIMATIONS))));
		pages.add(new SettingPages(Component.translatable("options.particles"), List.of(
				extras(Extra.PARTICLES), extras(Extra.BLOCK_PARTICLES, Extra.RAIN_SPLASH))));
		return pages;
	}

	private static void add(List<Setting> group, Set<OptionInstance<?>> used, OptionInstance<?> option, String tooltip) {
		used.add(option);
		Setting setting = Setting.of(option, tooltip == null ? Component.empty() : text(tooltip));
		if (setting != null) group.add(setting);
	}

	private static Setting resolution(Window window) {
		Monitor monitor = window.findBestMonitor();
		Component name = Component.translatable("options.fullscreen.resolution");
		return new Setting.Whole(name, Component::empty, -1, monitor == null ? -1 : monitor.getModeCount() - 1,
				value -> monitor == null ? Component.translatable("options.fullscreen.unavailable") : value < 0 ? Component.translatable("options.fullscreen.current") : Component.literal(monitor.getMode(value).toString()),
				() -> monitor == null ? -1 : window.getPreferredFullscreenVideoMode().map(monitor::getVideoModeIndex).orElse(-1),
				value -> window.setPreferredFullscreenVideoMode(value < 0 || monitor == null ? Optional.empty() : Optional.of(monitor.getMode(value))), () -> monitor != null);
	}
}
