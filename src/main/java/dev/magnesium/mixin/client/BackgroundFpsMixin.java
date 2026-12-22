package dev.magnesium.mixin.client;

import com.mojang.blaze3d.platform.Window;
import dev.magnesium.MagnesiumConfig;
import net.minecraft.client.Minecraft;
import org.lwjgl.glfw.GLFW;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Rallenta solo il disegno: il gioco continua a 20 tick al secondo. */
@Mixin(Minecraft.class)
public abstract class BackgroundFpsMixin {
	@Unique
	private static final int MAGNESIUM$UNFOCUSED = MagnesiumConfig.getInt("background_fps_unfocused", 5);
	@Unique
	private static final int MAGNESIUM$MINIMIZED = MagnesiumConfig.getInt("background_fps_minimized", 5);

	@Shadow
	@Final
	private Window window;

	@Shadow
	public abstract boolean isWindowActive();

	@Inject(method = "getFramerateLimit", at = @At("RETURN"), cancellable = true)
	private void magnesium$limit(CallbackInfoReturnable<Integer> cir) {
		if (isWindowActive()) return;
		boolean minimized = GLFW.glfwGetWindowAttrib(window.getWindow(), GLFW.GLFW_ICONIFIED) == GLFW.GLFW_TRUE;
		int limit = minimized ? MAGNESIUM$MINIMIZED : MAGNESIUM$UNFOCUSED;
		if (limit < cir.getReturnValueI()) cir.setReturnValue(limit);
	}
}
