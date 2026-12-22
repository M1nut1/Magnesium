package dev.magnesium.mixin.client;

import dev.magnesium.client.BiomeTintCache;
import it.unimi.dsi.fastutil.objects.Object2ObjectArrayMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.color.block.BlockTintCache;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.ColorResolver;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ClientLevel.class)
public abstract class ClientLevelMixin {
	@Shadow
	@Final
	private Object2ObjectArrayMap<ColorResolver, BlockTintCache> tintCaches;

	@Unique
	private final BiomeTintCache magnesium$tints = new BiomeTintCache();

	@Inject(method = "calculateBlockTint", at = @At("HEAD"), cancellable = true)
	private void magnesium$blend(BlockPos pos, ColorResolver resolver, CallbackInfoReturnable<Integer> cir) {
		int radius = Minecraft.getInstance().options.biomeBlendRadius().get();
		// Solo i resolver che il gioco mette gia' in cache: gli altri potrebbero cambiare colore nel tempo
		if (radius > 0 && tintCaches.containsKey(resolver)) {
			cir.setReturnValue(magnesium$tints.blend((Level) (Object) this, pos, resolver, radius));
		}
	}

	// In testa: la cache va svuotata prima che lo siano quelle di vanilla, che si riempiono da qui
	@Inject(method = "onChunkLoaded", at = @At("HEAD"))
	private void magnesium$chunkLoaded(ChunkPos pos, CallbackInfo ci) {
		magnesium$tints.invalidateAround(pos.x, pos.z);
	}

	@Inject(method = "clearTintCaches", at = @At("HEAD"))
	private void magnesium$clear(CallbackInfo ci) {
		magnesium$tints.clear();
	}
}
