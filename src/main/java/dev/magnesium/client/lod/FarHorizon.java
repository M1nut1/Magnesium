package dev.magnesium.client.lod;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import dev.magnesium.MagnesiumConfig;
import dev.magnesium.client.terrain.DrawList;
import dev.magnesium.client.terrain.FaceGroups;
import dev.magnesium.client.terrain.MeshPage;
import dev.magnesium.natives.Natives;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.lwjgl.system.MemoryUtil;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.Executor;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.zip.Deflater;
import java.util.zip.DeflaterOutputStream;
import java.util.zip.InflaterInputStream;

/**
 * Il terreno oltre i 128 chunk, fino a 1024. Ogni casella ha sempre 32x32 colonne, ma piu' e' lontana piu' e'
 * grande: sullo schermo il dettaglio resta lo stesso, e raddoppiare la distanza aggiunge sempre lo stesso numero
 * di caselle invece di quadruplicare il lavoro.
 */
final class FarHorizon {
	/** Colonne per lato, e quante contando il bordo che serve a chiudere le pareti. */
	private static final int SIDE = 32, GRID = SIDE + 2;
	/** Le caselle piu' piccole sono di 32 chunk (celle da 16 blocchi), le piu' grandi di 256. */
	private static final int SMALLEST = 32, LEVELS = 4;
	/** Una casella si divide in 4 se e' piu' vicina di tante volte la sua larghezza. Per livello di dettaglio. */
	private static final double[] SPLIT = {1.25, 2, 3, 4.5, 7};
	/** Di quanti chunk l'orizzonte passa sotto al terreno lontano normale, per non lasciare fessure. */
	private static final int OVERLAP = 14;
	private static final int PAGE_VERTICES = 1 << 20, GROUP_BLOCKS = 4096, MOST_SAMPLES = 8192;
	/** 2: con il colore dei lati. */
	private static final int MAGIC = 0x4D674831, MAGIC2 = 0x4D674832;
	private static final List<MeshPage> PAGES = new ArrayList<>();

	/** Il buco al centro, in chunk: dentro disegna qualcun altro. */
	private record Hole(int x, int z, int radius) {
	}

	private record Samples(short[] heights, int[] colors, int[] sides) {
	}

	private record Built(Node node, long memory, int vertices, FaceGroups faces, int low, int high) {
	}

	private static final class Node {
		final long key;
		final int x, z, size;
		/** null se non lo tocca */
		final Hole hole;
		boolean building, ready;
		MeshPage.Slice slice;
		FaceGroups faces;
		AABB bounds;

		Node(long key, int x, int z, int size, Hole hole) {
			this.key = key;
			this.x = x;
			this.z = z;
			this.size = size;
			this.hole = hole;
		}

		void delete() {
			if (slice != null) MeshPage.release(PAGES, slice);
			slice = null;
		}
	}

	private record Id(long key, Hole hole) {
	}

	/** null sui server: li' si conosce solo quello che si e' visto */
	private final ServerLevel level;
	private final FarSource.Memory memory;
	private final Map<Long, FarChunk> chunks;
	private final Path file;
	private final Map<Long, Samples> samples = new ConcurrentHashMap<>();
	private volatile long[] wanted = new long[0];
	private final AtomicInteger next = new AtomicInteger();

	private final Map<Id, Node> nodes = new HashMap<>();
	/** Quelle che servono adesso, e quelle che si disegnano: finche' le nuove non sono pronte restano le vecchie al loro posto. */
	private List<Node> target = new ArrayList<>(), shown = new ArrayList<>();
	private boolean changed;
	private final ConcurrentLinkedQueue<Built> built = new ConcurrentLinkedQueue<>();
	private int centerX = Integer.MIN_VALUE, centerZ, distance, detail;
	private boolean colors = FarTerrain.faceColors();
	private volatile boolean closed;
	boolean dirty = true;

	FarHorizon(ServerLevel level, FarSource.Memory memory, Map<Long, FarChunk> chunks, Path file) {
		this.level = level;
		this.memory = memory;
		this.chunks = chunks;
		this.file = file;
	}

	private static long key(int depth, int x, int z) {
		return (long) depth << 60 | (x & 0x3FFFFFFFL) << 30 | z & 0x3FFFFFFFL;
	}

	/** Distanza in chunk fra un punto e il quadrato piu' vicino. */
	private static double distanceTo(int x, int z, int size, int px, int pz) {
		double dx = Math.max(0, Math.max(x - px, px - (x + size))), dz = Math.max(0, Math.max(z - pz, pz - (z + size)));
		return Math.hypot(dx, dz);
	}

	/** Dal tick del client. @param inner fin dove arriva il terreno lontano normale, in chunk */
	void update(int chunkX, int chunkZ, int inner, int outer, int level, Executor mesher) {
		int x = chunkX >> 3 << 3, z = chunkZ >> 3 << 3;
		if (x != centerX || z != centerZ || outer != distance || level != detail) {
			centerX = x;
			centerZ = z;
			distance = outer;
			detail = level;
			choose(inner);
		}
		// Colori delle pareti cambiati: si rifanno tutti i pezzi, quelli vecchi restano finche' non arrivano i nuovi
		if (colors != FarTerrain.faceColors()) {
			colors = FarTerrain.faceColors();
			for (Node node : target) if (!node.building) node.ready = false;
		}

		int started = 0;
		for (Node node : target) {
			if (node.ready) continue;
			Samples data = samples.get(node.key);
			if (node.building || data == null && this.level != null || started >= 16) continue;
			node.building = true;
			started++;
			mesher.execute(() -> built.add(closed ? new Built(node, 0, 0, null, 0, 0) : build(node, data)));
		}
		if (changed) refresh();
	}

	/** Rifa' l'elenco da disegnare e butta via le caselle che non servono piu' a nessuno. */
	private void refresh() {
		changed = false;
		List<Node> waiting = target.stream().filter(node -> !node.ready).toList();
		Set<Node> wantedNodes = new HashSet<>(target);
		List<Node> drawn = new ArrayList<>(target.stream().filter(node -> node.slice != null).toList());
		if (!waiting.isEmpty()) for (Node old : shown) {
			if (old.slice == null || wantedNodes.contains(old)) continue;
			for (Node node : waiting) {
				if (old.x < node.x + node.size && node.x < old.x + old.size && old.z < node.z + node.size && node.z < old.z + old.size) {
					drawn.add(old);
					break;
				}
			}
		}
		shown = drawn;
		Set<Node> kept = new HashSet<>(drawn);
		nodes.values().removeIf(node -> {
			if (node.building || kept.contains(node) || wantedNodes.contains(node)) return false;
			node.delete();
			return true;
		});
		dirty = true;
	}

	private void choose(int inner) {
		Hole hole = new Hole(centerX, centerZ, inner - OVERLAP);
		target = new ArrayList<>();
		if (distance > inner) {
			int size = SMALLEST << LEVELS - 1;
			for (int tx = Math.floorDiv(centerX - distance, size); tx <= Math.floorDiv(centerX + distance, size); tx++)
				for (int tz = Math.floorDiv(centerZ - distance, size); tz <= Math.floorDiv(centerZ + distance, size); tz++) split(tx * size, tz * size, size, LEVELS - 1, hole);
		}
		target.sort(Comparator.comparingDouble(node -> distanceTo(node.x, node.z, node.size, centerX, centerZ)));
		if (level != null) {
			wanted = target.stream().mapToLong(node -> node.key).filter(key -> !samples.containsKey(key)).toArray();
			next.set(0);
			if (samples.size() > MOST_SAMPLES) samples.keySet().removeIf(key -> target.stream().noneMatch(node -> node.key == key));
		}
		changed = true;
	}

	private void split(int x, int z, int size, int depth, Hole hole) {
		double near = distanceTo(x, z, size, hole.x, hole.z);
		if (near > distance) return;
		double farX = Math.max(Math.abs(x - hole.x), Math.abs(x + size - hole.x)), farZ = Math.max(Math.abs(z - hole.z), Math.abs(z + size - hole.z));
		if (Math.hypot(farX, farZ) < hole.radius) return;
		if (depth > 0 && near < size * SPLIT[detail - 1]) {
			int half = size / 2;
			for (int i = 0; i < 4; i++) split(x + (i & 1) * half, z + (i >> 1) * half, half, depth - 1, hole);
			return;
		}
		Hole touched = near < hole.radius ? hole : null;
		long key = key(depth, Math.floorDiv(x, size), Math.floorDiv(z, size));
		target.add(nodes.computeIfAbsent(new Id(key, touched), id -> new Node(key, x, z, size, touched)));
	}

	/** Da un thread del generatore. @return false se non c'e' niente da fare */
	boolean generateNext() {
		long[] keys = wanted;
		int i = next.getAndIncrement();
		if (i >= keys.length || i < 0) {
			next.set(keys.length);
			return false;
		}
		long key = keys[i];
		if (samples.containsKey(key)) return true;
		int cell = (SMALLEST << (int) (key >>> 60)) * 16 / SIDE;
		int blockX = (int) (key << 4 >> 34) * cell * SIDE, blockZ = (int) (key << 34 >> 34) * cell * SIDE;
		FarSource.Columns columns = memory.columns(level);
		short[] heights = new short[GRID * GRID];
		int[] colors = new int[GRID * GRID], sides = new int[GRID * GRID];
		for (int row = 0; row < GRID; row++) {
			if (closed) return false;
			for (int column = 0; column < GRID; column++) {
				// Avanti e indietro: la colonna precedente e' sempre quella accanto, e la sua altezza e' un buon inizio
				int gx = (row & 1) == 0 ? column : GRID - 1 - column, at = row * GRID + gx;
				columns.sample(memory, blockX + (gx - 1) * cell + cell / 2, blockZ + (row - 1) * cell + cell / 2, cell);
				heights[at] = (short) columns.height;
				colors[at] = columns.color;
				sides[at] = columns.side;
			}
		}
		samples.put(key, new Samples(heights, colors, sides));
		return true;
	}

	/** Da un thread in secondo piano. Dove il giocatore e' stato davvero vale quello che ha visto. */
	private Built build(Node node, Samples data) {
		int cell = node.size * 16 / SIDE, low = Integer.MAX_VALUE, high = Integer.MIN_VALUE;
		boolean faceColors = FarTerrain.faceColors();
		long grid = MemoryUtil.nmemAllocChecked(GRID * GRID * 12L);
		for (int gz = 0; gz < GRID; gz++) {
			for (int gx = 0; gx < GRID; gx++) {
				int i = gz * GRID + gx;
				int height = data == null || data.heights[i] == FarChunk.NOTHING ? Integer.MIN_VALUE : data.heights[i], color = data == null ? 0 : data.colors[i];
				int side = data == null ? 0 : data.sides[i];
				int blockX = node.x * 16 + (gx - 1) * cell + cell / 2, blockZ = node.z * 16 + (gz - 1) * cell + cell / 2;
				FarChunk chunk = chunks.get(ChunkPos.asLong(blockX >> 4, blockZ >> 4));
				if (chunk != null && chunk.real()) {
					int at = chunk.side() / 2 * (chunk.side() + 1);
					if (chunk.heights()[at] != FarChunk.NOTHING) {
						height = chunk.heights()[at];
						color = chunk.colors()[at];
						side = chunk.sideColor(at);
					}
				}
				boolean inside = gx > 0 && gz > 0 && gx <= SIDE && gz <= SIDE;
				if (node.hole != null && Math.hypot(blockX / 16.0 - node.hole.x, blockZ / 16.0 - node.hole.z) < node.hole.radius) height = Integer.MIN_VALUE;
				MemoryUtil.memPutInt(grid + i * 4L, height);
				MemoryUtil.memPutInt(grid + (GRID * GRID + i) * 4L, color);
				MemoryUtil.memPutInt(grid + (2L * GRID * GRID + i) * 4L, side);
				if (inside && height != Integer.MIN_VALUE) {
					low = Math.min(low, height);
					high = Math.max(high, height);
				}
			}
		}
		if (high == Integer.MIN_VALUE) {
			MemoryUtil.nmemFree(grid);
			return new Built(node, 0, 0, null, 0, 0);
		}
		long raw = MemoryUtil.nmemAllocChecked(SIDE * SIDE * 20L * MeshPage.STRIDE);
		int vertices = Natives.buildFarTile(grid, SIDE, cell, raw, faceColors ? 1 : 0);
		MemoryUtil.nmemFree(grid);
		long out = MemoryUtil.nmemAllocChecked((long) vertices * MeshPage.STRIDE + vertices / 4);
		FaceGroups faces = FaceGroups.sort(raw, vertices, Math.floorMod(node.x * 16, GROUP_BLOCKS), 0, Math.floorMod(node.z * 16, GROUP_BLOCKS), out, MeshPage.STRIDE);
		MemoryUtil.nmemFree(raw);
		return new Built(node, LodVertices.convert(out, vertices, LodVertices.FAR_SCALE), vertices, faces, low - 2 * cell, high);
	}

	/** Dal thread di rendering, finche' c'e' tempo. */
	void upload(long until) {
		Built result;
		while (System.nanoTime() < until && (result = built.poll()) != null) {
			changed = true;
			Node node = result.node;
			node.building = false;
			node.ready = true;
			if (result.memory == 0) continue;
			node.faces = result.faces;
			node.slice = MeshPage.allocate(PAGES, LodVertices.format(), result.vertices, PAGE_VERTICES, false);
			MeshPage.uploadVertices(node.slice, result.memory);
			MemoryUtil.nmemFree(result.memory);
			node.bounds = new AABB(node.x * 16, result.low, node.z * 16, (node.x + node.size) * 16, result.high + 1, (node.z + node.size) * 16);
		}
	}

	void draw(DrawList list, Frustum frustum, Vec3 camera) {
		for (Node node : shown) {
			if (!frustum.isVisible(node.bounds)) continue;
			int originX = Math.floorDiv(node.x * 16, GROUP_BLOCKS) * GROUP_BLOCKS, originZ = Math.floorDiv(node.z * 16, GROUP_BLOCKS) * GROUP_BLOCKS;
			list.batch(node.slice.page(), originX, 0, originZ);
			node.faces.draw(list, node.slice.offset(), camera.x - originX, camera.y, camera.z - originZ, 1);
		}
	}

	void close(Executor mesher) {
		closed = true;
		wanted = new long[0];
		nodes.values().forEach(Node::delete);
		nodes.clear();
		target = new ArrayList<>();
		shown = new ArrayList<>();
		mesher.execute(() -> {
			Built result;
			while ((result = built.poll()) != null) MemoryUtil.nmemFree(result.memory);
		});
	}

	void load() {
		if (level == null || !Files.exists(file)) return;
		try (DataInputStream in = new DataInputStream(new BufferedInputStream(new InflaterInputStream(Files.newInputStream(file)), 1 << 16))) {
			int magic = in.readInt();
			if (magic != MAGIC && magic != MAGIC2) return;
			for (int left = in.readInt(); left > 0; left--) {
				long key = in.readLong();
				short[] heights = new short[GRID * GRID];
				int[] colors = new int[GRID * GRID], sides = new int[GRID * GRID];
				for (int i = 0; i < heights.length; i++) {
					heights[i] = in.readShort();
					colors[i] = in.readInt();
					sides[i] = magic == MAGIC2 ? in.readInt() : colors[i];
				}
				samples.put(key, new Samples(heights, colors, sides));
			}
		} catch (IOException e) {
			MagnesiumConfig.LOGGER.warn("Horizon file {} unreadable, it will be rebuilt: {}", file, e.toString());
		}
	}

	void save() {
		if (level == null || samples.isEmpty()) return;
		try {
			Files.createDirectories(file.getParent());
			Path temporary = file.resolveSibling(file.getFileName() + ".tmp");
			try (DataOutputStream out = new DataOutputStream(new BufferedOutputStream(new DeflaterOutputStream(Files.newOutputStream(temporary), new Deflater(Deflater.BEST_SPEED)), 1 << 16))) {
				Map<Long, Samples> copy = new HashMap<>(samples);
				out.writeInt(MAGIC2);
				out.writeInt(copy.size());
				for (Map.Entry<Long, Samples> entry : copy.entrySet()) {
					out.writeLong(entry.getKey());
					for (int i = 0; i < GRID * GRID; i++) {
						out.writeShort(entry.getValue().heights[i]);
						out.writeInt(entry.getValue().colors[i]);
						out.writeInt(entry.getValue().sides[i]);
					}
				}
			}
			Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING);
		} catch (IOException e) {
			MagnesiumConfig.LOGGER.warn("Cannot save the horizon to {}: {}", file, e.toString());
		}
	}

	String describe() {
		return String.format(java.util.Locale.ROOT, "horizon %d tiles, %d ready, %d left to generate, vertices %d", target.size(), target.stream().filter(node -> node.ready).count(),
				Math.max(0, wanted.length - next.get()), target.stream().filter(node -> node.slice != null).mapToLong(node -> node.slice.vertices()).sum());
	}
}
