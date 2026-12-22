package dev.magnesium.client.lod;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import dev.magnesium.client.terrain.DrawList;
import dev.magnesium.client.terrain.FaceGroups;
import dev.magnesium.client.terrain.MeshPage;
import dev.magnesium.natives.Natives;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.lwjgl.system.MemoryUtil;

import java.util.ArrayList;
import java.util.List;
import java.util.function.LongFunction;

/** Una casella di 8x8 chunk di terreno lontano. */
final class FarTile {
	static final int CHUNKS = 8, BLOCKS = CHUNKS * 16;

	final int x, z;
	/** Com'e' costruita adesso, per capire quando va rifatta. */
	int cell;
	boolean faceColors;
	long hidden;
	int dataVersion = -1;
	long builtAt;
	boolean building;

	/** Le posizioni sono relative a un quadrato di 8x8 caselle: cosi' poche origini bastano per tutte. */
	private static final int GROUP_BITS = 3, GROUP_BLOCKS = BLOCKS << GROUP_BITS;
	private static final int PAGE_VERTICES = 1 << 20;
	private static final List<MeshPage> PAGES = new ArrayList<>();

	private MeshPage.Slice slice;
	private FaceGroups faces;
	int vertices;
	AABB bounds;

	FarTile(int x, int z) {
		this.x = x;
		this.z = z;
	}

	record Mesh(long memory, int vertices, FaceGroups faces, int low, int high) {
		void free() {
			MemoryUtil.nmemFree(memory);
		}
	}

	/** Da un thread in secondo piano. @param hidden un bit per ogni chunk gia' disegnato dal gioco */
	static Mesh build(int tileX, int tileZ, int cell, long hidden, LongFunction<FarChunk> chunks, boolean faceColors) {
		int n = BLOCKS / cell, w = n + 2;
		long grid = MemoryUtil.nmemAllocChecked(w * w * 12L);
		int low = Integer.MAX_VALUE, high = Integer.MIN_VALUE;
		for (int gz = 0; gz < w; gz++) {
			for (int gx = 0; gx < w; gx++) {
				int blockX = (gx - 1) * cell, blockZ = (gz - 1) * cell;
				int cx = blockX >> 4, cz = blockZ >> 4;
				boolean inside = cx >= 0 && cz >= 0 && cx < CHUNKS && cz < CHUNKS;
				int height = Integer.MIN_VALUE, color = 0, side = 0;
				if (!inside || (hidden & 1L << (cz * CHUNKS + cx)) == 0) {
					FarChunk chunk = chunks.apply(net.minecraft.world.level.ChunkPos.asLong(tileX * CHUNKS + cx, tileZ * CHUNKS + cz));
					if (chunk != null) {
						long sample = sample(chunk, blockX & 15, blockZ & 15, cell, false);
						height = (int) (sample >> 32);
						color = (int) sample;
						if (faceColors) side = (int) sample(chunk, blockX & 15, blockZ & 15, cell, true);
					}
				}
				long i = gz * w + gx;
				MemoryUtil.memPutInt(grid + i * 4, height);
				MemoryUtil.memPutInt(grid + (w * w + i) * 4, color);
				MemoryUtil.memPutInt(grid + (2L * w * w + i) * 4, side);
				if (inside && height != Integer.MIN_VALUE) {
					low = Math.min(low, height);
					high = Math.max(high, height);
				}
			}
		}
		if (high == Integer.MIN_VALUE) {
			MemoryUtil.nmemFree(grid);
			return null;
		}
		long raw = MemoryUtil.nmemAllocChecked(n * n * 20L * MeshPage.STRIDE);
		int vertices = Natives.buildFarTile(grid, n, cell, raw, faceColors ? 1 : 0);
		MemoryUtil.nmemFree(grid);
		long out = MemoryUtil.nmemAllocChecked((long) vertices * MeshPage.STRIDE + vertices / 4);
		FaceGroups faces = FaceGroups.sort(raw, vertices, (tileX & 7) * BLOCKS, 0, (tileZ & 7) * BLOCKS, out, MeshPage.STRIDE);
		MemoryUtil.nmemFree(raw);
		return new Mesh(LodVertices.convert(out, vertices, LodVertices.NEAR_SCALE), vertices, faces, low, high);
	}

	/** Media delle colonne del chunk che cadono nella cella. @param sides il colore dei lati invece di quello in cima */
	private static long sample(FarChunk chunk, int x, int z, int cell, boolean sides) {
		int side = chunk.side(), step = chunk.step();
		int span = Math.max(1, Math.min(16, cell) / step);
		int sum = 0, count = 0, red = 0, green = 0, blue = 0;
		for (int dz = 0; dz < span; dz++) {
			for (int dx = 0; dx < span; dx++) {
				int i = (z / step + dz) * side + x / step + dx;
				if (chunk.heights()[i] == FarChunk.NOTHING) continue;
				sum += chunk.heights()[i];
				int color = sides ? chunk.sideColor(i) : chunk.colors()[i];
				red += color & 255;
				green += color >> 8 & 255;
				blue += color >> 16 & 255;
				count++;
			}
		}
		if (count == 0) return (long) Integer.MIN_VALUE << 32;
		int color = 0xFF000000 | blue / count << 16 | green / count << 8 | red / count;
		return (long) Math.round((float) sum / count) << 32 | color & 0xFFFFFFFFL;
	}

	void upload(Mesh mesh) {
		delete();
		vertices = mesh.vertices;
		faces = mesh.faces;
		slice = MeshPage.allocate(PAGES, LodVertices.format(), vertices, PAGE_VERTICES, false);
		MeshPage.uploadVertices(slice, mesh.memory);
		bounds = new AABB(x * BLOCKS, mesh.low - 32, z * BLOCKS, (x + 1) * BLOCKS, mesh.high + 1, (z + 1) * BLOCKS);
	}

	void draw(DrawList list, Vec3 camera) {
		int originX = (x >> GROUP_BITS) * GROUP_BLOCKS, originZ = (z >> GROUP_BITS) * GROUP_BLOCKS;
		list.batch(slice.page(), originX, 0, originZ);
		faces.draw(list, slice.offset(), camera.x - originX, camera.y, camera.z - originZ, 1);
	}

	void delete() {
		if (slice != null) {
			MeshPage.release(PAGES, slice);
			slice = null;
		}
		vertices = 0;
	}
}
