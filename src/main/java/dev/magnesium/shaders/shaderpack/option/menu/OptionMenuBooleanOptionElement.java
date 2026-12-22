package dev.magnesium.shaders.shaderpack.option.menu;

import dev.magnesium.shaders.shaderpack.option.BooleanOption;
import dev.magnesium.shaders.shaderpack.option.values.OptionValues;
import dev.magnesium.shaders.shaderpack.properties.ShaderProperties;

public class OptionMenuBooleanOptionElement extends OptionMenuOptionElement {
	public final BooleanOption option;

	public OptionMenuBooleanOptionElement(String elementString, OptionMenuContainer container, ShaderProperties shaderProperties, OptionValues values, BooleanOption option) {
		super(elementString, container, shaderProperties, values);
		this.option = option;
	}
}
