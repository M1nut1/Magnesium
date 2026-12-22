package dev.magnesium.mixin.client;

import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferVertexConsumer;
import com.mojang.blaze3d.vertex.DefaultedVertexConsumer;
import dev.magnesium.client.model.CubeGeometry;
import dev.magnesium.client.model.CubeWriter;
import dev.magnesium.natives.Natives;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.lwjgl.system.MemoryUtil;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

import java.nio.ByteBuffer;

/** Scrive un cubo intero in una volta, con gli stessi byte che scriverebbe BufferBuilder.vertex. */
@Mixin(BufferBuilder.class)
public abstract class BufferBuilderMixin extends DefaultedVertexConsumer implements CubeWriter {
	@Unique
	private static final int MAGNESIUM$STRIDE = 36;
	// Usati solo dal thread di rendering
	@Unique
	private static final float[] MAGNESIUM$CORNERS = new float[24 * 3];
	@Unique
	private static final Vector4f MAGNESIUM$POSITION = new Vector4f();
	@Unique
	private static final long MAGNESIUM$TRANSFORM = MemoryUtil.nmemAllocChecked(100);
	@Unique
	private static final Vector3f MAGNESIUM$NORMAL = new Vector3f();

	@Shadow
	private ByteBuffer buffer;
	@Shadow
	private int nextElementByte;
	@Shadow
	private int vertices;
	@Shadow
	private int elementIndex;
	@Shadow
	private boolean fastFormat;
	@Shadow
	private boolean fullFormat;

	@Shadow
	private void ensureCapacity(int bytes) {
	}

	@Override
	public boolean magnesium$writeCube(CubeGeometry cube, Matrix4f pose, Matrix3f normal, int light, int overlay, float red, float green, float blue, float alpha) {
		if (!fastFormat || !fullFormat || defaultColorSet || elementIndex != 0) return false;

		int count = cube.vertexCorner.length;
		int color = (int) (red * 255.0F) & 255 | ((int) (green * 255.0F) & 255) << 8 | ((int) (blue * 255.0F) & 255) << 16 | (int) (alpha * 255.0F) << 24;
		// Vanilla tiene sempre lo spazio per il vertice successivo
		ensureCapacity((count + 1) * MAGNESIUM$STRIDE);
		long p = MemoryUtil.memAddress(buffer, 0) + nextElementByte;
		nextElementByte += count * MAGNESIUM$STRIDE;
		vertices += count;

		if (cube.address != 0) {
			pose.getToAddress(MAGNESIUM$TRANSFORM);
			normal.getToAddress(MAGNESIUM$TRANSFORM + 64);
			Natives.writeCube(cube.address, MAGNESIUM$TRANSFORM, p, color, overlay, light);
			return true;
		}

		float[] corners = MAGNESIUM$CORNERS;
		for (int i = 0; i < cube.corners.length; i++) {
			Vector3f corner = cube.corners[i];
			Vector4f position = pose.transform(MAGNESIUM$POSITION.set(corner.x, corner.y, corner.z, 1.0F));
			corners[i * 3] = position.x;
			corners[i * 3 + 1] = position.y;
			corners[i * 3 + 2] = position.z;
		}
		for (int face = 0, i = 0; face < cube.normals.length; face++) {
			Vector3f direction = normal.transform(MAGNESIUM$NORMAL.set(cube.normals[face]));
			byte normalX = BufferVertexConsumer.normalIntValue(direction.x), normalY = BufferVertexConsumer.normalIntValue(direction.y), normalZ = BufferVertexConsumer.normalIntValue(direction.z);
			for (int end = i + 4; i < end; i++, p += MAGNESIUM$STRIDE) {
				int corner = cube.vertexCorner[i] * 3;
				MemoryUtil.memPutFloat(p, corners[corner]);
				MemoryUtil.memPutFloat(p + 4, corners[corner + 1]);
				MemoryUtil.memPutFloat(p + 8, corners[corner + 2]);
				MemoryUtil.memPutInt(p + 12, color);
				MemoryUtil.memPutFloat(p + 16, cube.u[i]);
				MemoryUtil.memPutFloat(p + 20, cube.v[i]);
				MemoryUtil.memPutInt(p + 24, overlay);
				MemoryUtil.memPutInt(p + 28, light);
				MemoryUtil.memPutByte(p + 32, normalX);
				MemoryUtil.memPutByte(p + 33, normalY);
				MemoryUtil.memPutByte(p + 34, normalZ);
			}
		}
		return true;
	}
}
