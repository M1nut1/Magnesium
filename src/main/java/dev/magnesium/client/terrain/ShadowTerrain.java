package dev.magnesium.client.terrain;

import com.mojang.blaze3d.shaders.Uniform;
import dev.magnesium.mixin.client.lod.LevelRendererAccessor;
import dev.magnesium.natives.Natives;
import dev.magnesium.shaders.shadows.frustum.advanced.AdvancedShadowCullingFrustum;
import net.minecraft.world.entity.Entity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.ViewArea;
import net.minecraft.client.renderer.chunk.ChunkRenderDispatcher;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;

import org.lwjgl.system.MemoryUtil;

import java.util.ArrayList;
import java.util.List;

/**
 * Il terreno che fa ombra, per gli shader. Far rifare a vanilla il giro delle sezioni visto dal sole costava piu'
 * del mondo intero e rovinava l'elenco di quelle viste dal giocatore. Qui si tiene l'elenco delle sole sezioni che
 * contengono qualcosa, e a ogni fotogramma si guarda quali stanno nel volume delle ombre.
 */
public final class ShadowTerrain {
	private static final List<ChunkRenderDispatcher.RenderChunk> FILLED = new ArrayList<>(), VISIBLE = new ArrayList<>(), WITH_ENTITIES = new ArrayList<>(), NEXT = new ArrayList<>();
	private static final long SCAN_INTERVAL = 50_000_000;
	private static ViewArea scannedArea;
	private static int scannedVersion;
	private static long scannedAt;

	private ShadowTerrain() {
	}

	/** Da qui a {@link #end} il terreno si disegna visto dal sole. */
	public static void begin(LevelRenderer renderer, Frustum frustum, double camX, double camY, double camZ, List<BlockEntity> blockEntities) {
		if (SectionTable.isUsable() && frustum instanceof ShadowVolume volume) {
			beginNative(volume, frustum, camX, camY, camZ, blockEntities);
			TerrainArena.useShadow(true);
			return;
		}
		ViewArea area = ((LevelRendererAccessor) renderer).magnesium$getViewArea();
		long now = System.nanoTime();
		if (area != scannedArea || scannedVersion != TerrainArena.version() && now - scannedAt > SCAN_INTERVAL) {
			scannedArea = area;
			scannedVersion = TerrainArena.version();
			scannedAt = now;
			FILLED.clear();
			if (area != null) for (ChunkRenderDispatcher.RenderChunk chunk : area.chunks) {
				ChunkRenderDispatcher.CompiledChunk compiled = chunk.getCompiledChunk();
				if (((TerrainSection.Layers) compiled).magnesium$getLayers() != 0 || !compiled.getRenderableBlockEntities().isEmpty()) FILLED.add(chunk);
			}
		}

		NEXT.clear();
		for (int i = 0, n = FILLED.size(); i < n; i++) {
			ChunkRenderDispatcher.RenderChunk chunk = FILLED.get(i);
			if (!frustum.isVisible(chunk.getBoundingBox())) continue;
			NEXT.add(chunk);
			List<BlockEntity> entities = chunk.getCompiledChunk().getRenderableBlockEntities();
			if (!entities.isEmpty()) blockEntities.addAll(entities);
		}
		if (!TerrainArena.isShadowCurrent(camX, camY, camZ) || !NEXT.equals(VISIBLE)) {
			VISIBLE.clear();
			VISIBLE.addAll(NEXT);
			TerrainArena.gatherShadow(VISIBLE, camX, camY, camZ);
		}
		TerrainArena.useShadow(true);
	}

	private static boolean hideCaves, mayHideCaves;

	public static void allowCaveCulling(boolean allowed) {
		mayHideCaves = allowed;
	}

	/** Questa creatura e' in una grotta, quindi la sua ombra non si vedrebbe. */
	public static boolean isHidden(Entity entity) {
		return hideCaves && CaveSections.hidesShadow(entity.level(), entity);
	}

	private static long input, lastInput;
	private static int lastVersion = -1, lastCount;

	private static long found, lastFound;
	private static int foundCapacity;

	private static boolean differs(int count) {
		long bytes = count * 4L, i = 0;
		for (; i + 8 <= bytes; i += 8) if (MemoryUtil.memGetLong(found + i) != MemoryUtil.memGetLong(lastFound + i)) return true;
		return i < bytes && MemoryUtil.memGetInt(found + i) != MemoryUtil.memGetInt(lastFound + i);
	}

	private static void beginNative(ShadowVolume volume, Frustum frustum, double camX, double camY, double camZ, List<BlockEntity> blockEntities) {
		int bytes = 24 + ShadowVolume.BYTES;
		if (input == 0) {
			input = MemoryUtil.nmemCallocChecked(1, bytes);
			lastInput = MemoryUtil.nmemCallocChecked(1, bytes);
		}
		SectionTable.update();
		MemoryUtil.memPutDouble(input, camX);
		MemoryUtil.memPutDouble(input + 8, camY);
		MemoryUtil.memPutDouble(input + 16, camZ);
		volume.magnesium$write(input + 24);
		hideCaves = mayHideCaves && volume.getClass() == AdvancedShadowCullingFrustum.class && CaveSections.isUsable();
		if (hideCaves) MemoryUtil.memPutInt(input + 24 + 12, SectionTable.DARK);
		int size = SectionTable.size();
		// Fermi e con il mondo fermo le ombre sono le stesse del fotogramma prima
		int signs = lightSigns();
		boolean turned = signs != TerrainArena.lightSigns;
		TerrainArena.lightSigns = signs;
		boolean same = !turned && lastVersion == SectionTable.version() && !TerrainArena.isShadowStale();
		for (int i = 0; same && i < bytes; i += 8) same = MemoryUtil.memGetLong(input + i) == MemoryUtil.memGetLong(lastInput + i);
		if (!same) {
			if (size > foundCapacity) {
				foundCapacity = Math.max(8192, size * 2);
				found = MemoryUtil.nmemReallocChecked(found, foundCapacity * 4L);
				lastFound = MemoryUtil.nmemReallocChecked(lastFound, foundCapacity * 4L);
			}
			MemoryUtil.memCopy(input, lastInput, bytes);
			int count = size == 0 ? 0 : Natives.cullShadows(SectionTable.origins, SectionTable.flags, size, input, input + 24, found);
			// Muovendosi un poco le sezioni restano quasi sempre le stesse, e i loro comandi non dipendono da dove si e'
			if (turned || lastVersion != SectionTable.version() || TerrainArena.isShadowStale() || TerrainArena.hasShadowMoved(camX, camY, camZ) || count != lastCount || differs(count)) {
				lastVersion = SectionTable.version();
				lastCount = count;
				VISIBLE.clear();
				WITH_ENTITIES.clear();
				for (int i = 0; i < count; i++) {
					int slot = MemoryUtil.memGetInt(found + i * 4L), flags = SectionTable.flags(slot);
					if ((flags & SectionTable.BLOCK_ENTITIES) != 0) WITH_ENTITIES.add(SectionTable.chunk(slot));
					if ((flags >> SectionTable.LEFTOVER_SHIFT & 15) != 0) VISIBLE.add(SectionTable.chunk(slot));
				}
				TerrainArena.gatherShadowSlots(found, count, camX, camY, camZ);
				long swap = found;
				found = lastFound;
				lastFound = swap;
			}
		}
		for (ChunkRenderDispatcher.RenderChunk chunk : WITH_ENTITIES) blockEntities.addAll(chunk.getCompiledChunk().getRenderableBlockEntities());
	}

	/** Da che parte e' il sole: conta solo il segno su ogni asse. Cambia poche volte al giorno. */
	private static int lightSigns() {
		org.joml.Matrix4f view = dev.magnesium.shaders.shadows.ShadowRenderer.MODELVIEW;
		if (view == null || !FRONT_FACES) return 0;
		TerrainArena.lightX = view.m02();
		TerrainArena.lightY = view.m12();
		TerrainArena.lightZ = view.m22();
		return 64 | sign(view.m02()) | sign(view.m12()) << 2 | sign(view.m22()) << 4;
	}

	private static int sign(float value) {
		return value > 1e-5F ? 1 : value < -1e-5F ? 2 : 0;
	}

	/** Per confrontare le immagini con e senza. */
	public static boolean FRONT_FACES = !Boolean.getBoolean("magnesium.allShadowFaces");

	public static void end() {
		TerrainArena.useShadow(false);
	}

	/** Le sezioni rimaste fuori dall'arena, una per una come fa vanilla. */
	public static void drawLeftovers(int layer, RenderType type, Uniform chunkOffset, double camX, double camY, double camZ) {
		if (!TerrainArena.isShadow() || !TerrainArena.hasShadowLeftovers(layer)) return;
		for (ChunkRenderDispatcher.RenderChunk chunk : VISIBLE) {
			if (chunk.getCompiledChunk().isEmpty(type) || ((TerrainSection) chunk).magnesium$getBuffer(layer).magnesium$getAllocation() != null) continue;
			if (chunkOffset != null) {
				BlockPos origin = chunk.getOrigin();
				chunkOffset.set((float) (origin.getX() - camX), (float) (origin.getY() - camY), (float) (origin.getZ() - camZ));
				chunkOffset.upload();
			}
			chunk.getBuffer(type).bind();
			chunk.getBuffer(type).draw();
		}
	}

	/** Quando il mondo si chiude, per non tenere in memoria le sezioni. */
	public static void clear() {
		FILLED.clear();
		VISIBLE.clear();
		NEXT.clear();
		WITH_ENTITIES.clear();
		lastVersion = -1;
		scannedArea = null;
	}

	/** Per la schermata di debug. */
	public static String describe() {
		return (SectionTable.isUsable() ? lastCount + "/" + SectionTable.size() : VISIBLE.size() + "/" + FILLED.size()) + " sections" + (Minecraft.getInstance().level == null ? " (no world)" : "");
	}
}
