package dev.magnesium.shaders.batching.impl;

public interface Groupable {
	void startGroup();

	boolean maybeStartGroup();

	void endGroup();
}
