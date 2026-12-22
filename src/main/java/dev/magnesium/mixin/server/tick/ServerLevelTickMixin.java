package dev.magnesium.mixin.server.tick;

import dev.magnesium.common.TickRange;
import net.minecraft.server.level.ServerChunkCache;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.ticks.LevelTicks;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerLevel.class)
public abstract class ServerLevelTickMixin {
	@Shadow
	@Final
	private ServerChunkCache chunkSource;
	@Shadow
	@Final
	private LevelTicks<Block> blockTicks;
	@Shadow
	@Final
	private LevelTicks<Fluid> fluidTicks;

	@Inject(method = "<init>", at = @At("RETURN"))
	private void magnesium$range(CallbackInfo ci) {
		ServerLevel level = (ServerLevel) (Object) this;
		TickRange range = (TickRange) ((DistanceManagerAccessor) chunkSource.chunkMap.getDistanceManager()).magnesium$getTickingTracker();
		((TickRange.User) blockTicks).magnesium$setRange(level::shouldTickBlocksAt, range);
		((TickRange.User) fluidTicks).magnesium$setRange(level::shouldTickBlocksAt, range);
	}
}
