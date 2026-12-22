package dev.magnesium.mixin.server;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(ServerPlayer.class)
public interface ServerPlayerInvoker {
	@Invoker("fudgeSpawnLocation")
	void magnesium$fudgeSpawnLocation(ServerLevel level);
}
