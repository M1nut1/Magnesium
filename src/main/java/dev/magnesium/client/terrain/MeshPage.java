package dev.magnesium.client.terrain;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import dev.magnesium.client.lod.LodVertices;
import dev.magnesium.shaders.vertices.IrisVertexFormats;
import org.lwjgl.opengl.GL15C;
import org.lwjgl.opengl.GL;
import org.lwjgl.opengl.GL31C;
import org.lwjgl.opengl.GL44C;
import org.lwjgl.system.MemoryUtil;

import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/** Un grande buffer della scheda video condiviso da molte mesh, nel formato del terreno. */
public final class MeshPage {
	public static final int STRIDE = DefaultVertexFormat.BLOCK.getVertexSize();
	private static int stagingBuffer;

	/** Quello normale e, con uno shader attivo, quello con i dati in piu' che gli servono. */
	public static boolean supports(VertexFormat format) {
		return format == DefaultVertexFormat.BLOCK || format == IrisVertexFormats.TERRAIN;
	}


	final int vertexArray, indexBuffer;
	private final int vertexBuffer, size, stride;
	private final VertexFormat format;
	private final TreeMap<Integer, Integer> free = new TreeMap<>();
	private int used;

	/** @param indexed con un suo buffer di indici, per lo strato traslucido che li riordina */
	private MeshPage(VertexFormat format, int size, boolean indexed) {
		this.format = format;
		stride = format.getVertexSize();
		this.size = size;
		free.put(0, size);
		vertexArray = GlStateManager._glGenVertexArrays();
		vertexBuffer = GlStateManager._glGenBuffers();
		indexBuffer = indexed ? GlStateManager._glGenBuffers() : 0;
		BufferUploader.invalidate();
		GlStateManager._glBindVertexArray(vertexArray);
		GlStateManager._glBindBuffer(GL15C.GL_ARRAY_BUFFER, vertexBuffer);
		reserve(GL15C.GL_ARRAY_BUFFER, (long) size * stride);
		if (LodVertices.isOurs(format)) LodVertices.setup(format);
		else format.setupBufferState();
		if (indexed) {
			GlStateManager._glBindBuffer(GL15C.GL_ELEMENT_ARRAY_BUFFER, indexBuffer);
			reserve(GL15C.GL_ELEMENT_ARRAY_BUFFER, indexOffset(size));
		}
		GlStateManager._glBindVertexArray(0);
	}

	/** Memoria che solo la scheda video tocca: cosi' il driver non ne tiene una copia nella RAM. */
	private static void reserve(int target, long bytes) {
		if (GL.getCapabilities().glBufferStorage != 0) GL44C.nglBufferStorage(target, bytes, 0, 0);
		else GL15C.nglBufferData(target, bytes, 0, GL15C.GL_STATIC_DRAW);
	}

	int used() {
		return used;
	}

	private int allocate(int count) {
		if (size - used < count) return -1;
		for (Map.Entry<Integer, Integer> block : free.entrySet()) {
			if (block.getValue() >= count) {
				int offset = block.getKey(), rest = block.getValue() - count;
				free.remove(offset);
				if (rest > 0) free.put(offset + count, rest);
				used += count;
				return offset;
			}
		}
		return -1;
	}

	/** Un pezzo di pagina. */
	public record Slice(MeshPage page, int offset, int vertices) {
	}

	/** @return lo spazio nella prima pagina che ne ha, o in una nuova */
	public static Slice allocate(List<MeshPage> pages, VertexFormat format, int vertices, int pageSize, boolean indexed) {
		for (MeshPage page : pages) {
			if (page.format != format) continue;
			int offset = page.allocate(vertices);
			if (offset >= 0) return new Slice(page, offset, vertices);
		}
		MeshPage page = new MeshPage(format, Math.max(pageSize, vertices), indexed);
		pages.add(page);
		return new Slice(page, page.allocate(vertices), vertices);
	}

	public static void release(List<MeshPage> pages, Slice slice) {
		MeshPage page = slice.page;
		int offset = slice.offset, count = slice.vertices;
		page.used -= count;
		Map.Entry<Integer, Integer> before = page.free.floorEntry(offset);
		if (before != null && before.getKey() + before.getValue() == offset) {
			offset = before.getKey();
			count += before.getValue();
		}
		Integer after = page.free.remove(offset + count);
		if (after != null) count += after;
		page.free.put(offset, count);
		// Se ne tiene sempre una, per non ricrearla di continuo
		if (page.used == 0 && pages.size() > 1) {
			pages.remove(page);
			page.delete();
		}
	}

	private void delete() {
		RenderSystem.glDeleteBuffers(vertexBuffer);
		if (indexBuffer != 0) RenderSystem.glDeleteBuffers(indexBuffer);
		RenderSystem.glDeleteVertexArrays(vertexArray);
	}

	public static void uploadVertices(Slice slice, long source) {
		copy(source, (long) slice.vertices * slice.page.stride, slice.page.vertexBuffer, (long) slice.offset * slice.page.stride);
	}

	static void uploadIndices(Slice slice, long source, int count) {
		copy(source, count * 4L, slice.page.indexBuffer, indexOffset(slice.offset));
	}

	/** Ogni 4 vertici servono 6 indici da 4 byte: la posizione degli indici segue quella dei vertici. */
	private static long indexOffset(int vertex) {
		return vertex / 4 * 24L;
	}

	/** Passando da un buffer di appoggio la copia si accoda sulla GPU e la CPU non deve aspettarla. */
	private static void copy(long source, long bytes, int target, long targetOffset) {
		if (stagingBuffer == 0) stagingBuffer = GlStateManager._glGenBuffers();
		GL15C.glBindBuffer(GL31C.GL_COPY_READ_BUFFER, stagingBuffer);
		GL15C.nglBufferData(GL31C.GL_COPY_READ_BUFFER, bytes, source, GL15C.GL_STREAM_DRAW);
		GL15C.glBindBuffer(GL31C.GL_COPY_WRITE_BUFFER, target);
		GL31C.glCopyBufferSubData(GL31C.GL_COPY_READ_BUFFER, GL31C.GL_COPY_WRITE_BUFFER, 0, targetOffset, bytes);
		GL15C.glBindBuffer(GL31C.GL_COPY_READ_BUFFER, 0);
		GL15C.glBindBuffer(GL31C.GL_COPY_WRITE_BUFFER, 0);
	}
}
