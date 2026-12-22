package dev.magnesium.shaders.batching.impl.ordering;

import dev.magnesium.shaders.batching.impl.TransparencyType;
import net.minecraft.client.renderer.RenderType;

import java.util.List;

public interface RenderOrderManager {
	void begin(RenderType type);

	void startGroup();

	boolean maybeStartGroup();

	void endGroup();

	void reset();

	void resetType(TransparencyType type);

	List<RenderType> getRenderOrder();
}
