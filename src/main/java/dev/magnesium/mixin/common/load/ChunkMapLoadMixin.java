package dev.magnesium.mixin.common.load;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.magnesium.common.SectionDecoder;
import net.minecraft.Util;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ChunkMap;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

import java.util.Optional;
import java.util.concurrent.CompletableFuture;

@Mixin(ChunkMap.class)
public abstract class ChunkMapLoadMixin {
	@Shadow
	@Final
	ServerLevel level;

	@ModifyExpressionValue(method = "scheduleChunkLoad", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ChunkMap;readChunk(Lnet/minecraft/world/level/ChunkPos;)Ljava/util/concurrent/CompletableFuture;"))
	private CompletableFuture<Optional<CompoundTag>> magnesium$decode(CompletableFuture<Optional<CompoundTag>> read) {
		return read.thenApplyAsync(chunk -> {
			chunk.ifPresent(tag -> SectionDecoder.decode(level, tag));
			return chunk;
		}, Util.backgroundExecutor());
	}
}
