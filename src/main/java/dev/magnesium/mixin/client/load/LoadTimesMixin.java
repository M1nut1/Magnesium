package dev.magnesium.mixin.client.load;

import dev.magnesium.client.LoadTimes;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.concurrent.CompletableFuture;

@Mixin(Minecraft.class)
public abstract class LoadTimesMixin {
	@Inject(method = "reloadResourcePacks()Ljava/util/concurrent/CompletableFuture;", at = @At("RETURN"))
	private void magnesium$reload(CallbackInfoReturnable<CompletableFuture<Void>> cir) {
		LoadTimes.reloading(cir.getReturnValue());
	}
}
