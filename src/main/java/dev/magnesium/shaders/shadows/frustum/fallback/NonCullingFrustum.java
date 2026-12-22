package dev.magnesium.shaders.shadows.frustum.fallback;

import dev.magnesium.client.terrain.ShadowVolume;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.world.phys.AABB;
import org.joml.Matrix4f;

public class NonCullingFrustum extends Frustum implements ShadowVolume {
	public NonCullingFrustum() {
		super(new Matrix4f(), new Matrix4f());
	}

	// For Immersive Portals
	// NB: The shadow culling in Immersive Portals must be disabled, because when Advanced Shadow Frustum Culling
	//     is not active, we are at a point where we can make no assumptions how the shader pack uses the shadow
	//     pass beyond what it already tells us. So we cannot use any extra fancy culling methods.
	public boolean canDetermineInvisible(double minX, double minY, double minZ, double maxX, double maxY, double maxZ) {
		return false;
	}

	public boolean isVisible(AABB box) {
		return true;
	}

	@Override
	public void magnesium$write(long address) {
		ShadowVolume.write(address, Float.POSITIVE_INFINITY, -1, 0);
	}
}
