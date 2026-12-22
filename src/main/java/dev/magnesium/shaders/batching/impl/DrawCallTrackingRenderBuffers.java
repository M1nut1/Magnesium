package dev.magnesium.shaders.batching.impl;

public interface DrawCallTrackingRenderBuffers {
	int getDrawCalls();

	int getRenderTypes();

	void resetDrawCounts();
}
