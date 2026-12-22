package dev.magnesium.shaders.batching.impl;

public interface MemoryTrackingRenderBuffers {
	int getEntityBufferAllocatedSize();

	int getMiscBufferAllocatedSize();

	int getMaxBegins();

	void freeAndDeleteBuffers();
}
