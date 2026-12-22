package dev.magnesium.client.terrain;

import com.mojang.blaze3d.shaders.Uniform;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.chunk.ChunkRenderDispatcher;
import net.minecraft.util.Mth;
import org.lwjgl.system.MemoryUtil;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Vanilla disegna il terreno una sezione alla volta: per ognuna cambia una uniform, cambia buffer e lancia un
 * comando. Qui i vertici di tutte le sezioni stanno in poche pagine condivise, con le posizioni relative a una
 * regione di 256 blocchi, e ogni regione si disegna con un solo comando. Gli shader restano quelli del gioco.
 *
 * Lo strato traslucido va disegnato da lontano a vicino. Le regioni sono celle di una griglia, quindi basta
 * ordinarle per distanza e tenere, dentro ognuna, l'ordine di vanilla.
 *
 * L'elenco dei comandi si rifa' solo quando cambia qualcosa: le sezioni in vista, una sezione ricostruita o la
 * posizione della telecamera. Tutto gira sul thread di rendering.
 */
public final class TerrainArena {
	public static final int TRANSLUCENT = 3, TRIPWIRE = 4;
	public static final RenderType[] LAYERS = {RenderType.solid(), RenderType.cutoutMipped(), RenderType.cutout(), RenderType.translucent(), RenderType.tripwire()};

	private static final int PAGE_VERTICES = 1 << 20;
	static final int REGION_BITS = 8;
	/** Di quanti blocchi ci si puo' spostare prima di ricontrollare quali facce si vedono. */
	private static final double MOVE = 1;
	/** In piu' c'e' l'oscillazione della camminata, che sposta l'occhio ma non la posizione della telecamera. */
	private static final double MARGIN = MOVE * 2 + 1;

	/** Cambiata solo da /magnesium bench, che poi ricarica i chunk. */
	public static boolean enabled = true;
	/** Mentre si creano le sezioni i loro buffer non chiedono ancora niente al driver. */
	public static boolean creatingSections;

	private static final List<MeshPage> OPAQUE_PAGES = new ArrayList<>(), TRANSLUCENT_PAGES = new ArrayList<>();
	private static final Map<RegionKey, Region> REGIONS = new HashMap<>();

	/** I comandi di disegno visti da un certo punto: il giocatore, o il sole per le ombre degli shader. */
	private static final class View {
		final DrawList[] lists = {new DrawList(), new DrawList(), new DrawList(), new DrawList()};
		final boolean[] leftovers = new boolean[5];
		int version = -1;
		double x, y, z;
		/** Da quando l'elenco e' stato rifatto lo spazio liberato non serve piu' a nessuno. */
		boolean stale = true;

		boolean moved(double camX, double camY, double camZ) {
			return Math.abs(camX - x) > MOVE || Math.abs(camY - y) > MOVE || Math.abs(camZ - z) > MOVE;
		}
	}

	private static final View MAIN = new View(), SHADOW = new View();
	private static long releasedAt;
	/** Vale finche' si disegna la mappa delle ombre. */
	private static View current = MAIN;
	private static final List<Object> WITH_BLOCK_ENTITIES = new ArrayList<>();
	private static final List<MeshPage.Slice> FREED = new ArrayList<>();
	@SuppressWarnings("unchecked")
	private static final List<Region>[] QUEUES = new List[]{new ArrayList<>(), new ArrayList<>(), new ArrayList<>(), new ArrayList<>()};
	/** Mentre si carica ogni fotogramma porta sezioni nuove: compaiono insieme, con al massimo questo ritardo. */
	private static final long GATHER_INTERVAL = 8_000_000;
	private static long gatheredAt;

	/** Aumenta ogni volta che cambia il contenuto di una sezione; puo' succedere anche da un altro thread. */
	private static final AtomicInteger VERSION = new AtomicInteger();
	private static int visibleVersion;
	private static int gatheredVisible, gatheredSize;
	private static List<?> gatheredList;
	private TerrainArena() {
	}

	/** @param page null per lo strato traslucido, dove conta l'ordine e non la pagina */
	private record RegionKey(int x, int y, int z, VertexFormat format, MeshPage page) {
	}

	/** Origine di ogni regione per Rust, e la pagina in cui sta. */
	private static MeshPage[] regionPages = new MeshPage[0];
	private static long regionOrigins;
	private static int[] freeRegions = new int[0];
	private static int freeRegionCount, regionTop;

	private static int newRegion(RegionKey key) {
		int index;
		if (freeRegionCount > 0) index = freeRegions[--freeRegionCount];
		else {
			if (regionTop == regionPages.length) {
				int size = Math.max(256, regionTop * 2);
				regionPages = Arrays.copyOf(regionPages, size);
				freeRegions = Arrays.copyOf(freeRegions, size);
				regionOrigins = MemoryUtil.nmemReallocChecked(regionOrigins, size * 12L);
			}
			index = regionTop++;
		}
		regionPages[index] = key.page;
		MemoryUtil.memPutInt(regionOrigins + index * 12L, key.x << REGION_BITS);
		MemoryUtil.memPutInt(regionOrigins + index * 12L + 4, key.y << REGION_BITS);
		MemoryUtil.memPutInt(regionOrigins + index * 12L + 8, key.z << REGION_BITS);
		return index;
	}

	private static final class Region {
		final RegionKey key;
		final int index;
		int allocations;
		int distance;
		final Allocation[][] queued = new Allocation[4][16];
		final int[] size = new int[4];

		Region(RegionKey key) {
			this.key = key;
			index = newRegion(key);
		}

		void add(int layer, Allocation allocation) {
			if (size[layer] == queued[layer].length) queued[layer] = Arrays.copyOf(queued[layer], size[layer] * 2);
			queued[layer][size[layer]++] = allocation;
		}
	}

	public static final class Allocation {
		private final Region region;
		private final MeshPage.Slice slice;
		/** null se i quad non sono divisi per direzione */
		private final FaceGroups faces;

		private Allocation(Region region, MeshPage.Slice slice, FaceGroups faces) {
			this.region = region;
			this.slice = slice;
			this.faces = faces;
		}

		public void free() {
			changed();
			if (--region.allocations == 0) {
				REGIONS.remove(region.key);
				regionPages[region.index] = null;
				freeRegions[freeRegionCount++] = region.index;
			}
			// I comandi gia' pronti la usano ancora: lo spazio torna libero quando verranno rifatti
			FREED.add(slice);
		}

		/** Sta tutta in una grotta: il sole non la vede. */
		boolean isDark() {
			return faces != null && !faces.skyLit;
		}

		/** Nella tabella per Rust, vedi draws.rs. */
		void write(long mesh) {
			MemoryUtil.memPutInt(mesh, region.index);
			MemoryUtil.memPutInt(mesh + 4, slice.offset());
			if (faces != null) faces.write(mesh + 8);
			else for (int i = 0; i < 8; i++) MemoryUtil.memPutInt(mesh + 8 + i * 4L, i < 5 ? 0 : slice.vertices() / 4);
		}

		/** Il giocatore si e' spostato: cambia solo l'ordine dei quad. */
		public boolean uploadIndices(BufferBuilder.RenderedBuffer data) {
			BufferBuilder.DrawState state = data.drawState();
			if (slice.page().indexBuffer == 0 || state.sequentialIndex() || state.indexCount() != slice.vertices() / 4 * 6) return false;
			long indices = PreparedLayer.indices(data);
			MeshPage.uploadIndices(slice, indices, state.indexCount());
			MemoryUtil.nmemFree(indices);
			return true;
		}
	}

	/** Una sezione e' stata ricostruita, liberata o spostata. */
	public static void changed() {
		VERSION.incrementAndGet();
	}

	/** L'elenco delle sezioni in vista e' stato rifatto. */
	public static void visibleChanged() {
		visibleVersion++;
	}

	public static int version() {
		return VERSION.get();
	}

	public static int visibleVersion() {
		return visibleVersion;
	}

	/** Mette nell'arena uno strato gia' preparato e ne libera la copia. */
	public static Allocation upload(PreparedLayer layer) {
		changed();
		MeshPage.Slice slice = MeshPage.allocate(layer.translucent ? TRANSLUCENT_PAGES : OPAQUE_PAGES, layer.format, layer.vertices, layer.translucent ? PAGE_VERTICES / 4 : PAGE_VERTICES, layer.translucent);
		MeshPage.uploadVertices(slice, layer.data);
		if (layer.translucent) MeshPage.uploadIndices(slice, layer.indices, layer.vertices / 4 * 6);
		Region region = REGIONS.computeIfAbsent(new RegionKey(layer.regionX, layer.regionY, layer.regionZ, layer.format, layer.translucent ? null : slice.page()), Region::new);
		region.allocations++;
		Allocation result = new Allocation(region, slice, layer.faces);
		layer.free();
		return result;
	}

	/** Per il collaudo: quanti vertici ci sono in memoria. */
	public static long vertices() {
		long total = 0;
		for (List<MeshPage> pages : List.of(OPAQUE_PAGES, TRANSLUCENT_PAGES)) for (MeshPage page : pages) total += page.used();
		return total;
	}

	public static int layerOf(RenderType type) {
		for (int i = 0; i < LAYERS.length; i++) if (LAYERS[i] == type) return i;
		return -1;
	}

	/**
	 * Vanilla scorre tutte le sezioni visibili una volta per strato e per fotogramma. Qui una volta per tutti gli
	 * strati, e solo se dall'ultima volta e' cambiato qualcosa.
	 *
	 * @return true se a vanilla resta qualcosa da disegnare per questo strato
	 */
	public static boolean prepare(int layer, List<?> visible, double camX, double camY, double camZ) {
		// Le ombre sono gia' pronte, e quello che resta fuori dall'arena lo disegna ShadowTerrain
		if (current == SHADOW) return false;
		if (!isCurrent(visible) || MAIN.stale || MAIN.version != VERSION.get() && System.nanoTime() - gatheredAt > GATHER_INTERVAL || MAIN.moved(camX, camY, camZ)) gather(visible, camX, camY, camZ);
		return MAIN.leftovers[layer];
	}

	private static boolean isCurrent(List<?> visible) {
		return gatheredVisible == visibleVersion && gatheredList == visible && gatheredSize == visible.size();
	}

	/** @return le sole sezioni in vista con bauli e simili, o null se l'elenco non e' aggiornato */
	public static List<?> withBlockEntities(List<?> visible) {
		return isCurrent(visible) ? WITH_BLOCK_ENTITIES : null;
	}

	private static void gather(List<?> visible, double camX, double camY, double camZ) {
		gatheredAt = System.nanoTime();
		gatheredVisible = visibleVersion;
		gatheredList = visible;
		gatheredSize = visible.size();
		begin(MAIN, camX, camY, camZ);
		WITH_BLOCK_ENTITIES.clear();
		boolean table = SectionTable.isUsable();
		if (table) reserveSlots(visible.size());
		int count = 0;
		for (int i = 0, n = visible.size(); i < n; i++) {
			Object info = visible.get(i);
			ChunkRenderDispatcher.RenderChunk chunk = ((TerrainSection.Holder) info).magnesium$getChunk();
			if (table) {
				int slot = ((TerrainSection) chunk).magnesium$getSlot();
				if (slot < 0) continue;
				int flags = addSlot(MAIN, slot, count++);
				if ((flags & SectionTable.BLOCK_ENTITIES) != 0) WITH_BLOCK_ENTITIES.add(info);
				continue;
			}
			if (!chunk.getCompiledChunk().getRenderableBlockEntities().isEmpty()) WITH_BLOCK_ENTITIES.add(info);
			add(MAIN, chunk);
		}
		if (table) buildOpaque(MAIN, count, MARGIN);
		finish(MAIN, MARGIN);
	}

	private static long slots;
	private static int slotCapacity;

	private static void reserveSlots(int count) {
		if (count <= slotCapacity) return;
		slotCapacity = Math.max(8192, count * 2);
		slots = MemoryUtil.nmemReallocChecked(slots, slotCapacity * 4L);
	}

	/** Gli strati opachi li prepara Rust; qui resta quello traslucido, che va in ordine di distanza. */
	private static int addSlot(View view, int slot, int at) {
		MemoryUtil.memPutInt(slots + at * 4L, slot);
		int flags = SectionTable.flags(slot);
		if ((flags & 1 << TRANSLUCENT) != 0) {
			Allocation allocation = ((TerrainSection) SectionTable.chunk(slot)).magnesium$getBuffer(TRANSLUCENT).magnesium$getAllocation();
			if (allocation != null) {
				if (allocation.region.size[TRANSLUCENT] == 0) QUEUES[TRANSLUCENT].add(allocation.region);
				allocation.region.add(TRANSLUCENT, allocation);
			}
		}
		for (int left = flags >> SectionTable.LEFTOVER_SHIFT & 31; left != 0; left &= left - 1) view.leftovers[Integer.numberOfTrailingZeros(left)] = true;
		return flags;
	}

	private static void buildOpaque(View view, int count, double margin) {
		for (int layer = 0; layer < TRANSLUCENT; layer++) view.lists[layer].build(layer, slots, count, view.x, view.y, view.z, margin, regionOrigins, regionPages);
	}

	/** @param chosen le sezioni gia' scelte da Rust */
	static void gatherShadowSlots(long chosen, int count, double camX, double camY, double camZ) {
		begin(SHADOW, camX, camY, camZ);
		reserveSlots(count);
		for (int i = 0; i < count; i++) addSlot(SHADOW, MemoryUtil.memGetInt(chosen + i * 4L), i);
		for (int layer = 0; layer < TRANSLUCENT; layer++) {
			// Le facce piene girate dall'altra parte rispetto al sole stanno sempre dietro a quelle girate verso di lui:
			// nella mappa delle ombre non lasciano niente. Il sole e' lontanissimo nella sua direzione.
			// Le foglie e gli altri strati con i buchi le tengono: dai buchi si vedono.
			boolean front = layer == 0 && lightSigns != 0;
			SHADOW.lists[layer].build(layer, slots, count, front ? SHADOW.x + lightX * 1e9 : SHADOW.x, front ? SHADOW.y + lightY * 1e9 : SHADOW.y,
				front ? SHADOW.z + lightZ * 1e9 : SHADOW.z, front ? 0 : 1e30, regionOrigins, regionPages);
		}
		finish(SHADOW, Double.POSITIVE_INFINITY);
	}

	/** Per le prove: i quad degli strati opachi nell'ombra. */
	public static long shadowQuads() {
		long total = 0;
		for (int layer = 0; layer < TRANSLUCENT; layer++) total += SHADOW.lists[layer].quads();
		return total;
	}

	/** Verso il sole (o la luna), nel mondo. 0 in lightSigns: non si sa, si disegna tutto. */
	static double lightX, lightY, lightZ;
	static int lightSigns;

	static boolean isShadowStale() {
		return SHADOW.stale;
	}

	/** Dal punto di vista del sole: si vedono anche le facce girate dall'altra parte, quindi valgono tutte. */
	static void gatherShadow(List<ChunkRenderDispatcher.RenderChunk> sections, double camX, double camY, double camZ) {
		begin(SHADOW, camX, camY, camZ);
		for (int i = 0, n = sections.size(); i < n; i++) add(SHADOW, sections.get(i));
		finish(SHADOW, Double.POSITIVE_INFINITY);
	}

	static boolean isShadowCurrent(double camX, double camY, double camZ) {
		return !SHADOW.stale && SHADOW.version == VERSION.get() && !SHADOW.moved(camX, camY, camZ);
	}

	static boolean hasShadowMoved(double camX, double camY, double camZ) {
		return SHADOW.moved(camX, camY, camZ);
	}

	static void useShadow(boolean shadow) {
		current = shadow ? SHADOW : MAIN;
	}

	static boolean isShadow() {
		return current == SHADOW;
	}

	static boolean hasShadowLeftovers(int layer) {
		return SHADOW.leftovers[layer];
	}

	private static void begin(View view, double camX, double camY, double camZ) {
		view.version = VERSION.get();
		view.x = camX;
		view.y = camY;
		view.z = camZ;
		view.stale = false;
		SectionTable.update();
		Arrays.fill(view.leftovers, false);
		long now = System.nanoTime();
		// Non a ogni sezione rifatta: l'altra vista dovrebbe ricominciare ogni volta da capo
		if (FREED.isEmpty() || FREED.size() < 4096 && now - releasedAt < 200_000_000L) return;
		releasedAt = now;
		// I comandi dell'altra vista puntano ancora a questo spazio: prima di usarli vanno rifatti
		(view == MAIN ? SHADOW : MAIN).stale = true;
		for (MeshPage.Slice slice : FREED) MeshPage.release(slice.page().indexBuffer != 0 ? TRANSLUCENT_PAGES : OPAQUE_PAGES, slice);
		FREED.clear();
	}

	private static void add(View view, ChunkRenderDispatcher.RenderChunk chunk) {
		int layers = ((TerrainSection.Layers) chunk.getCompiledChunk()).magnesium$getLayers();
		if (layers == 0) return;
		TerrainSection section = (TerrainSection) chunk;
		for (int layer = 0; layer < 4; layer++) {
			if ((layers & 1 << layer) == 0) continue;
			Allocation allocation = section.magnesium$getBuffer(layer).magnesium$getAllocation();
			if (allocation == null) {
				view.leftovers[layer] = true;
				continue;
			}
			if (allocation.region.size[layer] == 0) QUEUES[layer].add(allocation.region);
			allocation.region.add(layer, allocation);
		}
		if ((layers & 1 << TRIPWIRE) != 0) view.leftovers[TRIPWIRE] = true;
	}

	private static void finish(View view, double margin) {
		double camX = view.x, camY = view.y, camZ = view.z;
		int cameraX = Mth.floor(camX) >> REGION_BITS, cameraY = Mth.floor(camY) >> REGION_BITS, cameraZ = Mth.floor(camZ) >> REGION_BITS;
		// Quelli opachi sono gia' pronti se li ha fatti Rust
		for (int layer = SectionTable.isUsable() ? TRANSLUCENT : 0; layer < 4; layer++) {
			DrawList list = view.lists[layer];
			list.begin();
			if (layer == TRANSLUCENT) {
				for (Region region : QUEUES[layer]) region.distance = Math.abs(region.key.x - cameraX) + Math.abs(region.key.y - cameraY) + Math.abs(region.key.z - cameraZ);
				QUEUES[layer].sort(Comparator.comparingInt(region -> -region.distance));
			}
			for (Region region : QUEUES[layer]) {
				int x = region.key.x << REGION_BITS, y = region.key.y << REGION_BITS, z = region.key.z << REGION_BITS;
				Allocation[] queued = region.queued[layer];
				int size = region.size[layer];
				if (layer == TRANSLUCENT) {
					// Dal fondo, come vanilla. Se cambia pagina si spezza il comando, mai l'ordine.
					for (int i = size - 1; i >= 0; i--) {
						MeshPage.Slice slice = queued[i].slice;
						list.batch(slice.page(), x, y, z);
						list.add(slice.vertices() / 4, slice.offset() / 4 * 6, slice.offset());
					}
				} else {
					list.batch(region.key.page, x, y, z);
					for (int i = 0; i < size; i++) {
						Allocation allocation = queued[i];
						if (allocation.faces == null) list.add(allocation.slice.vertices() / 4, 0, allocation.slice.offset());
						else allocation.faces.draw(list, allocation.slice.offset(), camX - x, camY - y, camZ - z, margin);
					}
				}
				region.size[layer] = 0;
			}
			QUEUES[layer].clear();
			list.end();
		}
	}

	public static void flush(int layer, Uniform chunkOffset, double camX, double camY, double camZ) {
		DrawList list = layer == TRIPWIRE ? null : current.lists[layer];
		if (list == null || list.isEmpty()) return;
		BufferUploader.invalidate();
		list.draw(chunkOffset, camX, camY, camZ);
	}
}
