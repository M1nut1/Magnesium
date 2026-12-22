package dev.magnesium.client;

import dev.magnesium.MagnesiumConfig;
import dev.magnesium.client.terrain.TerrainArena;
import net.minecraft.client.Minecraft;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterClientCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.opengl.GL11C;
import org.lwjgl.opengl.GL15C;
import org.lwjgl.opengl.GL33C;

import java.util.Arrays;
import java.util.Locale;
import java.util.StringJoiner;

/**
 * /magnesium bench: confronta vanilla e terreno raggruppato nella stessa scena, alternandoli due volte.
 * Quando non e' in corso ogni aggancio costa un solo controllo.
 */
@Mod.EventBusSubscriber(modid = "magnesium", value = Dist.CLIENT)
public final class Benchmark {
	private static final int ROUNDS = 4;
	private static final long MEASURE_NANOS = 8_000_000_000L;
	private static final long SETTLE_TIMEOUT = 40_000_000_000L;
	private static final int QUERIES = 16;

	private static final class Result {
		double[] frames = new double[4096];
		int count;
		double world, terrain, entities, shadows, swap, gpu;
		int gpuCount;

		void add(double millis) {
			if (count == frames.length) frames = Arrays.copyOf(frames, count * 2);
			frames[count++] = millis;
		}

		double fps() {
			double total = 0;
			for (int i = 0; i < count; i++) total += frames[i];
			return count * 1000 / total;
		}

		double slowestFps() {
			double[] sorted = Arrays.copyOf(frames, count);
			Arrays.sort(sorted);
			int worst = Math.max(1, count / 100);
			double time = 0;
			for (int i = count - worst; i < count; i++) time += sorted[i];
			return worst * 1000 / time;
		}

		/** Per il log: sempre in inglese, cosi' si puo' confrontare tra giocatori diversi. */
		String details() {
			double total = 0;
			for (int i = 0; i < count; i++) total += frames[i];
			return String.format(Locale.ROOT, "%.0f FPS, slowest 1%% %.0f | frame %.2f ms: world %.2f (terrain %.2f, entities %.2f, shadows %.2f), swap/GPU wait %.2f, other %.2f | GPU %.2f ms",
					fps(), slowestFps(), total / count, world / count, terrain / count, entities / count, shadows / count, swap / count,
					(total - world - swap) / count, gpuCount == 0 ? 0 : gpu / gpuCount);
		}
	}

	private static boolean running;
	private static int round, settled, roundFrames;
	private static boolean measuring;
	private static long phaseStart, lastFrame, sectionStart, swapStart;
	private static Result vanilla, batched;
	private static String without, with;
	private static java.util.Map<String, String> conditions;
	private static double worldMillis, terrainMillis, entityMillis, shadowMillis;
	private static long terrainStart, entityStart;

	private static final int[] QUERY_START = new int[QUERIES], QUERY_END = new int[QUERIES];
	private static int queryWrite, queryRead;
	private static boolean queryOpen;

	private Benchmark() {
	}

	@SubscribeEvent
	public static void register(RegisterClientCommandsEvent event) {
		event.getDispatcher().register(Commands.literal("magnesium").then(Commands.literal("bench").executes(context -> {
			start();
			return 1;
		})));
	}

	public static void start() {
		if (running) return;
		names();
		Minecraft minecraft = Minecraft.getInstance();
		vanilla = new Result();
		batched = new Result();
		running = true;
		round = -1;
		if (QUERY_START[0] == 0) {
			GL15C.glGenQueries(QUERY_START);
			GL15C.glGenQueries(QUERY_END);
		}
		conditions = BenchHistory.conditions();
		say("start");
		MagnesiumConfig.LOGGER.info("[bench] {} | {}x{} | chunks {} | graphics {} | biome blend {} | vsync {} | shaders {}", GL11C.glGetString(GL11C.GL_RENDERER),
				minecraft.getWindow().getWidth(), minecraft.getWindow().getHeight(), minecraft.options.getEffectiveRenderDistance(),
				minecraft.options.graphicsMode().get(), minecraft.options.biomeBlendRadius().get(), minecraft.options.enableVsync().get(), ShaderPacks.active());
		MagnesiumConfig.LOGGER.info("[bench] {}", conditions);
		nextRound();
	}

	/** Con Embeddium e compagnia si misura cosa aggiunge Magnesium a loro, non a vanilla. */
	private static void names() {
		StringJoiner others = new StringJoiner(" + ");
		ModList mods = ModList.get();
		for (String id : new String[]{"embeddium", "rubidium", "sodium", "xenon", "oculus", "iris", "optifine"}) {
			if (!mods.isLoaded(id) || id.equals("rubidium") && mods.isLoaded("embeddium")) continue;
			others.add(mods.getModContainerById(id).map(mod -> mod.getModInfo().getDisplayName()).orElse(id));
		}
		without = others.length() == 0 ? "Vanilla" : others.toString();
		with = others.length() == 0 ? "Magnesium" : without + " + Magnesium";
	}

	private static void nextRound() {
		Minecraft minecraft = Minecraft.getInstance();
		if (++round == ROUNDS) {
			finish();
			return;
		}
		setOptimizations((round & 1) == 1);
		minecraft.levelRenderer.allChanged();
		measuring = false;
		settled = 0;
		phaseStart = System.nanoTime();
	}

	private static void setOptimizations(boolean on) {
		Toggles.enabled = on;
		TerrainArena.enabled = on;
		EntityBatcher.enabled = on;
		OcclusionCuller.enabled = on;
	}

	private static void finish() {
		running = false;
		// L'ultimo giro e' gia' quello con il terreno raggruppato
		MagnesiumConfig.LOGGER.info("[bench] {}: {}", without, vanilla.details());
		MagnesiumConfig.LOGGER.info("[bench] {}: {}", with, batched.details());
		say("result", without, Math.round(vanilla.fps()), Math.round(vanilla.slowestFps()));
		say("result", with, Math.round(batched.fps()), Math.round(batched.slowestFps()));
		say("gain", String.format(Locale.ROOT, "%+.0f%%", (batched.fps() / vanilla.fps() - 1) * 100));
		BenchHistory.Previous previous = BenchHistory.save(conditions, Math.round(batched.fps()));
		if (previous == null) return;
		if (previous.differences().isEmpty()) {
			say("previous", previous.date(), previous.fps(), String.format(Locale.ROOT, "%+.0f%%", (batched.fps() / previous.fps() - 1) * 100));
		} else {
			MagnesiumConfig.LOGGER.info("[bench] not comparable with {} ({} FPS): {}", previous.date(), previous.fps(), previous.differences());
			say("changed", previous.date());
			for (String difference : previous.differences().subList(0, Math.min(4, previous.differences().size()))) {
				Minecraft.getInstance().gui.getChat().addMessage(Component.literal("  " + difference));
			}
		}
	}

	private static void abort() {
		running = false;
		setOptimizations(true);
		Minecraft minecraft = Minecraft.getInstance();
		if (minecraft.level != null) minecraft.levelRenderer.allChanged();
	}

	/** I testi stanno in assets/magnesium_mod/lang: la cartella "magnesium" la riscrive MCreator. */
	private static void say(String key, Object... args) {
		Minecraft.getInstance().gui.getChat().addMessage(Component.literal("[Magnesium] ").append(Component.translatable("magnesium.bench." + key, args)));
	}

	public static boolean isRunning() {
		return running;
	}

	public static void beginSection() {
		if (!measuring) return;
		sectionStart = System.nanoTime();
		if (!queryOpen && queryWrite - queryRead < QUERIES) {
			GL33C.glQueryCounter(QUERY_START[queryWrite % QUERIES], GL33C.GL_TIMESTAMP);
			queryOpen = true;
		}
	}

	public static void addShadows(long start) {
		if (measuring) shadowMillis += (System.nanoTime() - start) / 1e6;
	}

	public static void beginTerrain() {
		if (measuring) terrainStart = System.nanoTime();
	}

	public static void endTerrain() {
		if (measuring) terrainMillis += (System.nanoTime() - terrainStart) / 1e6;
	}

	/** Mob e altre entita', poi bauli e simili. */
	public static void beginEntities() {
		if (measuring) entityStart = System.nanoTime();
	}

	public static void endEntities() {
		if (measuring) entityMillis += (System.nanoTime() - entityStart) / 1e6;
	}

	public static void endWorld() {
		if (measuring && sectionStart != 0) worldMillis += (System.nanoTime() - sectionStart) / 1e6;
	}

	public static void beginSwap() {
		if (!measuring) return;
		if (queryOpen) {
			GL33C.glQueryCounter(QUERY_END[queryWrite++ % QUERIES], GL33C.GL_TIMESTAMP);
			queryOpen = false;
		}
		swapStart = System.nanoTime();
	}

	public static void endFrame() {
		if (!running) return;
		Minecraft minecraft = Minecraft.getInstance();
		if (minecraft.level == null || minecraft.player == null) {
			abort();
			return;
		}
		long now = System.nanoTime();
		if (!measuring) {
			boolean idle = minecraft.levelRenderer.hasRenderedAllChunks() && (minecraft.levelRenderer.getChunkRenderDispatcher() == null || minecraft.levelRenderer.getChunkRenderDispatcher().isQueueEmpty());
			settled = idle ? settled + 1 : 0;
			if (settled > 120 && now - phaseStart > 3_000_000_000L || now - phaseStart > SETTLE_TIMEOUT) {
				measuring = true;
				phaseStart = now;
				roundFrames = (TerrainArena.enabled ? batched : vanilla).count;
				lastFrame = 0;
				worldMillis = terrainMillis = entityMillis = shadowMillis = 0;
				sectionStart = 0;
				swapStart = 0;
				queryRead = queryWrite = 0;
				queryOpen = false;
			}
			return;
		}

		Result result = TerrainArena.enabled ? batched : vanilla;
		if (lastFrame != 0) {
			result.add((now - lastFrame) / 1e6);
			result.world += worldMillis;
			result.terrain += terrainMillis;
			result.entities += entityMillis;
			result.shadows += shadowMillis;
			result.swap += (now - swapStart) / 1e6;
		}
		lastFrame = now;
		worldMillis = terrainMillis = entityMillis = shadowMillis = 0;
		while (queryRead < queryWrite && GL15C.glGetQueryObjecti(QUERY_END[queryRead % QUERIES], GL15C.GL_QUERY_RESULT_AVAILABLE) != 0) {
			int i = queryRead++ % QUERIES;
			result.gpu += (GL33C.glGetQueryObjectui64(QUERY_END[i], GL15C.GL_QUERY_RESULT) - GL33C.glGetQueryObjectui64(QUERY_START[i], GL15C.GL_QUERY_RESULT)) / 1e6;
			result.gpuCount++;
		}
		if (now - phaseStart > MEASURE_NANOS) {
			measuring = false;
			int frames = result.count - roundFrames;
			MagnesiumConfig.LOGGER.info("[bench] round {} ({}): {} FPS", round + 1, TerrainArena.enabled ? with : without, Math.round(frames * 1e9 / (now - phaseStart)));
			nextRound();
		}
	}
}
