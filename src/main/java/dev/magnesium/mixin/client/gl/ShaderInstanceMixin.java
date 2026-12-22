package dev.magnesium.mixin.client.gl;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.magnesium.client.Toggles;
import it.unimi.dsi.fastutil.ints.Int2IntOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;
import net.minecraft.client.renderer.ShaderInstance;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ShaderInstance.class)
public abstract class ShaderInstanceMixin {
	@Shadow
	private static ShaderInstance lastAppliedShader;
	@Shadow
	private static int lastProgramId;
	@Shadow
	@Final
	private String name;

	@Unique
	private final Object2IntOpenHashMap<String> magnesium$locations = new Object2IntOpenHashMap<>();
	@Unique
	private final Int2IntOpenHashMap magnesium$samplers = new Int2IntOpenHashMap();

	/** La posizione non cambia mai, ma chiederla a ogni disegno puo' costringere il driver a fermarsi. */
	@WrapOperation(method = "apply", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/shaders/Uniform;glGetUniformLocation(ILjava/lang/CharSequence;)I"))
	private int magnesium$location(int program, CharSequence sampler, Operation<Integer> original) {
		String key = sampler.toString();
		if (Toggles.plain() && magnesium$locations.containsKey(key)) return magnesium$locations.getInt(key);
		int location = original.call(program, sampler);
		magnesium$locations.put(key, location);
		return location;
	}

	@WrapOperation(method = "apply", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/shaders/Uniform;uploadInteger(II)V"))
	private void magnesium$sampler(int location, int unit, Operation<Void> original) {
		if (Toggles.plain() && magnesium$samplers.containsKey(location) && magnesium$samplers.get(location) == unit) return;
		original.call(location, unit);
		magnesium$samplers.put(location, unit);
	}

	/**
	 * Vanilla stacca shader e texture dopo ogni disegno, e quello dopo li riattacca. Basta segnare che lo shader
	 * va riattaccato. Quelli che copiano lo schermo restano come sono: li' la texture e' anche la destinazione.
	 */
	@Inject(method = "clear", at = @At("HEAD"), cancellable = true)
	private void magnesium$clear(CallbackInfo ci) {
		if (!Toggles.plain() || name.contains("blit")) return;
		lastProgramId = -1;
		lastAppliedShader = null;
		ci.cancel();
	}
}
