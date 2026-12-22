package dev.magnesium.shaders.helpers;


import java.util.Objects;

/**
 * An absurdly simple class for storing pairs of strings because Java lacks pair / tuple types.
 */
public record StringPair(String key, String value) {
	public StringPair(String key, String value) {
		this.key = Objects.requireNonNull(key);
		this.value = Objects.requireNonNull(value);
	}

	@Override
	
	public String key() {
		return key;
	}

	@Override
	
	public String value() {
		return value;
	}
}
