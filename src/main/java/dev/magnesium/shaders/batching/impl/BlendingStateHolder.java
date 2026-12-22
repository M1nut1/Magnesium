package dev.magnesium.shaders.batching.impl;

public interface BlendingStateHolder {
	TransparencyType getTransparencyType();

	void setTransparencyType(TransparencyType transparencyType);
}
