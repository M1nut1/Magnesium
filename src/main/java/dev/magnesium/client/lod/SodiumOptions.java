package dev.magnesium.client.lod;

import com.google.common.collect.ImmutableList;
import dev.magnesium.MagnesiumConfig;
import dev.magnesium.client.PowerSaver;
import dev.magnesium.client.RenderScale;
import dev.magnesium.client.leaves.Leaves;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Function;
import java.util.function.IntConsumer;
import java.util.function.IntFunction;
import java.util.function.IntSupplier;

/**
 * Embeddium, Rubidium e Sodium sostituiscono il menu Impostazioni video: qui i cursori si aggiungono anche al loro.
 * Tutto per nome, cosi' Magnesium non ha bisogno di loro ne' per compilare ne' per partire.
 */
public final class SodiumOptions {
	private static final String OPTIONS = "me.jellysquid.mods.sodium.client.gui.options.";

	private SodiumOptions() {
	}

	/** Embeddium ha un evento apposta; gli altri passano da SodiumOptionPagesMixin. */
	public static void register() {
		try {
			Class<?> event = Class.forName("org.embeddedt.embeddium.api.OptionGroupConstructionEvent");
			Object bus = event.getField("BUS").get(null);
			Class<?> handler = Class.forName("org.embeddedt.embeddium.api.eventbus.EventHandlerRegistrar$Handler");
			Object general = Class.forName("org.embeddedt.embeddium.client.gui.options.StandardOptions$Group").getField("RENDERING").get(null);
			Method id = event.getMethod("getId"), options = event.getMethod("getOptions"), matches = general.getClass().getMethod("toString");
			bus.getClass().getMethod("addListener", handler).invoke(bus, single(handler, argument -> {
				try {
					if (matches.invoke(general).equals(String.valueOf(id.invoke(argument)))) {
						// Nello stesso gruppo della distanza di visualizzazione, di quella di simulazione e delle ombre
						@SuppressWarnings("unchecked") List<Object> list = (List<Object>) options.invoke(argument);
						Method name = type("Option").getMethod("getName");
						Component simulation = Component.translatable("options.simulationDistance");
						int at = list.size();
						for (int i = 0; i < list.size(); i++) if (simulation.equals(name.invoke(list.get(i)))) at = i + 1;
						list.addAll(at, options());
					}
				} catch (ReflectiveOperationException e) {
					failed(e);
				}
				return null;
			}));
		} catch (ReflectiveOperationException | LinkageError e) {
			failed(e);
		}
	}

	/** Rubidium e Sodium: la stessa pagina, con il nostro gruppo subito dopo quello della distanza di visualizzazione. */
	public static Object extend(Object page) {
		try {
			List<Object> groups = new ArrayList<>((List<?>) page.getClass().getMethod("getGroups").invoke(page));
			groups.add(Math.min(1, groups.size()), group());
			return page.getClass().getConstructor(Component.class, ImmutableList.class)
					.newInstance(page.getClass().getMethod("getName").invoke(page), ImmutableList.copyOf(groups));
		} catch (ReflectiveOperationException | LinkageError e) {
			failed(e);
			return page;
		}
	}

	private static void failed(Throwable e) {
		MagnesiumConfig.LOGGER.warn("Could not add the distant terrain sliders to this video settings screen", e);
	}

	private static Class<?> type(String name) throws ClassNotFoundException {
		return Class.forName(OPTIONS + name);
	}

	private static Object group() throws ReflectiveOperationException {
		Object builder = type("OptionGroup").getMethod("createBuilder").invoke(null);
		Method add = builder.getClass().getMethod("add", type("Option"));
		for (Object option : options()) add.invoke(builder, option);
		return builder.getClass().getMethod("build").invoke(builder);
	}

	private static List<Object> options() throws ReflectiveOperationException {
		List<Object> options = new ArrayList<>(List.of(
				slider(FarOptions.DISTANCE, FarOptions.TOOLTIP, 0, FarOptions.LAST_STEP, FarOptions::distanceText, FarOptions::getStep, FarOptions::setStep),
				slider(FarOptions.DETAIL, FarOptions.TOOLTIP, 0, FarTerrain.MAX_DETAIL, value -> Component.literal(FarOptions.detailPercent(value) + "%"), FarTerrain::getDetail, FarTerrain::setDetail),
				slider(FarOptions.FACE_COLORS, FarOptions.FACE_COLORS_TOOLTIP, 0, 1, value -> CommonComponents.optionStatus(value == 1), () -> FarTerrain.faceColors() ? 1 : 0, value -> FarTerrain.setFaceColors(value == 1))));
		if (Leaves.supported) {
			Leaves.Mode[] leaves = Leaves.Mode.values();
			options.add(slider(Leaves.NAME, Leaves.TOOLTIP, 0, leaves.length - 1, value -> leaves[value].text(), () -> Leaves.getMode().ordinal(), value -> Leaves.setMode(leaves[value])));
		}
		options.add(slider(RenderScale.NAME, RenderScale.TOOLTIP, RenderScale.LOWEST / RenderScale.STEP, 100 / RenderScale.STEP, value -> Component.literal(value * RenderScale.STEP + "%"),
				() -> RenderScale.getPercent() / RenderScale.STEP, value -> RenderScale.setPercent(value * RenderScale.STEP)));
		PowerSaver.Mode[] modes = PowerSaver.Mode.values();
		options.add(slider(PowerSaver.NAME, PowerSaver.TOOLTIP, 0, modes.length - 1, value -> modes[value].text(), () -> PowerSaver.getMode().ordinal(), value -> PowerSaver.setMode(modes[value])));
		return options;
	}

	private static Object slider(Component name, Component tooltip, int min, int max, IntFunction<Component> text, IntSupplier get, IntConsumer set) throws ReflectiveOperationException {
		Class<?> storageType = type("storage.OptionStorage"), formatterType = type("control.ControlValueFormatter");
		// Il valore si salva gia' da solo quando cambia
		Object storage = Proxy.newProxyInstance(storageType.getClassLoader(), new Class<?>[]{storageType}, (proxy, method, arguments) -> switch (method.getName()) {
			case "getData" -> SodiumOptions.class;
			case "hashCode" -> System.identityHashCode(proxy);
			case "equals" -> proxy == arguments[0];
			case "toString" -> "Magnesium options";
			default -> null;
		});
		Object formatter = single(formatterType, value -> text.apply((Integer) value));
		Constructor<?> control = type("control.SliderControl").getConstructor(type("Option"), int.class, int.class, int.class, formatterType);

		Object builder = type("OptionImpl").getMethod("createBuilder", Class.class, storageType).invoke(null, int.class, storage);
		Class<?> type = builder.getClass();
		type.getMethod("setName", Component.class).invoke(builder, name);
		type.getMethod("setTooltip", Component.class).invoke(builder, tooltip);
		type.getMethod("setControl", Function.class).invoke(builder, (Function<Object, Object>) option -> {
			try {
				return control.newInstance(option, min, max, 1, formatter);
			} catch (ReflectiveOperationException e) {
				throw new IllegalStateException(e);
			}
		});
		type.getMethod("setBinding", BiConsumer.class, Function.class).invoke(builder,
				(BiConsumer<Object, Integer>) (data, value) -> set.accept(value), (Function<Object, Integer>) data -> get.getAsInt());
		return type.getMethod("build").invoke(builder);
	}

	/** Un'interfaccia con un solo metodo da riempire, scritta al volo. */
	private static Object single(Class<?> type, Function<Object, Object> body) {
		return Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[]{type}, (proxy, method, arguments) -> {
			if (method.getDeclaringClass() != Object.class) return body.apply(arguments[0]);
			return switch (method.getName()) {
				case "hashCode" -> System.identityHashCode(proxy);
				case "equals" -> proxy == arguments[0];
				default -> "Magnesium";
			};
		});
	}
}
