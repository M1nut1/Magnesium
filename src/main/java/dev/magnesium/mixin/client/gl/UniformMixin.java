package dev.magnesium.mixin.client.gl;

import com.mojang.blaze3d.shaders.Uniform;
import dev.magnesium.client.Toggles;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.nio.FloatBuffer;
import java.nio.IntBuffer;

/**
 * Vanilla avrebbe un controllo "non e' cambiato niente", ma il suo corpo e' vuoto e rimanda tutto a ogni disegno.
 * I valori restano memorizzati nello shader, quindi basta mandare quelli davvero diversi.
 */
@Mixin(Uniform.class)
public abstract class UniformMixin {
	@Shadow
	@Final
	private int count;
	@Shadow
	@Final
	private IntBuffer intValues;
	@Shadow
	@Final
	private FloatBuffer floatValues;
	@Shadow
	private boolean dirty;

	@Unique
	private int[] magnesium$sent;

	@Inject(method = "upload", at = @At("HEAD"), cancellable = true)
	private void magnesium$skipUnchanged(CallbackInfo ci) {
		boolean changed = magnesium$sent == null;
		if (changed) magnesium$sent = new int[count];
		for (int i = 0; i < count; i++) {
			int bits = intValues != null ? intValues.get(i) : Float.floatToRawIntBits(floatValues.get(i));
			if (magnesium$sent[i] != bits) {
				magnesium$sent[i] = bits;
				changed = true;
			}
		}
		if (!changed && Toggles.plain()) {
			dirty = false;
			ci.cancel();
		}
	}
}
