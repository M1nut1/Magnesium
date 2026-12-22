package dev.magnesium.mixin.server;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerChunkCache;
import net.minecraft.server.level.TicketType;
import net.minecraft.util.Unit;
import net.minecraft.world.level.ChunkPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Vanilla non fa entrare nessuno finche' non sono pronti i 441 chunk attorno allo spawn, anche se il giocatore
 * e' da un'altra parte. Si caricano lo stesso e restano attivi come sempre, ma mentre si e' gia' dentro.
 */
@Mixin(MinecraftServer.class)
public abstract class MinecraftServerMixin {
	private static final int MAGNESIUM$SPAWN_CHUNKS = 441;

	@ModifyExpressionValue(method = "prepareLevels", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerChunkCache;getTickingGenerated()I"))
	private int magnesium$doNotWait(int generated) {
		return MAGNESIUM$SPAWN_CHUNKS;
	}

	/** Circa 10 secondi. */
	@Unique
	private static final int magnesium$SPAWN_DELAY = 200;
	@Unique
	private Runnable magnesium$loadSpawn;
	@Unique
	private int magnesium$untilSpawn;

	/**
	 * I chunk dello spawn hanno la precedenza su quelli attorno al giocatore, che resta a guardare una schermata
	 * vuota. In giocatore singolo partono appena dopo, quando il terreno davanti a lui e' gia' arrivato.
	 */
	@WrapOperation(method = "prepareLevels", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerChunkCache;addRegionTicket(Lnet/minecraft/server/level/TicketType;Lnet/minecraft/world/level/ChunkPos;ILjava/lang/Object;)V", ordinal = 0))
	private void magnesium$spawnLater(ServerChunkCache chunks, TicketType<Unit> type, ChunkPos pos, int distance, Object value, Operation<Void> original) {
		if (type != TicketType.START || ((MinecraftServer) (Object) this).isDedicatedServer()) {
			original.call(chunks, type, pos, distance, value);
			return;
		}
		magnesium$untilSpawn = magnesium$SPAWN_DELAY;
		// Se intanto qualcuno sposta lo spawn vale quello nuovo
		magnesium$loadSpawn = () -> original.call(chunks, type, new ChunkPos(((MinecraftServer) (Object) this).overworld().getSharedSpawnPos()), distance, value);
	}

	@Inject(method = "tickServer", at = @At("HEAD"))
	private void magnesium$spawnNow(CallbackInfo ci) {
		if (magnesium$loadSpawn != null && --magnesium$untilSpawn <= 0) {
			magnesium$loadSpawn.run();
			magnesium$loadSpawn = null;
		}
	}
}
