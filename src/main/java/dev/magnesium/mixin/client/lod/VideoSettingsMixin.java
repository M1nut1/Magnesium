package dev.magnesium.mixin.client.lod;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.magnesium.client.lod.FarOptions;
import dev.magnesium.client.lod.FarTerrain;
import dev.magnesium.shaders.gui.option.IrisVideoSettings;
import dev.magnesium.startup.ShaderEngine;
import net.minecraft.client.OptionInstance;
import net.minecraft.client.gui.screens.VideoSettingsScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(VideoSettingsScreen.class)
public abstract class VideoSettingsMixin {
	@ModifyReturnValue(method = "options", at = @At("RETURN"))
	private static OptionInstance<?>[] magnesium$add(OptionInstance<?>[] options) {
		return FarOptions.arrange(options, FarTerrain.isSupported(), ShaderEngine.ENABLED ? IrisVideoSettings.RENDER_DISTANCE : null);
	}
}
