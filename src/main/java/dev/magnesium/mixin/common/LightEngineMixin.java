package dev.magnesium.mixin.common;

import dev.magnesium.common.LightData;
import net.minecraft.world.level.chunk.DataLayer;
import net.minecraft.world.level.lighting.LevelLightEngine;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(LevelLightEngine.class)
public abstract class LightEngineMixin {
	@ModifyVariable(method = "queueSectionData", at = @At("HEAD"), argsOnly = true)
	private DataLayer magnesium$compact(DataLayer layer) {
		return LightData.compactFull(layer);
	}
}
