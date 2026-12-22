package dev.magnesium.shaders.batching.impl;

public interface MemoryTrackingBuffer {
	int getAllocatedSize();

	int getUsedSize();

	void freeAndDeleteBuffer();
}
