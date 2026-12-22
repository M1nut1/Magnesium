package dev.magnesium.mixin.client;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.systems.RenderSystem;
import dev.magnesium.client.GpuWait;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = RenderSystem.class, remap = false)
public abstract class GpuWaitMixin {
	@WrapOperation(method = "flipFrame", at = @At(value = "INVOKE", target = "Lorg/lwjgl/glfw/GLFW;glfwSwapBuffers(J)V"))
	private static void magnesium$wait(long window, Operation<Void> original) {
		long start = System.nanoTime();
		original.call(window);
		GpuWait.afterSwap(System.nanoTime() - start);
	}
}
