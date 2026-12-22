package dev.magnesium.mixin.common.load;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import it.unimi.dsi.fastutil.ints.Int2IntOpenHashMap;
import net.minecraft.util.BitStorage;
import net.minecraft.world.level.chunk.PalettedContainer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.function.IntConsumer;
import java.util.function.IntUnaryOperator;

/** Salvando un chunk vanilla cerca in una mappa il blocco di ogni posizione; basta cercarlo una volta per tipo. */
@Mixin(PalettedContainer.class)
public abstract class PalettedContainerMixin {
	@WrapOperation(method = "pack", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/chunk/PalettedContainer;swapPalette([ILjava/util/function/IntUnaryOperator;)V"))
	private void magnesium$remember(int[] ids, IntUnaryOperator palette, Operation<Void> original) {
		int most = 0;
		for (int id : ids) most |= id;
		// Con tantissimi tipi diversi la tabella costerebbe piu' di quanto fa risparmiare
		if (most >= 1 << 10 || most < 0) {
			original.call(ids, palette);
			return;
		}
		int[] known = new int[most + 1];
		for (int i = 0; i < ids.length; i++) {
			int id = ids[i], value = known[id];
			// Nello stesso ordine di vanilla: la palette salvata e' identica
			if (value == 0) known[id] = value = palette.applyAsInt(id) + 1;
			ids[i] = value - 1;
		}
	}

	/** Contando i blocchi di una sezione vanilla passa 4096 volte da una mappa; con pochi tipi basta una tabella. */
	@WrapOperation(method = "count", at = @At(value = "INVOKE", target = "Lnet/minecraft/util/BitStorage;getAll(Ljava/util/function/IntConsumer;)V"))
	private void magnesium$count(BitStorage storage, IntConsumer addOne, Operation<Void> original, @Local Int2IntOpenHashMap counts) {
		int bits = storage.getBits();
		if (bits == 0 || bits > 10) {
			original.call(storage, addOne);
			return;
		}
		int[] table = new int[1 << bits];
		storage.getAll(id -> table[id]++);
		for (int id = 0; id < table.length; id++) if (table[id] != 0) counts.addTo(id, table[id]);
	}
}
