package dev.magnesium.mixin.common;

import net.minecraft.CrashReport;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * All'avvio vanilla scrive un finto rapporto di crash, per avere gia' in memoria quello che servirebbe. Dentro ci sono
 * i dati del computer, che Windows puo' impiegare secondi a dare: nessuno deve aspettarli, si preparano per conto loro.
 */
@Mixin(CrashReport.class)
public abstract class CrashPreloadMixin {
	private static boolean magnesium$started;

	@Inject(method = "preload", at = @At("HEAD"), cancellable = true)
	private static void magnesium$inBackground(CallbackInfo ci) {
		if (magnesium$started) return;
		magnesium$started = true;
		ci.cancel();
		Thread thread = new Thread(CrashReport::preload, "Magnesium crash report");
		thread.setDaemon(true);
		thread.setPriority(Thread.MIN_PRIORITY);
		thread.start();
	}
}
