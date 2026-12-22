package dev.magnesium.client;

import dev.magnesium.MagnesiumConfig;
import dev.magnesium.client.leaves.Leaves;
import dev.magnesium.client.lod.FarTerrain;
import dev.magnesium.shaders.Iris;
import dev.magnesium.startup.ShaderEngine;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraftforge.fml.loading.FMLPaths;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * L'ultima prova di /magnesium bench, con il posto e le impostazioni: due prove si possono confrontare solo se sono
 * uguali. Basta un'opzione del pacchetto di shader, come la distanza delle ombre, per cambiare tutto.
 */
final class BenchHistory {
	record Previous(String date, long fps, List<String> differences) {
	}

	private BenchHistory() {
	}

	/** Da chiamare quando la prova parte: dopo il giocatore puo' muoversi. */
	static Map<String, String> conditions() {
		Minecraft minecraft = Minecraft.getInstance();
		LocalPlayer player = minecraft.player;
		Map<String, String> all = new TreeMap<>();
		all.put("place", minecraft.level.dimension().location() + " " + Math.round(player.getX() / 8) * 8 + " " + Math.round(player.getY() / 8) * 8 + " " + Math.round(player.getZ() / 8) * 8);
		all.put("direction", Math.round(Mth.wrapDegrees(player.getYRot()) / 15) * 15 + " " + Math.round(player.getXRot() / 15) * 15);
		all.put("window", minecraft.getWindow().getWidth() + "x" + minecraft.getWindow().getHeight());
		all.put("chunks", String.valueOf(minecraft.options.getEffectiveRenderDistance()));
		all.put("graphics", minecraft.options.graphicsMode().get() + ", clouds " + minecraft.options.getCloudsType());
		all.put("leaves", Leaves.getMode().name());
		all.put("distant terrain", FarTerrain.getDistance() == 0 ? "off" : FarTerrain.getDistance() + ", detail " + FarTerrain.getDetail());
		all.put("resource packs", String.join(" + ", minecraft.options.resourcePacks));
		all.put("shaders", "off");
		if (ShaderEngine.ENABLED && ShaderPacks.active()) {
			String pack = Iris.getCurrentPackName();
			all.put("shaders", pack);
			try {
				for (String line : Files.readAllLines(Iris.getShaderpacksDirectory().resolve(pack + ".txt"), StandardCharsets.UTF_8)) {
					int equals = line.indexOf('=');
					if (!line.startsWith("#") && equals > 0) all.put("shader option " + line.substring(0, equals), line.substring(equals + 1));
				}
			} catch (IOException | RuntimeException e) {
				// Nessuna opzione cambiata: il file non c'e'
			}
		}
		return all;
	}

	/** Salva questa prova e dice com'era andata quella di prima; null se e' la prima. */
	static Previous save(Map<String, String> now, long fps) {
		Path file = FMLPaths.GAMEDIR.get().resolve(".magnesium").resolve("bench.txt");
		Previous previous = null;
		try {
			if (Files.exists(file)) {
				Map<String, String> old = new TreeMap<>();
				for (String line : Files.readAllLines(file, StandardCharsets.UTF_8)) {
					int tab = line.indexOf('\t');
					if (tab > 0) old.put(line.substring(0, tab), line.substring(tab + 1));
				}
				String date = old.remove("*date"), result = old.remove("*fps");
				List<String> differences = new ArrayList<>();
				Map<String, String> keys = new TreeMap<>(old);
				keys.putAll(now);
				for (String key : keys.keySet()) {
					String before = old.getOrDefault(key, "default"), after = now.getOrDefault(key, "default");
					if (!before.equals(after)) differences.add(key + ": " + before + " -> " + after);
				}
				if (date != null && result != null) previous = new Previous(date, Long.parseLong(result), differences);
			}
			StringBuilder out = new StringBuilder("*date\t" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("dd/MM HH:mm")) + "\n*fps\t" + fps + "\n");
			now.forEach((key, value) -> out.append(key).append('\t').append(value).append('\n'));
			Files.createDirectories(file.getParent());
			Files.writeString(file, out, StandardCharsets.UTF_8);
		} catch (IOException | RuntimeException e) {
			MagnesiumConfig.LOGGER.warn("Could not compare with the previous test", e);
		}
		return previous;
	}
}
