package dev.magnesium.mixin.common.load;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.magnesium.common.Strongholds;
import net.minecraft.core.Holder;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.placement.ConcentricRingsStructurePlacement;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.CompletableFuture;

@Mixin(ChunkGeneratorStructureState.class)
public abstract class StructureStateMixin {
	@Shadow
	@Final
	private RandomState randomState;
	@Shadow
	@Final
	private BiomeSource biomeSource;
	@Shadow
	@Final
	private long concentricRingsSeed;

	@WrapMethod(method = "generateRingPositions")
	private CompletableFuture<List<ChunkPos>> magnesium$remember(Holder<StructureSet> set, ConcentricRingsStructurePlacement placement, Operation<CompletableFuture<List<ChunkPos>>> original) {
		if (placement.count() == 0) return original.call(set, placement);
		Path file = Strongholds.file(placement, biomeSource, randomState.sampler(), concentricRingsSeed);
		List<ChunkPos> known = Strongholds.read(file, placement.count());
		if (known != null) return CompletableFuture.completedFuture(known);
		return original.call(set, placement).thenApply(positions -> {
			Strongholds.write(file, positions);
			return positions;
		});
	}
}
