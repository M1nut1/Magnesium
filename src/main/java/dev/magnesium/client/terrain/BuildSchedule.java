package dev.magnesium.client.terrain;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.chunk.ChunkRenderDispatcher;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.lighting.LevelLightEngine;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Mentre il mondo si carica arrivano centinaia di chunk insieme, e vanilla prepara in un solo fotogramma tutte le
 * sezioni da costruire e carica tutte quelle pronte. Qui ogni fotogramma ne fa quante stanno in un tempo fisso,
 * dalle piu' vicine; quelle cambiate dal giocatore passano sempre. Se non c'e' niente da fare non si cerca nemmeno.
 */
public final class BuildSchedule {
	/** Quanta parte di un fotogramma dedicare a preparare e a caricare; con pochi FPS un tempo fisso non basterebbe mai. */
	private static final double PREPARE_SHARE = 0.12, UPLOAD_SHARE = 0.15;
	private static final double LEAST_PREPARE = 1_000_000, LEAST_UPLOAD = 1_500_000, MOST_NANOS = 25_000_000;
	private static double frame;
	private static final int FEWEST = 16, MOST = 512;
	/** Costruite ma non ancora disegnate: oltre questo numero aggiungerne altre non accelera niente. */
	private static final int QUEUE = 64 * Runtime.getRuntime().availableProcessors();

	private static final AtomicInteger DIRTY = new AtomicInteger();
	private static int seenDirty = -1, seenVisible;
	private static List<?> seenList;
	private static final List<Object> WAITING = new ArrayList<>(), CHOSEN = new ArrayList<>();

	private static double costPerSection = 30_000;
	private static int scheduled;
	private static long started, uploading;

	private BuildSchedule() {
	}

	/** Una sezione va ricostruita, o ha cambiato posto. */
	public static void dirty() {
		DIRTY.incrementAndGet();
	}

	public static void begin() {
		long now = System.nanoTime();
		// Una media, cosi' un singolo scatto non ne provoca un altro
		frame += (Math.min(now - started, 250_000_000L) - frame) * 0.2;
		started = now;
		uploading = 0;
		scheduled = 0;
	}

	public static void end() {
		if (scheduled < 8) return;
		double cost = (double) (System.nanoTime() - started - uploading) / scheduled;
		costPerSection += (cost - costPerSection) * 0.2;
	}

	/** @return le sezioni da preparare in questo fotogramma, nell'ordine di vanilla: dalle piu' vicine */
	public static List<?> choose(List<?> visible) {
		int dirty = DIRTY.get();
		if (dirty != seenDirty || TerrainArena.visibleVersion() != seenVisible || seenList != visible) {
			seenDirty = dirty;
			seenVisible = TerrainArena.visibleVersion();
			seenList = visible;
			WAITING.clear();
			for (int i = 0, n = visible.size(); i < n; i++) {
				Object info = visible.get(i);
				if (((TerrainSection.Holder) info).magnesium$getChunk().isDirty()) WAITING.add(info);
			}
		}
		if (WAITING.isEmpty()) return WAITING;

		Minecraft minecraft = Minecraft.getInstance();
		LevelLightEngine light = minecraft.level.getLightEngine();
		int room = QUEUE - minecraft.levelRenderer.getChunkRenderDispatcher().getToBatchCount();
		int budget = Math.min(room, (int) Math.max(FEWEST, Math.min(MOST, share(PREPARE_SHARE, LEAST_PREPARE) / costPerSection)));
		List<Object> chosen = CHOSEN;
		chosen.clear();
		int kept = 0;
		for (int i = 0, n = WAITING.size(); i < n; i++) {
			Object info = WAITING.get(i);
			ChunkRenderDispatcher.RenderChunk chunk = ((TerrainSection.Holder) info).magnesium$getChunk();
			if (!chunk.isDirty()) continue;
			WAITING.set(kept++, info);
			if ((chosen.size() < budget || chunk.isDirtyFromPlayer()) && light.lightOnInSection(SectionPos.of(chunk.getOrigin()))) chosen.add(info);
		}
		WAITING.subList(kept, WAITING.size()).clear();
		scheduled = chosen.size();
		return chosen;
	}

	/** Se lo strato che questo thread sta costruendo usa ancora i buffer del gruppo. */
	private static final ThreadLocal<boolean[]> PACK = ThreadLocal.withInitial(() -> new boolean[1]);

	public static void beginTask() {
		PACK.get()[0] = false;
	}

	public static void usesPack() {
		PACK.get()[0] = true;
	}

	public static boolean packInUse() {
		return PACK.get()[0];
	}

	private static double share(double part, double least) {
		return Math.min(MOST_NANOS, Math.max(least, frame * part));
	}

	private static long uploadStart;

	public static void beginUpload() {
		uploadStart = System.nanoTime();
	}

	public static boolean uploadTimeOver() {
		return System.nanoTime() - uploadStart > share(UPLOAD_SHARE, LEAST_UPLOAD);
	}

	public static void endUpload() {
		uploading += System.nanoTime() - uploadStart;
	}
}
