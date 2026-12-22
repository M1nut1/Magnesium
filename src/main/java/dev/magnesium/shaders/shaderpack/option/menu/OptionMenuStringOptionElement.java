package dev.magnesium.shaders.shaderpack.option.menu;

import dev.magnesium.shaders.shaderpack.option.StringOption;
import dev.magnesium.shaders.shaderpack.option.values.OptionValues;
import dev.magnesium.shaders.shaderpack.properties.ShaderProperties;

public class OptionMenuStringOptionElement extends OptionMenuOptionElement {
	public final StringOption option;

	public OptionMenuStringOptionElement(String elementString, OptionMenuContainer container, ShaderProperties shaderProperties, OptionValues values, StringOption option) {
		super(elementString, container, shaderProperties, values);
		this.option = option;
	}
}
