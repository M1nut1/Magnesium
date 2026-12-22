package dev.magnesium.mixin.client;

import dev.magnesium.client.terrain.TerrainArena;
import net.minecraft.client.renderer.ViewArea;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A 12 chunk vanilla crea qui 225.000 oggetti nel driver, quasi tutti per sezioni vuote. */
@Mixin(ViewArea.class)
public abstract class ViewAreaMixin {
	@Inject(method = "createChunks", at = @At("HEAD"))
	private void magnesium$begin(CallbackInfo ci) {
		TerrainArena.creatingSections = true;
	}

	@Inject(method = "createChunks", at = @At("RETURN"))
	private void magnesium$end(CallbackInfo ci) {
		TerrainArena.creatingSections = false;
	}
}
