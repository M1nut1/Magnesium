package dev.magnesium.mixin.shaders;

import net.minecraft.client.renderer.ShaderInstance;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Dopo un programma degli shader usato direttamente, vanilla deve sapere che il suo non e' piu' attivo. */
@Mixin(ShaderInstance.class)
public interface ShaderInstanceStateAccessor {
	@Accessor("lastProgramId")
	static void magnesium$setLastProgramId(int id) {
		throw new AssertionError();
	}

	@Accessor("lastAppliedShader")
	static void magnesium$setLastAppliedShader(ShaderInstance shader) {
		throw new AssertionError();
	}
}
