package dev.magnesium.mixin.server;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.magnesium.common.LoginSpawn;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ServerPlayer.class)
public abstract class ServerPlayerMixin {
	@WrapOperation(method = "<init>", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerPlayer;fudgeSpawnLocation(Lnet/minecraft/server/level/ServerLevel;)V"))
	private void magnesium$skipSearch(ServerPlayer player, ServerLevel level, Operation<Void> original) {
		if (LoginSpawn.saved) {
			LoginSpawn.saved = false;
			LoginSpawn.skipped = true;
			player.moveTo(level.getSharedSpawnPos(), 0, 0);
		} else original.call(player, level);
	}
}
