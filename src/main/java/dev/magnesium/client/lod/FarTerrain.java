package dev.magnesium.client.lod;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.shaders.FogShape;
import com.mojang.blaze3d.shaders.Uniform;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.VertexBuffer;
import dev.magnesium.MagnesiumConfig;
import dev.magnesium.client.Benchmark;
import dev.magnesium.client.ShaderPacks;
import dev.magnesium.shaders.compat.dh.DHCompat;
import dev.magnesium.startup.ShaderEngine;
import dev.magnesium.client.terrain.DrawList;
import dev.magnesium.client.terrain.TerrainArena;
import dev.magnesium.mixin.client.lod.LevelRendererAccessor;
import dev.magnesium.mixin.client.lod.ViewAreaInvoker;
import dev.magnesium.natives.Natives;
import it.unimi.dsi.fastutil.longs.Long2ByteOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayFIFOQueue;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.client.renderer.chunk.ChunkRenderDispatcher;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.GameShuttingDownEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.level.ChunkEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.loading.FMLPaths;
import org.joml.Matrix4f;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.IntStream;

/**
 * Il terreno oltre la distanza di visualizzazione, semplificato in colonne.
 * I chunk gia' visti vengono ricordati; in giocatore singolo quelli mai visti si ricavano dal generatore, senza
 * crearli davvero. Si disegna prima di tutto il resto, con una profondita' sua, e si spegne dove c'e' gia' il
 * terreno vero.
 */
@Mod.EventBusSubscriber(modid = "magnesium", value = Dist.CLIENT)
public final class FarTerrain {
	public static final int MAX_DISTANCE = 1024;
	/** Fin qui caselle di 8 chunk con il loro dettaglio; oltre, gli anelli di FarHorizon. */
	private static final int INNER = 128;
	private static final int THREADS = Math.max(1, Math.min(6, Runtime.getRuntime().availableProcessors() / 3));

	private static int distance = Math.min(MAX_DISTANCE, MagnesiumConfig.getInt("distant_terrain", 0));
	/** Da 0 a 10, cioe' dallo 0% al 100%: a 0 le celle sono grosse appena finisce il mondo vero, a 10 sono da un blocco. */
	public static final int MAX_DETAIL = 10;
	/** Dove finiscono i chunk veri, in chunk. */
	private static volatile int nearChunks = 12;
	private static volatile int detail = Math.max(0, Math.min(MAX_DETAIL, MagnesiumConfig.getInt("distant_terrain_quality", 2)));
	/** Le pareti del terreno lontano hanno il colore dei lati dei blocchi invece di quello in cima. */
	private static volatile boolean faceColors = MagnesiumConfig.enabled("distant_terrain_face_colors");
	/** Raggi, in chunk oltre il mondo vero, delle celle da 1, 2, 4 e 8 blocchi: si ricalcolano quando cambia qualcosa. */
	private static volatile int[] radii = {0, 0, 0, 6};
	private static Boolean supported;
	private static final boolean OTHER_RENDERER = otherRenderer();
	/** Gli shader disegnano il mondo con regole loro: finche' ce n'e' uno attivo il terreno lontano riposa. */
	private static boolean shaders;

	private static World world;
	private static final ExecutorService MESHER = Executors.newFixedThreadPool(Runtime.getRuntime().availableProcessors() < 8 ? 1 : 3, task -> thread(task, "Magnesium distant terrain mesher"));
	private static final ExecutorService DISK = Executors.newSingleThreadExecutor(task -> thread(task, "Magnesium distant terrain storage"));
	private static DynamicTexture white;
	private static boolean fogExtended, shuttingDown;

	/** I comandi restano validi finche' non cambiano la vista o una casella. */
	private static final DrawList LIST = new DrawList(), HORIZON = new DrawList();
	private static final Matrix4f listView = new Matrix4f(), listProjection = new Matrix4f();
	private static Vec3 listCamera = Vec3.ZERO;
	private static boolean listDirty = true;

	private FarTerrain() {
	}

	private static Thread thread(Runnable task, String name) {
		Thread thread = new Thread(task, name);
		thread.setDaemon(true);
		// Il minimo su Windows vuol dire mai, finche' il mondo vero tiene occupati tutti i core
		thread.setPriority(3);
		return thread;
	}

	private record Built(World world, FarTile tile, FarTile.Mesh mesh, int cell, long hidden, int dataVersion, boolean faceColors) {
	}

	/** Tutto cio' che appartiene a una dimensione: si butta via in blocco quando si cambia. */
	private static final class World {
		final ClientLevel level;
		final ServerLevel server;
		final Path file;
		final Map<Long, FarChunk> chunks = new ConcurrentHashMap<>();
		final Map<Long, AtomicInteger> versions = new ConcurrentHashMap<>();
		final Long2ObjectOpenHashMap<FarTile> tiles = new Long2ObjectOpenHashMap<>();
		final ConcurrentLinkedQueue<Built> built = new ConcurrentLinkedQueue<>();
		// Quanti dei 9 chunk attorno sono caricati
		final Long2ByteOpenHashMap neighbours = new Long2ByteOpenHashMap();
		final LongOpenHashSet present = new LongOpenHashSet();
		final LongArrayFIFOQueue toCapture = new LongArrayFIFOQueue();
		volatile boolean closed, loaded;
		final boolean forShaders = LodVertices.forShaders;
		int ticks, usedDetail = -1, usedInner;
		int tileOrderRadius = -1;
		int[][] tileOrder;
		int maskVersion = -1, maskX, maskY, maskZ, maskDistance;
		/** Quando e' arrivato l'ultimo chunk vero. */
		volatile long lastLoad = System.nanoTime();
		volatile int centerX, centerZ, radius;
		volatile long[] order = new long[0], refineOrder = new long[0];
		int refineNear = -1;
		final AtomicInteger cursor = new AtomicInteger();
		final FarSource.Memory memory = new FarSource.Memory();
		final FarHorizon horizon;

		World(ClientLevel level) {
			this.level = level;
			Minecraft minecraft = Minecraft.getInstance();
			IntegratedServer integrated = minecraft.getSingleplayerServer();
			server = integrated == null ? null : integrated.getLevel(level.dimension());
			String name = level.dimension().location().toString().replaceAll("[^a-zA-Z0-9_.-]", "_") + ".bin";
			if (integrated != null) file = integrated.getWorldPath(LevelResource.ROOT).resolve("magnesium").resolve(name).normalize();
			else {
				String host = minecraft.getCurrentServer() == null ? "unknown" : minecraft.getCurrentServer().ip.replaceAll("[^a-zA-Z0-9_.-]", "_");
				file = FMLPaths.GAMEDIR.get().resolve(".magnesium").resolve("servers").resolve(host).resolve(name);
			}
			horizon = new FarHorizon(server, memory, chunks, file.resolveSibling(name.replace(".bin", "_horizon.bin")));
			// Acceso a meta' partita (cursore, shader spenti): i chunk gia' arrivati non si annunciano di nuovo
			if (minecraft.player != null) {
				ChunkPos center = minecraft.player.chunkPosition();
				int around = minecraft.options.getEffectiveRenderDistance() + 3;
				for (int dx = -around; dx <= around; dx++)
					for (int dz = -around; dz <= around; dz++)
						if (level.getChunkSource().getChunk(center.x + dx, center.z + dz, false) != null) onLoad(center.x + dx, center.z + dz);
			}
			DISK.execute(() -> {
				FarStorage.load(file, chunks);
				horizon.load();
				// I riquadri letti dal disco vanno creati, non solo aggiornati
				for (long pos : chunks.keySet()) version(ChunkPos.asLong(ChunkPos.getX(pos) >> 3, ChunkPos.getZ(pos) >> 3)).incrementAndGet();
				loaded = true;
			});
			if (server != null) for (int i = 0; i < THREADS; i++) {
				// Finche' arrivano chunk veri la CPU serve anche a quelli: qui continua meta' dei thread
				boolean helper = i > THREADS / 2;
				thread(() -> generate(helper), "Magnesium distant terrain " + i).start();
			}
		}

		AtomicInteger version(long tile) {
			return versions.computeIfAbsent(tile, key -> new AtomicInteger());
		}

		void put(long pos, FarChunk chunk) {
			chunks.put(pos, chunk);
			int x = ChunkPos.getX(pos), z = ChunkPos.getZ(pos);
			version(ChunkPos.asLong(x >> 3, z >> 3)).incrementAndGet();
		}

		/** Quanto dettaglio serve a questa distanza, in blocchi per cella. */
		static int cellAt(double chunks) {
			int[] limits = radii;
			chunks -= nearChunks;
			return chunks < limits[0] ? 1 : chunks < limits[1] ? 2 : chunks < limits[2] ? 4 : chunks < limits[3] ? 8 : 16;
		}

		void setCenter(int x, int z, int newRadius) {
			if (radius != newRadius || refineNear != nearChunks) {
				refineNear = nearChunks;
				List<long[]> offsets = new ArrayList<>();
				for (int dx = -newRadius; dx <= newRadius; dx++)
					for (int dz = -newRadius; dz <= newRadius; dz++)
						if (dx * dx + dz * dz <= newRadius * newRadius) offsets.add(new long[]{dx * dx + dz * dz, ChunkPos.asLong(dx, dz)});
				offsets.sort(Comparator.comparingLong(entry -> entry[0]));
				order = offsets.stream().mapToLong(entry -> entry[1]).toArray();
				// Il dettaglio prima dove restera': piu' vicino stanno arrivando i chunk veri, e sarebbe lavoro buttato
				long edge = Math.max(0, refineNear - 1), limit = edge * edge;
				offsets.sort(Comparator.comparing((long[] entry) -> entry[0] < limit).thenComparingLong(entry -> entry[0]));
				refineOrder = offsets.stream().mapToLong(entry -> entry[1]).toArray();
			} else if (Math.abs(x - centerX) < 4 && Math.abs(z - centerZ) < 4) return;
			radius = newRadius;
			centerX = x;
			centerZ = z;
			cursor.set(0);
		}

		/** Ogni thread prende il prossimo chunk mancante, dal piu' vicino al piu' lontano. */
		void generate(boolean helper) {
			try {
				while (!closed) {
					if (helper && System.nanoTime() - lastLoad < 1_500_000_000L) {
						Thread.sleep(50);
						continue;
					}
					long[] offsets = order, refined = refineOrder;
					// Prima il cerchio vicino, poi l'orizzonte, poi i dettagli
					if (loaded && cursor.get() >= offsets.length && horizon.generateNext()) continue;
					int i = loaded ? cursor.getAndIncrement() : Integer.MAX_VALUE;
					// Primo giro: tutto l'orizzonte, grossolano. Secondo: il dettaglio che serve a ogni distanza.
					boolean refine = i >= offsets.length;
					if (refine) i -= offsets.length;
					if (i >= offsets.length || i < 0) {
						if (loaded) cursor.set(offsets.length * 2);
						Thread.sleep(100);
						continue;
					}
					if (refine && i < refined.length) offsets = refined;
					int dx = ChunkPos.getX(offsets[i]), dz = ChunkPos.getZ(offsets[i]);
					int step = refine ? cellAt(Math.sqrt(dx * dx + dz * dz) - FarTile.CHUNKS) : 16;
					long pos = ChunkPos.asLong(centerX + dx, centerZ + dz);
					FarChunk known = chunks.get(pos);
					if (known != null && (known.real() || known.step() <= step)) continue;
					FarChunk chunk = FarSource.fromGenerator(server, memory, ChunkPos.getX(pos), ChunkPos.getZ(pos), step);
					FarChunk current = chunks.get(pos);
					if (!closed && (current == null || !current.real())) put(pos, chunk);
				}
			} catch (InterruptedException e) {
				Thread.currentThread().interrupt();
			} catch (Throwable e) {
				// Un generatore di un'altra mod potrebbe non gradire: meglio senza terreno lontano che un crash
				if (!closed) MagnesiumConfig.LOGGER.warn("Distant terrain generation stopped", e);
			}
		}

		void onLoad(int x, int z) {
			lastLoad = System.nanoTime();
			toCapture.enqueue(ChunkPos.asLong(x, z));
			if (!present.add(ChunkPos.asLong(x, z))) return;
			for (int dx = -1; dx <= 1; dx++) {
				for (int dz = -1; dz <= 1; dz++) {
					long pos = ChunkPos.asLong(x + dx, z + dz);
					neighbours.addTo(pos, (byte) 1);
				}
			}
		}

		void onUnload(int x, int z) {
			if (!present.remove(ChunkPos.asLong(x, z))) return;
			for (int dx = -1; dx <= 1; dx++) {
				for (int dz = -1; dz <= 1; dz++) {
					long pos = ChunkPos.asLong(x + dx, z + dz);
					if (neighbours.addTo(pos, (byte) -1) <= 1) neighbours.remove(pos);
				}
			}
		}

		long hiddenChunks(int tileX, int tileZ, int chunkX, int chunkZ, int renderDistance, ViewAreaInvoker sections) {
			long hidden = 0;
			for (int i = 0; i < 64; i++) {
				int x = tileX * 8 + (i & 7), z = tileZ * 8 + (i >> 3);
				if (Math.abs(x - chunkX) > renderDistance || Math.abs(z - chunkZ) > renderDistance) continue;
				long pos = ChunkPos.asLong(x, z);
				if (isDrawn(pos, x, z, sections)) hidden |= 1L << i;
			}
			return hidden;
		}

		/** La sezione con la superficie e' stata costruita: da adesso il terreno vero c'e'. */
		private boolean isDrawn(long pos, int x, int z, ViewAreaInvoker sections) {
			FarChunk chunk = chunks.get(pos);
			if (sections == null || neighbours.get(pos) < 9 || chunk == null || !chunk.real()) return false;
			int height = chunk.heights()[5];
			if (height != FarChunk.NOTHING) {
				// Vanilla non disegna oltre la distanza visiva nemmeno in verticale: da molto in alto il suolo vero sparisce
				Minecraft minecraft = Minecraft.getInstance();
				double cameraY = minecraft.gameRenderer.getMainCamera().getPosition().y;
				if (Math.abs(cameraY - (height - 1 & ~15)) > minecraft.options.getEffectiveRenderDistance() * 16 - 24) return false;
				if (OTHER_RENDERER) {
					// Loro disegnano in cerchio, dal bordo piu' vicino della sezione: gli angoli del quadrato restano vuoti
					Vec3 camera = minecraft.gameRenderer.getMainCamera().getPosition();
					double dx = Math.max(0, Math.abs(camera.x - (x * 16 + 8)) - 8), dz = Math.max(0, Math.abs(camera.z - (z * 16 + 8)) - 8);
					int reach = minecraft.options.getEffectiveRenderDistance() * 16 - 4;
					return dx * dx + dz * dz < reach * reach && minecraft.levelRenderer.isChunkCompiled(new BlockPos(x << 4, height - 1, z << 4));
				}
				ChunkRenderDispatcher.RenderChunk section = sections.magnesium$getRenderChunkAt(new BlockPos(x << 4, height - 1, z << 4));
				// Le sezioni vengono riusate altrove o azzerate (F3+A, opzioni): vale solo se e' ancora questa
				if (section == null || section.getOrigin().getX() != x << 4 || section.getOrigin().getZ() != z << 4
						|| section.getCompiledChunk() == ChunkRenderDispatcher.CompiledChunk.UNCOMPILED) return false;
			}
			return true;
		}

		void update() {
			Minecraft minecraft = Minecraft.getInstance();
			int chunkX = minecraft.player.chunkPosition().x, chunkZ = minecraft.player.chunkPosition().z;
			int renderDistance = minecraft.options.getEffectiveRenderDistance();
			int inner = Math.min(distance, INNER);
			setCenter(chunkX, chunkZ, inner);
			if (loaded) horizon.update(chunkX, chunkZ, inner, distance, 1 + detail * 4 / MAX_DETAIL, MESHER);
			long now = System.nanoTime();

			if (usedDetail != detail || nearChunks != renderDistance || usedInner != inner) {
				usedDetail = detail;
				usedInner = inner;
				nearChunks = renderDistance;
				radii = radii(detail, Math.max(8, inner - renderDistance));
				cursor.set(0);
				// I chunk veri attorno si rileggono con il dettaglio nuovo
				int loaded = minecraft.options.getEffectiveRenderDistance() + 1;
				for (int dx = -loaded; dx <= loaded; dx++)
					for (int dz = -loaded; dz <= loaded; dz++) toCapture.enqueue(ChunkPos.asLong(chunkX + dx, chunkZ + dz));
			}

			for (int i = 0; i < 64 && !toCapture.isEmpty() && System.nanoTime() - now < 400_000; i++) {
				long pos = toCapture.dequeueLong();
				LevelChunk chunk = level.getChunkSource().getChunk(ChunkPos.getX(pos), ChunkPos.getZ(pos), false);
				if (chunk != null) put(pos, FarSource.fromChunk(chunk, captureStep()));
			}

			// Scorrere tutti i riquadri a ogni tick non serve
			if (ticks++ % 3 != 0) return;
			// Quali chunk veri si vedono si ricontrolla solo se qualcosa e' cambiato
			int sectionsVersion = TerrainArena.version(), cameraY = Mth.floor(minecraft.gameRenderer.getMainCamera().getPosition().y) >> 3;
			boolean checkHidden = TerrainArena.version() == 0 || sectionsVersion != maskVersion || chunkX != maskX || chunkZ != maskZ || cameraY != maskY || renderDistance != maskDistance;
			maskVersion = sectionsVersion;
			maskX = chunkX;
			maskY = cameraY;
			maskZ = chunkZ;
			maskDistance = renderDistance;
			int tileRadius = inner / FarTile.CHUNKS + 1, centerTileX = chunkX >> 3, centerTileZ = chunkZ >> 3;
			int started = 0;
			ViewAreaInvoker sections = (ViewAreaInvoker) ((LevelRendererAccessor) minecraft.levelRenderer).magnesium$getViewArea();
			if (tileOrderRadius != tileRadius) {
				tileOrderRadius = tileRadius;
				tileOrder = IntStream.rangeClosed(-tileRadius, tileRadius).boxed().flatMap(dx -> IntStream.rangeClosed(-tileRadius, tileRadius).mapToObj(dz -> new int[]{dx, dz}))
						.sorted(Comparator.comparingInt(tile -> tile[0] * tile[0] + tile[1] * tile[1])).toArray(int[][]::new);
			}
			// Due giri, sempre dalle piu' vicine: prima i posti ancora vuoti, poi le caselle da aggiornare
			for (int round = 0; round < 2; round++) {
				for (int[] offset : tileOrder) {
					int x = centerTileX + offset[0], z = centerTileZ + offset[1];
					double away = Math.hypot(x * 8 + 4 - chunkX, z * 8 + 4 - chunkZ);
					if (away > inner + 4) continue;
					long key = ChunkPos.asLong(x, z);
					AtomicInteger current = versions.get(key);
					if (current == null) continue;
					FarTile tile = tiles.get(key);
					if (tile == null) tiles.put(key, tile = new FarTile(x, z));
					if (round == 0 && (tile.vertices != 0 || tile.building || tile.builtAt != 0)) continue;
					if (tile.building || started >= 24) {
						maskVersion = -1;
						continue;
					}

					long hidden = !checkHidden ? tile.hidden : away < renderDistance * 1.5 + 12 ? hiddenChunks(x, z, chunkX, chunkZ, renderDistance, sections) : 0;
					// Vicino al terreno vero serve il dettaglio pieno, altrimenti le celle attraverserebbero il bordo
					int cell = hidden != 0 ? Math.min(4, cellAt(away)) : cellAt(away);
					int version = current.get();
					boolean colors = faceColors;
					boolean shape = tile.cell != cell || tile.hidden != hidden || tile.faceColors != colors;
					if (!shape && (tile.dataVersion == version || now - tile.builtAt < 1_000_000_000L)) continue;

					tile.building = true;
					started++;
					FarTile target = tile;
					MESHER.execute(() -> {
						FarTile.Mesh mesh = closed ? null : FarTile.build(x, z, cell, hidden, chunks::get, colors);
						built.add(new Built(this, target, mesh, cell, hidden, version, colors));
					});
				}
			}

			for (Iterator<FarTile> iterator = tiles.values().iterator(); iterator.hasNext(); ) {
				FarTile tile = iterator.next();
				// La lista dei comandi non deve puntare a spazio gia' liberato
				if (!tile.building && Math.hypot(tile.x * 8 + 4 - chunkX, tile.z * 8 + 4 - chunkZ) > inner + 16) {
					tile.delete();
					listDirty = true;
					iterator.remove();
				}
			}
		}

		private long lastUpload;

		void upload() {
			// Un decimo di fotogramma, cosi' anche con pochi FPS il terreno tiene il passo
			long now = System.nanoTime(), budget = Math.max(1_000_000L, Math.min(15_000_000L, (now - lastUpload) / 10));
			lastUpload = now;
			horizon.upload(now + budget / 2);
			Built result;
			while (System.nanoTime() < now + budget && (result = built.poll()) != null) {
				FarTile tile = result.tile;
				tile.building = false;
				tile.cell = result.cell;
				tile.faceColors = result.faceColors;
				tile.hidden = result.hidden;
				tile.dataVersion = result.dataVersion;
				tile.builtAt = System.nanoTime();
				listDirty = true;
				if (result.mesh == null) tile.delete();
				else {
					tile.upload(result.mesh);
					result.mesh.free();
				}
			}
		}

		void close() {
			closed = true;
			listDirty = true;
			tiles.values().forEach(FarTile::delete);
			tiles.clear();
			MESHER.execute(() -> {
				Built result;
				while ((result = built.poll()) != null) if (result.mesh != null) result.mesh.free();
			});
			horizon.close(MESHER);
			if (!loaded) return;
			Runnable save = () -> {
				FarStorage.save(file, chunks);
				horizon.save();
			};
			if (shuttingDown) save.run();
			else DISK.execute(save);
		}
	}

	public static int getDistance() {
		return distance;
	}

	public static void setDistance(int chunks) {
		if (chunks == distance) return;
		boolean switched = (chunks == 0) != (distance == 0);
		distance = chunks;
		MagnesiumConfig.set("distant_terrain", Integer.toString(chunks));
		// Il pacchetto di shader va riletto: le sue parti per il terreno lontano si accendono o si spengono
		if (switched && ShaderEngine.ENABLED && ShaderPacks.active()) {
			try {
				dev.magnesium.shaders.Iris.reload();
			} catch (java.io.IOException e) {
				MagnesiumConfig.LOGGER.warn("Could not reload the shader pack", e);
			}
		}
	}

	/** Per le prove: quanti vertici, quanti chunk pronti e quanti con tutto il dettaglio richiesto. */
	public static String statistics() {
		if (world == null) return "off";
		long vertices = 0, fine = 0;
		for (FarTile tile : world.tiles.values()) vertices += tile.vertices;
		for (FarChunk chunk : world.chunks.values()) if (chunk.step() <= 1) fine++;
		return vertices + " vertices, " + world.chunks.size() + " chunks, " + fine + " fine, " + world.built.size() + " waiting";
	}

	public static int getDetail() {
		return detail;
	}

	public static void setDetail(int level) {
		if (level == detail) return;
		detail = level;
		MagnesiumConfig.set("distant_terrain_quality", Integer.toString(level));
	}

	public static boolean faceColors() {
		return faceColors;
	}

	public static void setFaceColors(boolean value) {
		if (value == faceColors) return;
		faceColors = value;
		MagnesiumConfig.set("distant_terrain_face_colors", Boolean.toString(value));
	}

	/**
	 * Quanto arriva ogni misura di cella, su `span` chunk di terreno lontano. A 0 come sempre (grosse subito, da 8 per
	 * qualche chunk), al massimo tutto a un blocco per cella: nessuna riduzione. In mezzo le misure crescono insieme.
	 */
	static int[] radii(int level, int span) {
		if (level >= MAX_DETAIL) {
			// Oltre i 64 chunk un blocco e' grande meno di due pixel: con celle da 2 non si vede differenza
			return new int[]{Math.min(span + 1, Math.max(8, 64 - nearChunks)), span + 1, span + 1, span + 1};
		}
		double t = (double) level / MAX_DETAIL;
		return new int[]{(int) (span * Math.pow(t, 3)), (int) (span * t * t), (int) (span * Math.pow(t, 1.3)), Math.max(6, (int) (span * Math.pow(t, 0.7)))};
	}

	private static int captureStep() {
		int[] limits = radii;
		return limits[0] > 0 ? 1 : limits[1] > 0 ? 2 : 4;
	}

	/** Embeddium e simili costruiscono i chunk a modo loro: se uno e' pronto lo si chiede a LevelRenderer. */
	private static boolean otherRenderer() {
		return loaded("embeddium") || loaded("rubidium") || loaded("sodium") || loaded("xenon");
	}

	/** Vale anche prima che la lista delle mod sia pronta: gli shader chiedono del terreno lontano molto presto. */
	private static boolean loaded(String id) {
		return net.minecraftforge.fml.loading.FMLLoader.getLoadingModList().getModFileById(id) != null;
	}

	public static boolean isSupported() {
		if (supported == null) {
			supported = Natives.AVAILABLE && !loaded("optifine") && !loaded("distanthorizons");
			if (supported && loaded("embeddium")) SodiumOptions.register();
		}
		return supported;
	}

	/** Con gli shader del motore interno il terreno lontano lo disegna il pacchetto, se ha un programma per lui. */
	public static boolean wantsShaderVersion() {
		return ShaderEngine.ENABLED && distance > 0 && isSupported();
	}

	private static boolean isActive() {
		return world != null && !Benchmark.isRunning() && world.forShaders == ShaderPacks.active() && distance > Minecraft.getInstance().options.getEffectiveRenderDistance();
	}

	@SubscribeEvent
	public static void onTick(TickEvent.ClientTickEvent event) {
		if (event.phase != TickEvent.Phase.END || !isSupported()) return;
		Minecraft minecraft = Minecraft.getInstance();
		shaders = ShaderPacks.active();
		sync(minecraft.level);
		if (world != null && minecraft.player != null && distance > 0) world.update();
	}

	private static void sync(ClientLevel level) {
		boolean forShaders = shaders && FarShaders.isReady();
		ClientLevel wanted = level != null && distance > 0 && (!shaders || forShaders) && level.dimensionType().hasSkyLight() && !level.dimensionType().hasCeiling() ? level : null;
		if ((world == null ? null : world.level) == wanted && (world == null || world.forShaders == forShaders)) return;
		LodVertices.forShaders = forShaders;
		if (world != null) world.close();
		world = wanted == null ? null : new World(wanted);
	}

	@SubscribeEvent
	public static void onLevelUnload(LevelEvent.Unload event) {
		if (world != null && event.getLevel() == world.level) {
			world.close();
			world = null;
		}
	}

	/** Arriva prima che il mondo venga chiuso: da qui in poi si salva subito, senza un thread a parte. */
	@SubscribeEvent
	public static void onShutdown(GameShuttingDownEvent event) {
		shuttingDown = true;
	}

	@SubscribeEvent
	public static void onChunkLoad(ChunkEvent.Load event) {
		if (event.getLevel() instanceof ClientLevel level && isSupported()) {
			sync(level);
			if (world != null) world.onLoad(event.getChunk().getPos().x, event.getChunk().getPos().z);
		}
	}

	@SubscribeEvent
	public static void onChunkUnload(ChunkEvent.Unload event) {
		if (world == null || event.getLevel() != world.level) return;
		ChunkPos pos = event.getChunk().getPos();
		world.onUnload(pos.x, pos.z);
		// Con le ultime modifiche del giocatore
		if (event.getChunk() instanceof LevelChunk chunk) world.put(pos.toLong(), FarSource.fromChunk(chunk, captureStep()));
	}

	/** Dopo che il gioco ha deciso la nebbia del terreno: se e' quella normale di fine visuale, la si sposta in fondo. */
	public static void extendFog(float vanillaEnd) {
		fogExtended = isActive() && RenderSystem.getShaderFogShape() == FogShape.CYLINDER && RenderSystem.getShaderFogEnd() == vanillaEnd;
		if (!fogExtended) return;
		float end = distance * 16;
		RenderSystem.setShaderFogStart(end * 0.6F);
		RenderSystem.setShaderFogEnd(end);
	}

	public static void render(Matrix4f view, Matrix4f projection, Vec3 camera, float vanillaFar) {
		if (world != null) world.upload();
		if (ShaderPacks.active() && ShaderEngine.ENABLED) {
			FarShaders.render(view, camera, isActive() && !world.tiles.isEmpty() ? () -> prepareLists(view, camera, DHCompat.getProjection(), DHCompat.getProjection()) : null, new DrawList[]{HORIZON, LIST});
			return;
		}
		if (!fogExtended || !isActive() || world.tiles.isEmpty()) return;

		Matrix4f farProjection = withDepthRange(projection, vanillaFar, 8, Math.min(distance, INNER) * 16 * 1.5F);
		// L'orizzonte comincia molto piu' in la': con un piano vicino lontano la profondita' resta precisa fino in fondo
		Matrix4f horizonProjection = withDepthRange(projection, vanillaFar, INNER * 4, distance * 16 * 1.5F);
		prepareLists(view, camera, farProjection, horizonProjection);
		if (LIST.isEmpty() && HORIZON.isEmpty()) return;
		drawPlain(view, camera, farProjection, horizonProjection);
	}

	private static void prepareLists(Matrix4f view, Vec3 camera, Matrix4f farProjection, Matrix4f horizonProjection) {
		if (listDirty || world.horizon.dirty || !camera.equals(listCamera) || !view.equals(listView) || !farProjection.equals(listProjection)) {
			listDirty = world.horizon.dirty = false;
			listCamera = camera;
			listView.set(view);
			listProjection.set(farProjection);
			Frustum frustum = new Frustum(view, farProjection);
			frustum.prepare(camera.x, camera.y, camera.z);
			LIST.begin();
			for (FarTile tile : world.tiles.values())
				if (tile.vertices != 0 && frustum.isVisible(tile.bounds)) tile.draw(LIST, camera);
			LIST.end();
			HORIZON.begin();
			if (distance > INNER) {
				frustum = new Frustum(view, horizonProjection);
				frustum.prepare(camera.x, camera.y, camera.z);
				world.horizon.draw(HORIZON, frustum, camera);
			}
			HORIZON.end();
		}
	}

	/** I vertici compatti sono numeri interi: la matrice li riporta alla misura vera. */
	private static Matrix4f scaled(Matrix4f view, float scale) {
		return new Matrix4f(view).scale(1 / scale, 1 / 16F, 1 / scale);
	}

	private static DrawList.Origin origin(Uniform offset, float scale) {
		return (x, y, z) -> {
			offset.set(x * scale - 16, (y - 1024) * 16, z * scale - 16);
			offset.upload();
		};
	}

	private static void drawPlain(Matrix4f view, Vec3 camera, Matrix4f farProjection, Matrix4f horizonProjection) {

		RenderType.solid().setupRenderState();
		if (white == null) {
			NativeImage image = new NativeImage(1, 1, false);
			image.setPixelRGBA(0, 0, -1);
			white = new DynamicTexture(image);
		}
		RenderSystem.setShaderTexture(0, white.getId());
		ShaderInstance shader = RenderSystem.getShader();
		for (int i = 0; i < 3; i++) shader.setSampler("Sampler" + i, RenderSystem.getShaderTexture(i));
		shader.MODEL_VIEW_MATRIX.set(HORIZON.isEmpty() ? scaled(view, LodVertices.NEAR_SCALE) : scaled(view, LodVertices.FAR_SCALE));
		shader.PROJECTION_MATRIX.set(HORIZON.isEmpty() ? farProjection : horizonProjection);
		shader.COLOR_MODULATOR.set(1F, 1F, 1F, 1F);
		shader.FOG_START.set(RenderSystem.getShaderFogStart());
		shader.FOG_END.set(RenderSystem.getShaderFogEnd());
		shader.FOG_COLOR.set(RenderSystem.getShaderFogColor());
		shader.FOG_SHAPE.set(RenderSystem.getShaderFogShape().getIndex());
		shader.apply();
		Uniform offset = shader.CHUNK_OFFSET;

		BufferUploader.invalidate();
		LodVertices.constants();
		if (!HORIZON.isEmpty()) {
			HORIZON.draw(origin(offset, LodVertices.FAR_SCALE), camera.x, camera.y, camera.z);
			RenderSystem.clear(256, Minecraft.ON_OSX);
			shader.PROJECTION_MATRIX.set(farProjection);
			shader.PROJECTION_MATRIX.upload();
			shader.MODEL_VIEW_MATRIX.set(scaled(view, LodVertices.NEAR_SCALE));
			shader.MODEL_VIEW_MATRIX.upload();
		}
		LIST.draw(origin(offset, LodVertices.NEAR_SCALE), camera.x, camera.y, camera.z);
		offset.set(0F, 0F, 0F);
		shader.clear();
		VertexBuffer.unbind();
		RenderType.solid().clearRenderState();
		// Da qui in poi il mondo vero, che sta sempre davanti
		RenderSystem.clear(256, Minecraft.ON_OSX);
	}

	/**
	 * Cambia solo il piano vicino e quello lontano, conservando campo visivo, oscillazione e tutto il resto.
	 * z' = a*z + b*w, con a e b scelti perche' la proiezione vanilla diventi quella voluta.
	 */
	private static Matrix4f withDepthRange(Matrix4f projection, float oldFar, float near, float far) {
		float oldNear = 0.05F;
		float m22 = (oldFar + oldNear) / (oldNear - oldFar), m32 = 2 * oldFar * oldNear / (oldNear - oldFar);
		float n22 = (far + near) / (near - far), n32 = 2 * far * near / (near - far);
		float a = n32 / m32, b = a * m22 - n22;
		Matrix4f result = new Matrix4f(projection);
		result.m02(a * projection.m02() + b * projection.m03());
		result.m12(a * projection.m12() + b * projection.m13());
		result.m22(a * projection.m22() + b * projection.m23());
		result.m32(a * projection.m32() + b * projection.m33());
		return result;
	}

	/** Cambiano i colori: resource pack ricaricati. */
	public static void onResourcesReloaded() {
		FarColors.clear();
	}

	/** Per il collaudo e per capire a che punto e'. */
	public static String describe() {
		World w = world;
		if (w == null) return "off";
		return String.format(java.util.Locale.ROOT, "distance %d, chunks %d (%d real), generated %d/%d, tiles %d, vertices %d", distance, w.chunks.size(), w.chunks.values().stream().filter(FarChunk::real).count(),
				Math.min(w.cursor.get(), w.order.length * 2), w.order.length * 2, w.tiles.size(), w.tiles.values().stream().mapToLong(tile -> tile.vertices).sum()) + ", " + w.horizon.describe();
	}
}
