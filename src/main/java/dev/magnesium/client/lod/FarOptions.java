package dev.magnesium.client.lod;

import net.minecraft.client.Minecraft;
import net.minecraft.client.OptionInstance;
import net.minecraft.client.Options;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** I due cursori del terreno lontano, uguali nel menu di Minecraft e in quello di Embeddium e simili. */
public final class FarOptions {
	/** In chunk. Oltre i 128 ogni passo costa poco, quindi i passi sono piu' lunghi. */
	private static final int[] STEPS = {0, 16, 32, 48, 64, 80, 96, 112, 128, 192, 256, 384, 512, 768, 1024};

	public static final Component DISTANCE = Component.translatable("magnesium.options.distant_terrain");
	public static final Component DETAIL = Component.translatable("magnesium.options.distant_terrain_detail");
	public static final Component FACE_COLORS = Component.translatable("magnesium.options.distant_terrain_face_colors");
	public static final Component FACE_COLORS_TOOLTIP = Component.translatable("magnesium.options.distant_terrain_face_colors.tooltip");
	public static final Component TOOLTIP = Component.translatable("magnesium.options.distant_terrain.tooltip");
	public static final int LAST_STEP = STEPS.length - 1;

	private FarOptions() {
	}

	/** Le voci che Magnesium stesso mette nel menu di Minecraft. */
	public static boolean isOurs(OptionInstance<?> option) {
		return option == distanceOption || option == detailOption;
	}

	private static OptionInstance<Integer> distanceOption, detailOption;

	/** Come prime voci tutte le distanze, una accanto all'altra. */
	public static OptionInstance<?>[] arrange(OptionInstance<?>[] options, boolean far, OptionInstance<?> shadows) {
		Options all = Minecraft.getInstance().options;
		List<OptionInstance<?>> result = new ArrayList<>(Arrays.asList(options));
		List<OptionInstance<?>> first = new ArrayList<>();
		for (OptionInstance<?> option : new OptionInstance<?>[]{all.renderDistance(), all.simulationDistance()}) if (result.remove(option)) first.add(option);
		if (shadows != null) first.add(shadows);
		if (far) {
			first.add(distanceOption = new OptionInstance<>("magnesium.options.distant_terrain", OptionInstance.cachedConstantTooltip(TOOLTIP),
					(label, value) -> Component.translatable("options.generic_value", label, distanceText(value)),
					new OptionInstance.IntRange(0, LAST_STEP), getStep(), FarOptions::setStep));
			first.add(detailOption = new OptionInstance<>("magnesium.options.distant_terrain_detail", OptionInstance.cachedConstantTooltip(TOOLTIP),
					(label, value) -> Component.translatable("options.percent_value", label, detailPercent(value)),
					new OptionInstance.IntRange(0, FarTerrain.MAX_DETAIL), FarTerrain.getDetail(), FarTerrain::setDetail));
		}
		result.addAll(0, first);
		return result.toArray(OptionInstance[]::new);
	}

	public static int getStep() {
		int step = 0;
		while (step < LAST_STEP && STEPS[step] < FarTerrain.getDistance()) step++;
		return step;
	}

	public static void setStep(int step) {
		FarTerrain.setDistance(STEPS[step]);
	}

	public static Component distanceText(int step) {
		return step == 0 ? CommonComponents.OPTION_OFF : Component.translatable("options.chunks", STEPS[step]);
	}

	public static int detailPercent(int detail) {
		return detail * 100 / FarTerrain.MAX_DETAIL;
	}
}
