package dev.magnesium.mixin.client.extras;

import net.minecraft.client.gui.components.AbstractSliderButton;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(AbstractSliderButton.class)
public interface SliderAccessor {
	@Accessor("value")
	double magnesium$getValue();

	@Invoker("setValue")
	void magnesium$setValue(double value);
}
