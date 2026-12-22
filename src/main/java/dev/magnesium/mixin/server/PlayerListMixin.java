package dev.magnesium.mixin.server;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.mojang.authlib.GameProfile;
import dev.magnesium.common.LoginSpawn;
import net.minecraft.core.UUIDUtil;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.PlayerList;
import net.minecraft.world.level.storage.LevelResource;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.nio.file.Files;

/**
 * A chi entra vanilla cerca un posto libero vicino allo spawn, caricando o generando chunk mentre tutto aspetta;
 * subito dopo lo sposta dove aveva lasciato il gioco. Se quella posizione c'e', la ricerca non serve.
 */
@Mixin(PlayerList.class)
public abstract class PlayerListMixin {
	@Shadow
	@Final
	private MinecraftServer server;

	@Inject(method = "getPlayerForLogin", at = @At("HEAD"))
	private void magnesium$saved(GameProfile profile, CallbackInfoReturnable<ServerPlayer> cir) {
		LoginSpawn.skipped = false;
		CompoundTag owner = server.getWorldData().getLoadedPlayerTag();
		LoginSpawn.saved = server.isSingleplayerOwner(profile) && owner != null ? owner.contains("Pos")
				: Files.isRegularFile(server.getWorldPath(LevelResource.PLAYER_DATA_DIR).resolve(UUIDUtil.getOrCreatePlayerUUID(profile) + ".dat"));
	}

	@Inject(method = "getPlayerForLogin", at = @At("RETURN"))
	private void magnesium$done(CallbackInfoReturnable<ServerPlayer> cir) {
		LoginSpawn.saved = false;
	}

	/** Se i dati salvati erano illeggibili si fa la ricerca adesso. */
	@ModifyExpressionValue(method = "placeNewPlayer", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/players/PlayerList;load(Lnet/minecraft/server/level/ServerPlayer;)Lnet/minecraft/nbt/CompoundTag;"))
	private CompoundTag magnesium$unreadable(CompoundTag data, Connection connection, ServerPlayer player) {
		if (LoginSpawn.skipped && data == null) ((ServerPlayerInvoker) player).magnesium$fudgeSpawnLocation(server.overworld());
		LoginSpawn.skipped = false;
		return data;
	}
}
