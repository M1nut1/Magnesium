package dev.magnesium.client.options;

import dev.magnesium.mixin.client.extras.OptionInstanceAccessor;
import dev.magnesium.mixin.client.extras.SliderAccessor;
import dev.magnesium.mixin.client.extras.TooltipAccessor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.OptionInstance;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.IntConsumer;
import java.util.function.IntFunction;
import java.util.function.IntSupplier;
import java.util.function.Supplier;

/**
 * Una voce del menu. {@link #of} ne ricava una da qualunque opzione di Minecraft, anche aggiunta da un'altra mod:
 * se non e' di un tipo conosciuto si usa il suo stesso pulsante, senza disegnarlo.
 */
public abstract class Setting {
	public final Component name;
	private final Supplier<Component> tooltip;

	private Setting(Component name, Supplier<Component> tooltip) {
		this.name = name;
		this.tooltip = tooltip;
	}

	public Component tooltip() {
		return tooltip.get();
	}

	public boolean isAvailable() {
		return true;
	}

	/** Acceso o spento. */
	public static final class Toggle extends Setting {
		private final BooleanSupplier get;
		private final Consumer<Boolean> set;

		Toggle(Component name, Supplier<Component> tooltip, BooleanSupplier get, Consumer<Boolean> set) {
			super(name, tooltip);
			this.get = get;
			this.set = set;
		}

		Toggle(Extra extra) {
			this(extra.name, () -> extra.tooltip, extra::isOn, extra::set);
		}

		public boolean isOn() {
			return get.getAsBoolean();
		}

		public void flip() {
			set.accept(!isOn());
		}
	}

	/** Un valore fra alcuni: un clic passa al prossimo. */
	public static final class Choice extends Setting {
		private final CycleButton<?> button;

		private Choice(Component name, Supplier<Component> tooltip, CycleButton<?> button) {
			super(name, tooltip);
			this.button = button;
		}

		/** Una voce nostra, fra i valori di un elenco. */
		static <T> Choice of(Component name, Supplier<Component> tooltip, List<T> values, Function<T, Component> text, Supplier<T> get, Consumer<T> set) {
			return new Choice(name, tooltip, CycleButton.builder(text).withValues(values).withInitialValue(get.get())
					.create(0, 0, 150, 20, name, (button, value) -> set.accept(value)));
		}

		public String text() {
			return value(button.getMessage(), name);
		}

		public void next(boolean back) {
			// La rotella cambia valore senza guardare il tasto Maiusc
			button.mouseScrolled(0, 0, back ? 1 : -1);
		}
	}

	/** Un cursore, da 0 a 1. */
	public abstract static class Range extends Setting {
		Range(Component name, Supplier<Component> tooltip) {
			super(name, tooltip);
		}

		public abstract double position();

		/** Il valore da mostrare mentre si trascina, prima che sia applicato. */
		public abstract String text();

		public abstract void move(double position);

		public abstract void step(int direction);

		/** Il mouse ha lasciato il cursore. */
		public void commit() {
		}
	}

	/** Si applica solo quando si lascia il cursore: cambiare la distanza a ogni passo rifarebbe il mondo ogni volta. */
	static final class Whole extends Range {
		private final int min, max;
		private final IntFunction<Component> format;
		private final IntSupplier get;
		private final IntConsumer set;
		private final BooleanSupplier available;
		private int value;
		private boolean moved;

		Whole(Component name, Supplier<Component> tooltip, int min, int max, IntFunction<Component> format, IntSupplier get, IntConsumer set, BooleanSupplier available) {
			super(name, tooltip);
			this.min = min;
			this.max = max;
			this.format = format;
			this.get = get;
			this.set = set;
			this.available = available;
		}

		private int value() {
			return moved ? value : Mth.clamp(get.getAsInt(), min, max);
		}

		@Override
		public boolean isAvailable() {
			return max > min && available.getAsBoolean();
		}

		@Override
		public double position() {
			return max == min ? 0 : (value() - min) / (double) (max - min);
		}

		@Override
		public String text() {
			return Setting.value(format.apply(value()), name);
		}

		@Override
		public void move(double position) {
			value = min + (int) Math.round(Mth.clamp(position, 0, 1) * (max - min));
			moved = true;
		}

		@Override
		public void step(int direction) {
			value = Mth.clamp(value() + direction, min, max);
			moved = true;
			commit();
		}

		@Override
		public void commit() {
			if (moved && value != get.getAsInt()) set.accept(value);
			moved = false;
		}
	}

	private static final class Borrowed extends Range {
		private final AbstractSliderButton slider;

		Borrowed(Component name, Supplier<Component> tooltip, AbstractSliderButton slider) {
			super(name, tooltip);
			this.slider = slider;
		}

		@Override
		public double position() {
			return ((SliderAccessor) slider).magnesium$getValue();
		}

		@Override
		public String text() {
			return value(slider.getMessage(), name);
		}

		@Override
		public void move(double position) {
			((SliderAccessor) slider).magnesium$setValue(position);
		}

		@Override
		public void step(int direction) {
			String before = text();
			double start = position();
			for (int i = 1; i <= 50 && before.equals(text()); i++) move(start + direction * i / 100.0);
		}
	}

	private static Component message(Tooltip tooltip) {
		return tooltip == null ? Component.empty() : ((TooltipAccessor) tooltip).magnesium$getMessage();
	}

	/** Minecraft scrive i cursori come "Nome: valore"; qui il nome e' gia' a sinistra. */
	static String value(Component full, Component name) {
		String text = full.getString(), caption = name.getString();
		if (caption.isEmpty() || !text.startsWith(caption)) return text;
		int at = caption.length();
		while (at < text.length() && " :\uff1a\u00a0\u202f".indexOf(text.charAt(at)) >= 0) at++;
		return at == text.length() ? text : text.substring(at);
	}

	static <T> Setting of(OptionInstance<T> option, Component tooltip) {
		return of(option, tooltip, () -> true);
	}

	@SuppressWarnings("unchecked")
	static <T> Setting of(OptionInstance<T> option, Component extra, BooleanSupplier available) {
		OptionInstanceAccessor<T> access = (OptionInstanceAccessor<T>) (Object) option;
		Component name = access.magnesium$getCaption();
		Supplier<Component> tooltip = () -> {
			Component own = message(access.magnesium$getTooltip().apply(option.get()));
			return own.getString().isEmpty() ? extra : own;
		};
		if (option.get() instanceof Boolean) {
			OptionInstance<Boolean> flag = (OptionInstance<Boolean>) option;
			return new Toggle(name, tooltip, flag::get, flag::set);
		}
		Object values = option.values();
		if (option.get() instanceof Integer) {
			OptionInstance<Integer> number = (OptionInstance<Integer>) option;
			IntFunction<Component> format = value -> ((OptionInstanceAccessor<Integer>) access).magnesium$getToString().apply(value);
			if (values instanceof OptionInstance.IntRange range) return new Whole(name, tooltip, range.minInclusive(), range.maxInclusive(), format, number::get, number::set, available);
			if (values instanceof OptionInstance.ClampingLazyMaxIntRange range) return new Whole(name, tooltip, range.minInclusive(), range.maxInclusive(), format, number::get, number::set, available);
		}
		AbstractWidget widget = option.createButton(Minecraft.getInstance().options, 0, 0, 150);
		if (widget instanceof AbstractSliderButton slider) return new Borrowed(name, tooltip, slider);
		if (widget instanceof CycleButton<?> button) return new Choice(name, tooltip, button);
		return null;
	}
}
