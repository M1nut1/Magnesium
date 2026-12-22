package dev.magnesium.mixin.server.tick;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.magnesium.common.ChangedChunk;
import dev.magnesium.common.ServerToggles;
import net.minecraft.server.level.ChunkHolder;
import net.minecraft.server.level.ChunkMap;
import net.minecraft.server.level.DistanceManager;
import net.minecraft.server.level.ServerChunkCache;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ServerChunkCache.class)
public abstract class ServerChunkCacheMixin {
	@Shadow
	@Final
	public ChunkMap chunkMap;
	@Shadow
	@Final
	private DistanceManager distanceManager;

	@ModifyExpressionValue(method = "tickChunks", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ChunkMap;getChunks()Ljava/lang/Iterable;"))
	private Iterable<ChunkHolder> magnesium$onlyUseful(Iterable<ChunkHolder> all) {
		if (!ServerToggles.enabled) return all;
		return ((ChangedChunk.Collector) chunkMap).magnesium$chunksToTick(all, ((DistanceManagerAccessor) distanceManager).magnesium$getForcedTickets().keySet());
	}
}
