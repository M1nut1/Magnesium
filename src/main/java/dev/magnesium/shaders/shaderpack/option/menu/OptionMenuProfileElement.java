package dev.magnesium.shaders.shaderpack.option.menu;

import dev.magnesium.shaders.Iris;
import dev.magnesium.shaders.shaderpack.option.OptionSet;
import dev.magnesium.shaders.shaderpack.option.ProfileSet;
import dev.magnesium.shaders.shaderpack.option.values.MutableOptionValues;
import dev.magnesium.shaders.shaderpack.option.values.OptionValues;

public class OptionMenuProfileElement extends OptionMenuElement {
	public final ProfileSet profiles;
	public final OptionSet options;

	private final OptionValues packAppliedValues;

	public OptionMenuProfileElement(ProfileSet profiles, OptionSet options, OptionValues packAppliedValues) {
		this.profiles = profiles;
		this.options = options;
		this.packAppliedValues = packAppliedValues;
	}

	/**
	 * @return an {@link OptionValues} that also contains values currently
	 * pending application.
	 */
	public OptionValues getPendingOptionValues() {
		MutableOptionValues values = packAppliedValues.mutableCopy();
		values.addAll(Iris.getShaderPackOptionQueue());

		return values;
	}
}
