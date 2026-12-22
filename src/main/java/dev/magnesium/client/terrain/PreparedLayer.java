package dev.magnesium.client.terrain;

import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.VertexFormat;
import dev.magnesium.natives.Natives;
import net.minecraft.core.BlockPos;
import org.lwjgl.system.MemoryUtil;

import java.util.concurrent.atomic.AtomicLong;

/**
 * Uno strato di una sezione gia' nella forma in cui va nell'arena, in memoria sua. Lo prepara il thread che l'ha
 * costruito: puo' riusare subito i suoi buffer, e al thread di rendering resta solo la copia sulla scheda video.
 */
public final class PreparedLayer {
	/** In attesa di essere caricati. Oltre, chi costruisce aspetta come in vanilla. */
	private static final long MOST_WAITING = 256L << 20;
	private static final AtomicLong WAITING = new AtomicLong();

	final int vertices;
	final boolean translucent;
	final VertexFormat format;
	final int regionX, regionY, regionZ;
	final long data, indices;
	final FaceGroups faces;
	private final long bytes;

	private PreparedLayer(VertexFormat format, int vertices, boolean translucent, int regionX, int regionY, int regionZ, long data, long indices, FaceGroups faces, long bytes) {
		this.format = format;
		this.vertices = vertices;
		this.translucent = translucent;
		this.regionX = regionX;
		this.regionY = regionY;
		this.regionZ = regionZ;
		this.data = data;
		this.indices = indices;
		this.faces = faces;
		this.bytes = bytes;
		WAITING.addAndGet(bytes);
	}

	public static boolean hasRoom() {
		return WAITING.get() < MOST_WAITING;
	}

	/** Da qualsiasi thread. @return null se i dati non sono del tipo previsto: in quel caso li gestisce vanilla */
	public static PreparedLayer of(BufferBuilder.RenderedBuffer source, BlockPos origin, int layer) {
		BufferBuilder.DrawState state = source.drawState();
		boolean translucent = layer == TerrainArena.TRANSLUCENT;
		int vertices = state.vertexCount();
		if (!MeshPage.supports(state.format()) || state.mode() != VertexFormat.Mode.QUADS || state.indexOnly()
				|| state.sequentialIndex() == translucent || vertices == 0 || (vertices & 3) != 0) return null;

		int bits = TerrainArena.REGION_BITS;
		int x = origin.getX() >> bits, y = origin.getY() >> bits, z = origin.getZ() >> bits;
		float dx = origin.getX() - (x << bits), dy = origin.getY() - (y << bits), dz = origin.getZ() - (z << bits);
		int stride = state.format().getVertexSize();
		long bytes = (long) vertices * stride;
		// In fondo c'e' posto per il byte per quad che serve a ordinare
		long data = MemoryUtil.nmemAllocChecked(bytes + vertices / 4), from = MemoryUtil.memAddress(source.vertexBuffer());
		FaceGroups faces = null;
		if (Natives.AVAILABLE && !translucent) {
			faces = FaceGroups.sort(from, vertices, dx, dy, dz, data, stride);
			if (!faces.skyLit) faces.skyLit = !CaveSections.isClosed(origin);
		}
		else {
			MemoryUtil.memCopy(from, data, bytes);
			if (Natives.AVAILABLE) Natives.translate(data, vertices, dx, dy, dz, stride);
			else for (long p = data, end = data + bytes; p < end; p += stride) {
				MemoryUtil.memPutFloat(p, MemoryUtil.memGetFloat(p) + dx);
				MemoryUtil.memPutFloat(p + 4, MemoryUtil.memGetFloat(p + 4) + dy);
				MemoryUtil.memPutFloat(p + 8, MemoryUtil.memGetFloat(p + 8) + dz);
			}
		}
		return new PreparedLayer(state.format(), vertices, translucent, x, y, z, data, translucent ? indices(source) : 0, faces, bytes);
	}

	/** Gli indici come numeri da 4 byte, in memoria da liberare. */
	static long indices(BufferBuilder.RenderedBuffer source) {
		BufferBuilder.DrawState state = source.drawState();
		int count = state.indexCount();
		long from = MemoryUtil.memAddress(source.indexBuffer()), wide = MemoryUtil.nmemAllocChecked(count * 4L);
		if (state.indexType() == VertexFormat.IndexType.INT) MemoryUtil.memCopy(from, wide, count * 4L);
		else for (int i = 0; i < count; i++) MemoryUtil.memPutInt(wide + i * 4L, MemoryUtil.memGetShort(from + i * 2L) & 0xFFFF);
		return wide;
	}

	public void free() {
		MemoryUtil.nmemFree(data);
		MemoryUtil.nmemFree(indices);
		WAITING.addAndGet(-bytes);
	}
}
