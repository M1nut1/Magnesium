package dev.magnesium.client.terrain;

import dev.magnesium.natives.Natives;
import net.minecraft.client.renderer.chunk.ChunkRenderDispatcher;
import net.minecraft.core.BlockPos;
import org.lwjgl.system.MemoryUtil;

import java.util.Arrays;
import java.util.concurrent.ConcurrentLinkedQueue;

/**
 * Le sezioni che contengono qualcosa, in una tabella fuori da Java: dove sta ogni loro strato nell'arena, com'e' diviso
 * per facce, a che regione appartiene. Si aggiorna solo quando una sezione cambia; scegliere cosa disegnare diventa
 * una passata di Rust invece di una visita a decine di migliaia di oggetti.
 */
public final class SectionTable {
	static final int MESH = 68, RECORD = MESH * 4;
	/** In FLAGS: 4 bit per gli strati nell'arena, poi quelli rimasti a vanilla, poi bauli e simili. */
	static final int LEFTOVER_SHIFT = 4, BLOCK_ENTITIES = 1 << 9, DARK = 1 << 10;

	private static final ConcurrentLinkedQueue<TerrainSection> CHANGED = new ConcurrentLinkedQueue<>();
	private static ChunkRenderDispatcher.RenderChunk[] chunks = new ChunkRenderDispatcher.RenderChunk[0];
	private static int[] free = new int[0];
	private static int freeCount, top;
	static long meshes, origins, flags;
	/** Cambia quando cambia il contenuto della tabella. */
	private static int version;

	private SectionTable() {
	}

	/** Da qualsiasi thread: il contenuto di questa sezione va riletto. */
	public static void changed(TerrainSection section) {
		if (section != null && section.magnesium$queue(true)) CHANGED.add(section);
	}

	private static boolean off;

	public static boolean isUsable() {
		return !off && Natives.AVAILABLE && DrawList.isIndirect();
	}

	static int version() {
		return version;
	}

	/** Posti usati finora: oltre non c'e' niente. */
	static int size() {
		return top;
	}

	static ChunkRenderDispatcher.RenderChunk chunk(int slot) {
		return chunks[slot];
	}

	static int flags(int slot) {
		return MemoryUtil.memGetInt(flags + slot * 4L);
	}

	/** Sul thread di rendering, prima di usare la tabella. */
	static void update() {
		TerrainSection section;
		boolean any = false;
		while ((section = CHANGED.poll()) != null) {
			section.magnesium$queue(false);
			any |= read(section);
		}
		if (any) version++;
	}

	private static boolean read(TerrainSection section) {
		ChunkRenderDispatcher.RenderChunk chunk = (ChunkRenderDispatcher.RenderChunk) section;
		ChunkRenderDispatcher.CompiledChunk compiled = chunk.getCompiledChunk();
		int layers = ((TerrainSection.Layers) compiled).magnesium$getLayers();
		boolean blockEntities = !compiled.getRenderableBlockEntities().isEmpty();
		int slot = section.magnesium$getSlot();
		if (layers == 0 && !blockEntities) {
			if (slot < 0) return false;
			MemoryUtil.memPutInt(flags + slot * 4L, 0);
			chunks[slot] = null;
			section.magnesium$setSlot(-1);
			free[freeCount++] = slot;
			return true;
		}
		if (slot < 0) {
			if (freeCount > 0) slot = free[--freeCount];
			else {
				if (top == chunks.length) grow();
				slot = top++;
			}
			section.magnesium$setSlot(slot);
			chunks[slot] = chunk;
		}
		BlockPos origin = chunk.getOrigin();
		MemoryUtil.memPutInt(origins + slot * 12L, origin.getX());
		MemoryUtil.memPutInt(origins + slot * 12L + 4, origin.getY());
		MemoryUtil.memPutInt(origins + slot * 12L + 8, origin.getZ());
		int state = blockEntities ? BLOCK_ENTITIES : 0;
		boolean dark = layers != 0;
		for (int layer = 0; layer < 4; layer++) {
			long mesh = meshes + (long) slot * RECORD + layer * MESH;
			TerrainArena.Allocation allocation = (layers & 1 << layer) == 0 ? null : section.magnesium$getBuffer(layer).magnesium$getAllocation();
			if (allocation == null) {
				MemoryUtil.memPutInt(mesh, -1);
				if ((layers & 1 << layer) != 0) state |= 1 << LEFTOVER_SHIFT + layer;
			} else {
				allocation.write(mesh);
				state |= 1 << layer;
				dark &= allocation.isDark();
			}
		}
		if ((layers & 1 << TerrainArena.TRIPWIRE) != 0) state |= 1 << LEFTOVER_SHIFT + TerrainArena.TRIPWIRE;
		if (dark && state >> LEFTOVER_SHIFT == (state & BLOCK_ENTITIES) >> LEFTOVER_SHIFT) state |= DARK;
		MemoryUtil.memPutInt(flags + slot * 4L, state);
		return true;
	}

	private static void grow() {
		int size = Math.max(4096, chunks.length * 2);
		chunks = Arrays.copyOf(chunks, size);
		free = Arrays.copyOf(free, size);
		meshes = MemoryUtil.nmemReallocChecked(meshes, (long) size * RECORD);
		origins = MemoryUtil.nmemReallocChecked(origins, size * 12L);
		flags = MemoryUtil.nmemReallocChecked(flags, size * 4L);
	}
}
