package dev.magnesium.mixin.client.extras;

import net.minecraft.client.OptionInstance;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.function.Function;

@Mixin(OptionInstance.class)
public interface OptionInstanceAccessor<T> {
	@Accessor("caption")
	Component magnesium$getCaption();

	@Accessor("toString")
	Function<T, Component> magnesium$getToString();

	@Accessor("tooltip")
	OptionInstance.TooltipSupplier<T> magnesium$getTooltip();
}
