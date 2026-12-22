package dev.magnesium.client.lod;

import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.DensityFunctions;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Lo stesso rumore del generatore, che pero' ricorda l'ultima colonna. Continenti, erosione, valli e le curve che ne
 * derivano dipendono solo da x e z: il gioco li segna gia' come tali, ma se ne ricorda solo mentre crea un chunk vero.
 * Senza, ogni altezza provata li rifarebbe da capo, e con le mod che cambiano il mondo sono la parte piu' cara.
 * Un esemplare per thread.
 */
final class ColumnCache implements DensityFunction.Visitor {
	private final Map<DensityFunction, DensityFunction> known = new HashMap<>();

	Climate.Sampler map(Climate.Sampler sampler) {
		return new Climate.Sampler(sampler.temperature().mapAll(this), sampler.humidity().mapAll(this), sampler.continentalness().mapAll(this),
				sampler.erosion().mapAll(this), sampler.depth().mapAll(this), sampler.weirdness().mapAll(this), List.of());
	}

	@Override
	public DensityFunction apply(DensityFunction function) {
		return known.computeIfAbsent(function, ColumnCache::wrap);
	}

	private static DensityFunction wrap(DensityFunction function) {
		if (function instanceof DensityFunctions.HolderHolder holder) return holder.function().value();
		if (!(function instanceof DensityFunctions.MarkerOrMarked marker)) return function;
		Object type = marker.type();
		return switch (type.toString()) {
			case "FlatCache", "Cache2D" -> new Remember(marker.wrapped(), true);
			case "CacheOnce", "CacheAllInCell" -> new Remember(marker.wrapped(), false);
			// Le interpolazioni le fa Rust, fra i punti che chiediamo
			default -> marker.wrapped();
		};
	}

	/** Confronto per identita': e' cosi' che la stessa parte del rumore, usata in piu' punti, resta una sola. */
	private static final class Remember implements DensityFunction {
		private final DensityFunction function;
		private final boolean flat;
		private int x = Integer.MIN_VALUE, y, z;
		private double value;

		Remember(DensityFunction function, boolean flat) {
			this.function = function;
			this.flat = flat;
		}

		@Override
		public double compute(FunctionContext context) {
			int x = context.blockX(), y = flat ? 0 : context.blockY(), z = context.blockZ();
			if (x == this.x && z == this.z && y == this.y) return value;
			double result = function.compute(context);
			this.x = x;
			this.y = y;
			this.z = z;
			return value = result;
		}

		@Override
		public void fillArray(double[] values, ContextProvider provider) {
			provider.fillAllDirectly(values, this);
		}

		@Override
		public DensityFunction mapAll(Visitor visitor) {
			return visitor.apply(this);
		}

		@Override
		public double minValue() {
			return function.minValue();
		}

		@Override
		public double maxValue() {
			return function.maxValue();
		}

		@Override
		public KeyDispatchDataCodec<? extends DensityFunction> codec() {
			throw new UnsupportedOperationException("Only for reading");
		}
	}
}
