package dev.magnesium.mixin.client.extras;

import net.minecraft.client.OptionInstance;
import net.minecraft.client.Options;
import net.minecraft.client.gui.screens.VideoSettingsScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(VideoSettingsScreen.class)
public interface VideoSettingsAccessor {
	@Invoker("options")
	static OptionInstance<?>[] magnesium$options(Options options) {
		throw new AssertionError();
	}
}
