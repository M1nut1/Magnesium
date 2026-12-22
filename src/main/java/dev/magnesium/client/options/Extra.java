package dev.magnesium.client.options;

import dev.magnesium.MagnesiumConfig;
import net.minecraft.network.chat.Component;
import net.minecraftforge.fml.loading.FMLPaths;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Properties;

/**
 * Cio' che si puo' spegnere per guadagnare qualcosa o per gusto, come in Sodium Extra (FlashyReese, LGPL-3.0), da cui
 * viene l'elenco. Di base tutto e' come in Minecraft.
 */
public enum Extra {
	WATER("block.minecraft.water", "animate_water"), LAVA("block.minecraft.lava", "animate_lava"), FIRE("block.minecraft.fire", "animate_fire"),
	PORTAL("block.minecraft.nether_portal", "animate_portal"), BLOCK_ANIMATIONS("soundCategory.block", "block_animations"),

	PARTICLES("options.particles", "particles_all"), BLOCK_PARTICLES("soundCategory.block", "block_break"), RAIN_SPLASH("soundCategory.weather", "rain_splash"),

	SKY("magnesium.options.sky", "sky"), STARS("magnesium.options.stars", "stars"), SUN_MOON("magnesium.options.sun_moon", "sun_moon"),
	WEATHER("soundCategory.weather", "rain_snow"), FOG("magnesium.options.fog", null),

	BEACON_BEAM("block.minecraft.beacon", "beacon_beam"), ENCHANTING_TABLE("block.minecraft.enchanting_table", "enchanting_table_book"),
	ITEM_FRAMES("item.minecraft.item_frame", "item_frames"), ARMOR_STANDS("item.minecraft.armor_stand", "armor_stands"),
	PAINTINGS("item.minecraft.painting", "paintings"), NAME_TAGS("item.minecraft.name_tag", "player_name_tag"),

	TOASTS("magnesium.options.toasts", "toasts"), SHOW_FPS("FPS", "show_fps", false), SHOW_COORDINATES("magnesium.options.coordinates", "show_coordinates", false);

	private static final Path FILE = FMLPaths.CONFIGDIR.get().resolve("magnesium-extras.properties");

	public final Component name, tooltip;
	private final boolean initial;
	private boolean on;

	Extra(String name, String tooltip) {
		this(name, tooltip, true);
	}

	Extra(String name, String tooltip, boolean on) {
		this.name = Component.translatable(name);
		this.tooltip = tooltip == null ? Component.empty() : Component.translatable("magnesium.extra." + tooltip);
		this.initial = this.on = on;
	}

	static {
		if (Files.exists(FILE)) {
			Properties saved = new Properties();
			try (var reader = Files.newBufferedReader(FILE)) {
				saved.load(reader);
			} catch (IOException | IllegalArgumentException e) {
				MagnesiumConfig.LOGGER.warn("Cannot read {}", FILE, e);
			}
			for (Extra extra : values()) extra.on = Boolean.parseBoolean(saved.getProperty(extra.key(), String.valueOf(extra.on)));
		}
	}

	private String key() {
		return name().toLowerCase(Locale.ROOT);
	}

	public boolean isOn() {
		return on;
	}

	public boolean isOff() {
		return !on;
	}

	public void set(boolean value) {
		on = value;
	}

	static void save() {
		StringBuilder out = new StringBuilder("# Magnesium - Video Settings, details and animations\n");
		boolean changed = Files.exists(FILE);
		for (Extra extra : values()) {
			changed |= extra.on != extra.initial;
			out.append(extra.key()).append('=').append(extra.on).append('\n');
		}
		if (!changed) return;
		try {
			Files.writeString(FILE, out);
		} catch (IOException e) {
			MagnesiumConfig.LOGGER.warn("Cannot save {}", FILE, e);
		}
	}
}
