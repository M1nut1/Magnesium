package dev.magnesium;

import net.minecraftforge.fml.loading.FMLPaths;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.TreeSet;

/**
 * Legge config/magnesium.properties. Viene caricata prima dei mixin, quindi non puo' usare
 * classi di Minecraft ne' il sistema di config di Forge. Le modifiche richiedono un riavvio.
 */
public final class MagnesiumConfig {
	public static final Logger LOGGER = LogManager.getLogger("Magnesium");

	private static final Map<String, String[]> DEFAULTS = new LinkedHashMap<>();
	private static final Properties VALUES = new Properties();

	static {
		option("distant_terrain", "128", "Simplified terrain beyond the render distance, up to this many chunks (0 = off, also in Video Settings)");
		option("distant_terrain_quality", "2", "Detail of the simplified terrain, 0 to 10: 0 = big blocks right after the real world, 10 = no simplification at all (also in Video Settings)");
		option("distant_terrain_face_colors", "false", "Walls of the simplified terrain take the color of the blocks' sides instead of their top (also in Video Settings)");
		option("shaders", "true", "Shader packs from the shaderpacks folder (off with Oculus, OptiFine or Embeddium)");
		option("video_menu", "true", "Magnesium's own Video Settings screen (off with Embeddium and OptiFine, which have theirs)");
		option("extras", "true", "Switches for sky, weather, animations, particles and more, in Video Settings");
		option("batched_terrain", "true", "Draws terrain with a few large commands instead of thousands of small ones (off with Embeddium)");
		option("return_memory", "true", "Java gives unused memory back to the system sooner");
		option("compact_chunks", "true", "Loaded chunks use less RAM");
		option("entity_features", "true", "Resource pack entity models, random and glowing textures made for OptiFine (Fresh Animations and others)");
		option("shader_cache", "true", "Shader packs are prepared once and saved in .magnesium/shaders, so worlds open sooner");
		option("cave_shadows", "false", "With shaders, also draws the shadows of caves that sunlight cannot reach");
		option("shadow_refresh", "60", "With shaders and more FPS than this, shadows are redrawn this many times a second (0 = every frame)");
		option("fast_startup", "true", "Slow computer details for crash reports are collected in the background");
		option("leaves", "off", "Leaves in front of other leaves: off = all visible, two_ends = only the first and the last of touching leaves, full = like glass, only the outside (also in Video Settings)");
		option("leaves_menu", "true", "The choice above for leaves (off when another mod already hides leaves)");
		option("smart_leaves", "true", "Hides leaf faces deep inside trees, which cannot be seen from outside");
		option("rust", "true", "Uses the small native library written in Rust where it is faster than Java");
		option("native_culling", "true", "Finds which chunk sections are in view with the Rust library");
		option("native_animations", "true", "Fades between the frames of animated textures are computed in Rust; the images are identical");
		option("native_noise", "true", "World generation noise computed in Rust; the worlds are identical");
		option("class_preloading", "true", "From the second launch, loads the game's classes ahead of time on the other CPU cores");
		option("parallel_block_cache", "true", "Opening a world: block shapes are computed on all CPU cores");
		option("remember_strongholds", "true", "Opening a world: stronghold positions are saved instead of searched every time");
		option("fast_login", "true", "Opening a world: no search for a spawn point if the player already has a position");
		option("fast_font_reload", "true", "Faster resource reload: random-letter text is prepared in the background");
		option("fast_chunk_files", "true", "Chunks are read from and written to disk in less time; the files are identical");
		option("short_fades", "true", "Loading screens fade out in a quarter of a second instead of two");
		option("fewer_chunk_ticks", "true", "The server skips far chunks where nothing can happen instead of checking them every tick");
		option("fast_block_entity_ticks", "true", "Chests, furnaces and the like remember their block instead of looking it up every tick");
		option("background_workers", "true", "Chunk building yields the CPU to rendering and to the server");
		option("fewer_driver_calls", "true", "Skips graphics driver calls that change nothing (off with Oculus)");
		option("batched_hud", "true", "Draws hearts, food and armor in one go");
		option("ui_cache", "true", "Redraws the HUD and idle inventories less often than the world (off if another mod draws on them)");
		option("hud_fps", "60", "How often the HUD is redrawn");
		option("idle_screen_fps", "30", "How often an open inventory is redrawn while mouse and keyboard are still");
		option("stable_fps_limit", "true", "Keeps the FPS limit exact instead of a few frames below it");
		option("batched_entities", "true", "Draws entities that share a texture together (off with Oculus, which does its own)");
		option("fast_entity_models", "true", "Builds entity models with 8 corners per cube instead of 24 vertices (off with Embeddium)");
		option("fast_world_join", "true", "Enter the world without waiting for the spawn area, which loads in the background");
		option("fewer_save_scans", "true", "Looks for chunks to save twice a second instead of every tick");
		option("fast_entity_data", "true", "Reads entity data without taking a lock every time");
		option("biome_blend", "true", "Biome blending reuses colours already read (exact same colours, far less work)");
		option("entity_culling", "true", "Skips entities completely hidden behind solid blocks");
		option("block_entity_culling", "true", "Same for chests, signs, machines...");
		option("entity_culling_exclude", "", "Entities and block entities that must never be hidden, comma separated (e.g. create:contraption)");
		option("compact_states", "true", "Compact block state tables: less RAM");
		option("power_saver", "smart", "Less electricity and heat: smart = no more FPS than the monitor can show, 60 in menus, 30 after a minute without touching anything; maximum = never more than 60; off = no limit (also in Video Settings)");
		option("sleep_while_waiting", "true", "When the graphics card is the slow part, the CPU rests while waiting for it instead of running at full speed");
		option("render_scale", "100", "Resolution of the 3D world in percent, 50 to 100; it is then enlarged with sharp edges, while menus stay at full resolution. Lower = much less work for the graphics card, above all with shaders (also in Video Settings)");
		option("background_fps", "true", "Limits FPS while the window is in the background");
		option("background_fps_unfocused", "60", "Maximum FPS while the window is visible but not focused");
		option("background_fps_minimized", "10", "Maximum FPS while the window is minimized");
		load();
	}

	private MagnesiumConfig() {
	}

	private static void option(String key, String value, String comment) {
		DEFAULTS.put(key, new String[]{value, comment});
	}

	private static void load() {
		Path path = FMLPaths.CONFIGDIR.get().resolve("magnesium.properties");
		try {
			if (Files.exists(path)) {
				try (var reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
					VALUES.load(reader);
				}
			}
			// Prima si chiamava shadow_fps, e valeva 75: chi l'aveva cambiato tiene il suo valore
			String old = VALUES.getProperty("shadow_fps");
			if (old != null && !old.trim().equals("75") && !VALUES.containsKey("shadow_refresh")) VALUES.setProperty("shadow_refresh", old);
			if (!VALUES.keySet().containsAll(DEFAULTS.keySet())) write(path);
		} catch (IOException | IllegalArgumentException e) {
			LOGGER.warn("Cannot read or write {}, using defaults", path, e);
		}
	}

	private static void write(Path path) throws IOException {
		StringBuilder out = new StringBuilder("# Magnesium - restart the game after any change\n");
		DEFAULTS.forEach((key, def) -> out.append("\n# ").append(def[1]).append('\n').append(key).append('=').append(get(key)).append('\n'));
		Files.createDirectories(path.getParent());
		Files.writeString(path, out, StandardCharsets.UTF_8);
	}

	public static void set(String key, String value) {
		VALUES.setProperty(key, value);
		try {
			write(FMLPaths.CONFIGDIR.get().resolve("magnesium.properties"));
		} catch (IOException e) {
			LOGGER.warn("Cannot save {}", key, e);
		}
	}

	public static String get(String key) {
		return VALUES.getProperty(key, DEFAULTS.get(key)[0]).trim();
	}

	public static boolean enabled(String key) {
		return Boolean.parseBoolean(get(key));
	}

	public static int getInt(String key, int min) {
		try {
			return Math.max(min, Integer.parseInt(get(key)));
		} catch (NumberFormatException e) {
			return Integer.parseInt(DEFAULTS.get(key)[0]);
		}
	}

	public static Set<String> getSet(String key) {
		Set<String> set = new TreeSet<>();
		for (String part : get(key).split(",")) {
			if (!part.isBlank()) set.add(part.trim());
		}
		return set;
	}
}
