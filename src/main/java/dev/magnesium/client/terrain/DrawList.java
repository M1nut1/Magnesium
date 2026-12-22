package dev.magnesium.client.terrain;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.shaders.Uniform;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.VertexFormat;
import dev.magnesium.natives.Natives;
import dev.magnesium.shaders.vertices.ImmediateState;
import org.lwjgl.opengl.GL;
import org.lwjgl.opengl.GL15C;
import org.lwjgl.opengl.GL32C;
import org.lwjgl.opengl.GL40C;
import org.lwjgl.opengl.GL43C;
import org.lwjgl.system.MemoryUtil;

import java.util.Arrays;

/**
 * Un elenco di comandi di disegno che resta valido finche' non cambia niente. Dove la scheda video lo permette
 * (OpenGL 4.3) sta nella sua memoria, e ridisegnare migliaia di sezioni costa alla CPU pochissime chiamate.
 */
public final class DrawList {
	private static final int COMMAND = 20;
	private static Boolean indirect;

	private MeshPage[] pages = new MeshPage[16];
	private int[] origins = new int[48], firsts = new int[17];
	private int batches, size, capacity, mostQuads;
	/** Con i comandi indiretti uno solo, altrimenti tre elenchi: quanti indici, da dove, da che vertice. */
	private long commands, offsets, baseVertices;
	private int buffer;

	static boolean isIndirect() {
		if (indirect == null) indirect = GL.getCapabilities().glMultiDrawElementsIndirect != 0;
		return indirect;
	}

	public void begin() {
		batches = size = mostQuads = 0;
	}

	public boolean isEmpty() {
		return size == 0;
	}

	/** Da qui in poi i comandi usano questa pagina, con le posizioni relative a questa origine. */
	public void batch(MeshPage page, int x, int y, int z) {
		if (batches > 0 && firsts[batches - 1] == size) batches--;
		else if (batches > 0 && pages[batches - 1] == page && origins[batches * 3 - 3] == x && origins[batches * 3 - 2] == y && origins[batches * 3 - 1] == z) return;
		if (batches == pages.length) {
			pages = Arrays.copyOf(pages, batches * 2);
			origins = Arrays.copyOf(origins, batches * 6);
			firsts = Arrays.copyOf(firsts, batches * 2 + 1);
		}
		pages[batches] = page;
		origins[batches * 3] = x;
		origins[batches * 3 + 1] = y;
		origins[batches * 3 + 2] = z;
		firsts[batches++] = size;
	}

	public void add(int quads, int firstIndex, int baseVertex) {
		if (size == capacity) grow();
		if (isIndirect()) {
			long p = commands + (long) size * COMMAND;
			MemoryUtil.memPutInt(p, quads * 6);
			MemoryUtil.memPutInt(p + 4, 1);
			MemoryUtil.memPutInt(p + 8, firstIndex);
			MemoryUtil.memPutInt(p + 12, baseVertex);
			MemoryUtil.memPutInt(p + 16, 0);
		} else {
			MemoryUtil.memPutInt(commands + size * 4L, quads * 6);
			// Solo lo strato traslucido non parte da zero, e i suoi indici sono da 4 byte
			MemoryUtil.memPutAddress(offsets + size * 8L, firstIndex * 4L);
			MemoryUtil.memPutInt(baseVertices + size * 4L, baseVertex);
		}
		size++;
		mostQuads = Math.max(mostQuads, quads);
	}

	private void grow() {
		capacity = Math.max(1024, capacity * 2);
		if (isIndirect()) commands = MemoryUtil.nmemReallocChecked(commands, (long) capacity * COMMAND);
		else {
			commands = MemoryUtil.nmemReallocChecked(commands, capacity * 4L);
			offsets = MemoryUtil.nmemReallocChecked(offsets, capacity * 8L);
			baseVertices = MemoryUtil.nmemReallocChecked(baseVertices, capacity * 4L);
		}
	}

	private static long work, camera, result, batchInfo;
	private static int workSize, workRegions, batchCapacity;

	/** Tutto l'elenco in una volta, scritto da Rust direttamente nella forma che vuole la scheda video. */
	void build(int layer, long slots, int count, double camX, double camY, double camZ, double margin, long regions, MeshPage[] regionPages) {
		begin();
		int regionCount = regionPages.length;
		if (count > 0 && regionCount > 0) {
			if (camera == 0) {
				camera = MemoryUtil.nmemAllocChecked(32);
				result = MemoryUtil.nmemAllocChecked(12);
			}
			if (regionCount != workRegions || regionCount * 3 + count > workSize) {
				workRegions = regionCount;
				workSize = regionCount * 3 + count * 2;
				MemoryUtil.nmemFree(work);
				work = MemoryUtil.nmemCallocChecked(workSize, 4);
			}
			if (regionCount > batchCapacity) {
				batchCapacity = regionCount;
				batchInfo = MemoryUtil.nmemReallocChecked(batchInfo, regionCount * 12L);
			}
			while (capacity < count * 4) grow();
			MemoryUtil.memPutDouble(camera, camX);
			MemoryUtil.memPutDouble(camera + 8, camY);
			MemoryUtil.memPutDouble(camera + 16, camZ);
			MemoryUtil.memPutDouble(camera + 24, margin);
			Natives.buildDraws(SectionTable.meshes, slots, count, layer, camera, regions, regionCount, work, commands, batchInfo, result);
			int groups = MemoryUtil.memGetInt(result + 4);
			for (int i = 0; i < groups; i++) {
				long info = batchInfo + i * 12L;
				int region = MemoryUtil.memGetInt(info);
				size = MemoryUtil.memGetInt(info + 4);
				long origin = regions + region * 12L;
				batch(regionPages[region], MemoryUtil.memGetInt(origin), MemoryUtil.memGetInt(origin + 4), MemoryUtil.memGetInt(origin + 8));
			}
			size = MemoryUtil.memGetInt(result);
			mostQuads = MemoryUtil.memGetInt(result + 8);
		}
		end();
	}

	/** Quanti quad disegna: per le prove. */
	public long quads() {
		long total = 0;
		for (int i = 0; i < size; i++) total += MemoryUtil.memGetInt(commands + (long) i * COMMAND) / 6;
		return total;
	}

	public void end() {
		firsts[batches] = size;
		if (size == 0 || !isIndirect()) return;
		if (buffer == 0) buffer = GlStateManager._glGenBuffers();
		GL15C.glBindBuffer(GL40C.GL_DRAW_INDIRECT_BUFFER, buffer);
		GL15C.nglBufferData(GL40C.GL_DRAW_INDIRECT_BUFFER, (long) size * COMMAND, commands, GL15C.GL_DYNAMIC_DRAW);
		GL15C.glBindBuffer(GL40C.GL_DRAW_INDIRECT_BUFFER, 0);
	}

	/** Riceve l'origine di ogni gruppo di comandi, gia' relativa alla telecamera. */
	public interface Origin {
		void set(float x, float y, float z);
	}

	public void draw(Uniform chunkOffset, double camX, double camY, double camZ) {
		draw(chunkOffset == null ? null : (x, y, z) -> {
			chunkOffset.set(x, y, z);
			chunkOffset.upload();
		}, camX, camY, camZ);
	}

	public void draw(Origin chunkOffset, double camX, double camY, double camZ) {
		if (size == 0) return;
		RenderSystem.AutoStorageIndexBuffer sequence = RenderSystem.getSequentialBuffer(VertexFormat.Mode.QUADS);
		if (isIndirect()) GL15C.glBindBuffer(GL40C.GL_DRAW_INDIRECT_BUFFER, buffer);
		int mode = ImmediateState.usingTessellation ? GL43C.GL_PATCHES : GL15C.GL_TRIANGLES;
		MeshPage bound = null;
		for (int i = 0; i < batches; i++) {
			int first = firsts[i], count = firsts[i + 1] - first;
			if (count == 0) continue;
			MeshPage page = pages[i];
			if (page != bound) {
				bound = page;
				GlStateManager._glBindVertexArray(page.vertexArray);
				if (page.indexBuffer == 0) sequence.bind(mostQuads * 6);
			}
			if (chunkOffset != null) {
				chunkOffset.set((float) (origins[i * 3] - camX), (float) (origins[i * 3 + 1] - camY), (float) (origins[i * 3 + 2] - camZ));
			}
			int type = page.indexBuffer == 0 ? sequence.type().asGLType : GL15C.GL_UNSIGNED_INT;
			if (isIndirect()) GL43C.nglMultiDrawElementsIndirect(mode, type, (long) first * COMMAND, count, COMMAND);
			else GL32C.nglMultiDrawElementsBaseVertex(mode, commands + first * 4L, type, offsets + first * 8L, count, baseVertices + first * 4L);
		}
		if (isIndirect()) GL15C.glBindBuffer(GL40C.GL_DRAW_INDIRECT_BUFFER, 0);
	}

	public void delete() {
		begin();
		if (buffer != 0) RenderSystem.glDeleteBuffers(buffer);
		MemoryUtil.nmemFree(commands);
		MemoryUtil.nmemFree(offsets);
		MemoryUtil.nmemFree(baseVertices);
		commands = offsets = baseVertices = 0;
		capacity = buffer = 0;
	}
}
