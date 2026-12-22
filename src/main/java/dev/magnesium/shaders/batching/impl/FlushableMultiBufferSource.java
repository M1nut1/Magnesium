package dev.magnesium.shaders.batching.impl;

public interface FlushableMultiBufferSource {
	void flushNonTranslucentContent();

	void flushTranslucentContent();
}
