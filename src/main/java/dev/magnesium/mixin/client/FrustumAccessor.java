package dev.magnesium.mixin.client;

import net.minecraft.client.renderer.culling.Frustum;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(Frustum.class)
public interface FrustumAccessor {
	@Accessor("matrix")
	Matrix4f magnesium$getMatrix();

	@Accessor("camX")
	double magnesium$getCamX();

	@Accessor("camY")
	double magnesium$getCamY();

	@Accessor("camZ")
	double magnesium$getCamZ();
}
