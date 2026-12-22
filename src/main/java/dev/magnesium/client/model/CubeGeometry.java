package dev.magnesium.client.model;

import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.magnesium.natives.Natives;
import org.joml.Vector3f;
import org.lwjgl.system.MemoryUtil;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/**
 * Le facce di un cubo di un modello, pronte da trasformare. Vanilla trasforma 24 vertici, ma sono solo 8 angoli
 * ripetuti tre volte. Si ricava registrando cosa disegna vanilla senza trasformazioni, quindi include anche
 * quello che altre mod hanno cambiato nel cubo.
 */
public final class CubeGeometry {
	/** Angoli distinti, gia' divisi per 16. */
	public final Vector3f[] corners;
	public final Vector3f[] normals;
	/** Per ogni vertice: quale angolo, e le sue coordinate nella texture. */
	public final int[] vertexCorner;
	public final float[] u, v;

	/** Copia per la libreria nativa; vive quanto questo oggetto. */
	private final ByteBuffer memory;
	public final long address;

	private CubeGeometry(Vector3f[] corners, Vector3f[] normals, int[] vertexCorner, float[] u, float[] v) {
		this.corners = corners;
		this.normals = normals;
		this.vertexCorner = vertexCorner;
		this.u = u;
		this.v = v;
		if (Natives.AVAILABLE && corners.length <= 8) {
			memory = ByteBuffer.allocateDirect(8 + 42 * 4 + 24 * 12).order(ByteOrder.nativeOrder());
			memory.putInt(0, corners.length).putInt(4, normals.length);
			for (int i = 0; i < corners.length; i++) corners[i].get(8 + i * 12, memory);
			for (int i = 0; i < normals.length; i++) normals[i].get(8 + 96 + i * 12, memory);
			for (int i = 0; i < vertexCorner.length; i++) memory.putInt(176 + i * 12, vertexCorner[i]).putFloat(180 + i * 12, u[i]).putFloat(184 + i * 12, v[i]);
			address = MemoryUtil.memAddress(memory, 0);
		} else {
			memory = null;
			address = 0;
		}
	}

	public static final class Recorder implements VertexConsumer {
		private static final int MAX = 24;
		private final Vector3f[] corners = new Vector3f[MAX], normals = new Vector3f[MAX];
		private final int[] vertexCorner = new int[MAX];
		private final float[] u = new float[MAX], v = new float[MAX];
		private int vertices, cornerCount;
		private boolean unsupported;

		/** @return null se il cubo non e' fatto di normali quad: in quel caso resta a vanilla */
		public CubeGeometry finish() {
			if (unsupported || (vertices & 3) != 0) return null;
			Vector3f[] faces = new Vector3f[vertices / 4];
			for (int i = 0; i < vertices; i++) {
				if (!normals[i].equals(normals[i & ~3])) return null;
				faces[i >> 2] = normals[i & ~3];
			}
			return new CubeGeometry(java.util.Arrays.copyOf(corners, cornerCount), faces, java.util.Arrays.copyOf(vertexCorner, vertices),
					java.util.Arrays.copyOf(u, vertices), java.util.Arrays.copyOf(v, vertices));
		}

		@Override
		public void vertex(float x, float y, float z, float red, float green, float blue, float alpha, float u, float v, int overlay, int light, float normalX, float normalY, float normalZ) {
			if (vertices == MAX) {
				unsupported = true;
				return;
			}
			int corner = 0;
			while (corner < cornerCount && !(corners[corner].x == x && corners[corner].y == y && corners[corner].z == z)) corner++;
			if (corner == cornerCount) corners[cornerCount++] = new Vector3f(x, y, z);
			vertexCorner[vertices] = corner;
			normals[vertices] = new Vector3f(normalX, normalY, normalZ);
			this.u[vertices] = u;
			this.v[vertices++] = v;
		}

		private VertexConsumer unsupported() {
			unsupported = true;
			return this;
		}

		@Override
		public VertexConsumer vertex(double x, double y, double z) {
			return unsupported();
		}

		@Override
		public VertexConsumer color(int red, int green, int blue, int alpha) {
			return unsupported();
		}

		@Override
		public VertexConsumer uv(float u, float v) {
			return unsupported();
		}

		@Override
		public VertexConsumer overlayCoords(int u, int v) {
			return unsupported();
		}

		@Override
		public VertexConsumer uv2(int u, int v) {
			return unsupported();
		}

		@Override
		public VertexConsumer normal(float x, float y, float z) {
			return unsupported();
		}

		@Override
		public void endVertex() {
			unsupported = true;
		}

		@Override
		public void defaultColor(int red, int green, int blue, int alpha) {
			unsupported = true;
		}

		@Override
		public void unsetDefaultColor() {
			unsupported = true;
		}
	}
}
