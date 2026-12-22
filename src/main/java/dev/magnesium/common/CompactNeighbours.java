package dev.magnesium.common;

import com.google.common.collect.ForwardingTable;
import com.google.common.collect.HashBasedTable;
import com.google.common.collect.Table;
import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;
import net.minecraft.world.level.block.state.StateHolder;
import net.minecraft.world.level.block.state.properties.Property;

import java.lang.ref.WeakReference;
import java.util.Collection;
import java.util.Map;

/**
 * In vanilla ogni stato di un blocco possiede una tabella con tutti gli stati raggiungibili. Qui tutti gli
 * stati di un blocco condividono un solo array ordinato e ciascuno ricorda soltanto la propria posizione.
 */
public final class CompactNeighbours<S> extends ForwardingTable<Property<?>, Comparable<?>, S> {

	private static final class Layout {
		final WeakReference<Map<?, ?>> source;
		final Property<?>[] properties;
		final Object2IntOpenHashMap<Comparable<?>>[] valueIndices;
		final int[] strides;
		final Object[] states;

		@SuppressWarnings("unchecked")
		Layout(Map<Map<Property<?>, Comparable<?>>, ?> all, Collection<Property<?>> keys) {
			source = new WeakReference<>(all);
			properties = keys.toArray(new Property<?>[0]);
			valueIndices = new Object2IntOpenHashMap[properties.length];
			strides = new int[properties.length];
			int total = 1;
			for (int i = 0; i < properties.length; i++) {
				var indices = new Object2IntOpenHashMap<Comparable<?>>();
				indices.defaultReturnValue(-1);
				for (Comparable<?> value : properties[i].getPossibleValues()) indices.putIfAbsent(value, indices.size());
				indices.trim();
				valueIndices[i] = indices;
				strides[i] = total;
				total = Math.multiplyExact(total, indices.size());
			}
			states = new Object[total];
			all.forEach((values, state) -> states[indexOf(values)] = state);
		}

		int indexOf(Map<Property<?>, Comparable<?>> values) {
			int index = 0;
			for (int i = 0; i < properties.length; i++) {
				index += valueIndices[i].getInt(values.get(properties[i])) * strides[i];
			}
			return index;
		}
	}

	private static final ThreadLocal<Layout> LAST = new ThreadLocal<>();

	private final Layout layout;
	private final int index;

	private CompactNeighbours(Layout layout, int index) {
		this.layout = layout;
		this.index = index;
	}

	/** Chiamata una volta per stato; tutti gli stati dello stesso blocco passano la stessa mappa, di seguito. */
	public static <S> Table<Property<?>, Comparable<?>, S> create(StateHolder<?, S> state, Map<Map<Property<?>, Comparable<?>>, S> all) {
		Layout layout = LAST.get();
		if (layout == null || layout.source.get() != all) {
			layout = new Layout(all, state.getValues().keySet());
			LAST.set(layout);
		}
		return new CompactNeighbours<>(layout, layout.indexOf(state.getValues()));
	}

	@Override
	@SuppressWarnings("unchecked")
	public S get(Object property, Object value) {
		Property<?>[] properties = layout.properties;
		for (int i = 0; i < properties.length; i++) {
			if (properties[i] == property || properties[i].equals(property)) {
				int target = layout.valueIndices[i].getInt(value);
				if (target < 0) return null;
				int stride = layout.strides[i];
				int current = index / stride % layout.valueIndices[i].size();
				return target == current ? null : (S) layout.states[index + (target - current) * stride];
			}
		}
		return null;
	}

	/** Solo per le mod che scorrono la tabella: ricostruisce quella completa al momento. */
	@Override
	protected Table<Property<?>, Comparable<?>, S> delegate() {
		Table<Property<?>, Comparable<?>, S> table = HashBasedTable.create();
		for (int i = 0; i < layout.properties.length; i++) {
			for (Comparable<?> value : layout.valueIndices[i].keySet()) {
				S state = get(layout.properties[i], value);
				if (state != null) table.put(layout.properties[i], value, state);
			}
		}
		return table;
	}
}
