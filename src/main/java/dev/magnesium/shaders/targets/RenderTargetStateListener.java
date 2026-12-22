package dev.magnesium.shaders.targets;

public interface RenderTargetStateListener {
	RenderTargetStateListener NOP = bound -> {

	};

	void setIsMainBound(boolean bound);
}
