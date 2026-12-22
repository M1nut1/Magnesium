package dev.magnesium.mixin.client;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.Util;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.ForkJoinPool;
import java.util.concurrent.ForkJoinWorkerThread;

/** Chi costruisce i chunk usa tutta la CPU libera, ma cede il passo a chi disegna e al server. */
@Mixin(Util.class)
public abstract class WorkerPriorityMixin {
	@ModifyReturnValue(method = "makeExecutor", at = @At("RETURN"))
	private static ExecutorService magnesium$lowerPriority(ExecutorService executor) {
		if (!(executor instanceof ForkJoinPool pool)) return executor;
		ForkJoinPool.ForkJoinWorkerThreadFactory original = pool.getFactory();
		ExecutorService replacement = new ForkJoinPool(pool.getParallelism(), owner -> {
			ForkJoinWorkerThread thread = original.newThread(owner);
			if (thread != null) thread.setPriority(Thread.NORM_PRIORITY - 1);
			return thread;
		}, pool.getUncaughtExceptionHandler(), pool.getAsyncMode());
		pool.shutdown();
		return replacement;
	}
}
