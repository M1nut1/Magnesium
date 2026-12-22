package dev.magnesium.common;

import com.mojang.datafixers.util.Pair;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.DynamicOps;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.block.state.BlockState;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Nei file dei chunk ogni sezione elenca i suoi blocchi per nome e proprieta', e vanilla li decodifica da capo
 * ogni volta. I tipi diversi pero' sono poche centinaia: si ricorda la risposta. Gli errori non si ricordano.
 */
public final class StateCodec implements Codec<BlockState> {
	private final Codec<BlockState> original;
	private final Map<CompoundTag, BlockState> read = new ConcurrentHashMap<>();
	private final Map<BlockState, Tag> written = new ConcurrentHashMap<>();

	public StateCodec(Codec<BlockState> original) {
		this.original = original;
	}

	@Override
	public <T> DataResult<Pair<BlockState, T>> decode(DynamicOps<T> ops, T input) {
		if (ops != NbtOps.INSTANCE || !(input instanceof CompoundTag tag)) return original.decode(ops, input);
		BlockState known = read.get(tag);
		if (known != null) return DataResult.success(Pair.of(known, input));
		DataResult<Pair<BlockState, T>> result = original.decode(ops, input);
		// La chiave e' una copia: il chunk letto puo' ancora essere modificato da altri
		result.result().ifPresent(pair -> read.put(tag.copy(), pair.getFirst()));
		return result;
	}

	@Override
	@SuppressWarnings("unchecked")
	public <T> DataResult<T> encode(BlockState state, DynamicOps<T> ops, T prefix) {
		if (ops != NbtOps.INSTANCE || prefix != ops.empty()) return original.encode(state, ops, prefix);
		Tag known = written.get(state);
		if (known != null) return DataResult.success((T) known.copy());
		DataResult<T> result = original.encode(state, ops, prefix);
		result.result().ifPresent(tag -> written.put(state, ((Tag) tag).copy()));
		return result;
	}

	@Override
	public String toString() {
		return original.toString();
	}
}
