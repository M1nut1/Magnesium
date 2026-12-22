package dev.magnesium;

import dev.magnesium.startup.ClassPreloader;
import dev.magnesium.startup.ExtraSwitches;
import dev.magnesium.startup.HeapSettings;
import dev.magnesium.startup.ShaderEngine;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.loading.FMLLoader;
import net.minecraftforge.fml.loading.LoadingModList;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

import java.util.List;
import java.util.Map;
import java.util.Set;

/** Attiva solo le ottimizzazioni richieste e lascia il posto alle mod che fanno gia' la stessa cosa. */
public class MagnesiumMixinPlugin implements IMixinConfigPlugin {
	private record Rule(String option, String... conflicts) {
	}

	private static final Rule CULL_ENTITIES = new Rule("entity_culling", "entityculling");
	private static final Rule CULL_BLOCK_ENTITIES = new Rule("block_entity_culling", "entityculling");

	private static final Rule TERRAIN = new Rule("batched_terrain", "embeddium", "rubidium", "sodium", "optifine");

	private static final Rule ENTITY_BATCHING = new Rule("batched_entities", "oculus", "iris", "optifine");

	private static final Rule CUBES = new Rule("fast_entity_models", "embeddium", "rubidium", "sodium", "oculus", "iris", "optifine");

	private static final Rule DRIVER_CALLS = new Rule("fewer_driver_calls", "oculus", "iris", "optifine");
	private static final Rule HUD = new Rule("batched_hud", "immediatelyfast", "optifine");

	private static final Rule UI = new Rule("ui_cache", "immediatelyfast", "exordium", "optifine");

	private static final Rule CULLING = new Rule("native_culling", "embeddium", "rubidium", "sodium", "optifine");

	private static final Rule NOISE = new Rule("native_noise", "c2me");

	private static final Rule CHUNK_TICKS = new Rule("fewer_chunk_ticks", "radium", "canary", "lithium", "c2me");
	private static final Rule STATE_CACHE = new Rule("parallel_block_cache", "modernfix");
	private static final Rule LOGIN = new Rule("fast_login");
	/** Il menu delle foglie: l'opzione stessa dice cosa fare, qui contano solo le altre mod. */
	private static final Rule LEAVES = new Rule("leaves_menu", "optifine", "cull_leaves", "cullleaves", "moreculling");
	private static final Rule FONTS = new Rule("fast_font_reload");

	private static final Map<String, Rule> RULES = Map.ofEntries(
			Map.entry("ImprovedNoiseAccessor", NOISE),
			Map.entry("PerlinNoiseMixin", NOISE),
			Map.entry("NormalNoiseMixin", NOISE),
			Map.entry("BlendedNoiseMixin", NOISE),
			Map.entry("ChunkHolderMixin", CHUNK_TICKS),
			Map.entry("ChunkMapTickMixin", CHUNK_TICKS),
			Map.entry("DistanceManagerAccessor", CHUNK_TICKS),
			Map.entry("DistanceManagerMixin", CHUNK_TICKS),
			Map.entry("TickingTrackerMixin", CHUNK_TICKS),
			Map.entry("LevelTicksMixin", CHUNK_TICKS),
			Map.entry("ServerLevelTickMixin", CHUNK_TICKS),
			Map.entry("ServerChunkCacheMixin", CHUNK_TICKS),
			Map.entry("BoundTickingBlockEntityMixin", new Rule("fast_block_entity_ticks", "radium", "canary", "lithium")),
			Map.entry("CrashPreloadMixin", new Rule("fast_startup")),
			Map.entry("ContainerLockMixin", new Rule("compact_chunks", "radium", "canary", "lithium", "c2me")),
			Map.entry("LightEngineMixin", new Rule("compact_chunks", "starlight")),
			Map.entry("ClientLightMixin", new Rule("compact_chunks", "starlight")),
			Map.entry("LightSaveMixin", new Rule("compact_chunks", "starlight", "c2me")),
			Map.entry("BlockRegistryMixin", STATE_CACHE),
			Map.entry("BlocksMixin", STATE_CACHE),
			Map.entry("PalettedContainerMixin", new Rule("fast_chunk_files", "radium", "canary", "lithium", "c2me")),
			Map.entry("ChunkSerializerInvoker", new Rule("fast_chunk_files", "c2me")),
			Map.entry("ChunkMapLoadMixin", new Rule("fast_chunk_files", "c2me")),
			Map.entry("ChunkSerializerMixin", new Rule("fast_chunk_files", "c2me")),
			Map.entry("LoadingOverlayMixin", new Rule("short_fades")),
			Map.entry("ForgeLoadingOverlayMixin", new Rule("short_fades")),
			Map.entry("StructureStateMixin", new Rule("remember_strongholds", "c2me")),
			Map.entry("PlayerListMixin", LOGIN),
			Map.entry("ServerPlayerInvoker", LOGIN),
			Map.entry("ServerPlayerMixin", LOGIN),
			Map.entry("FontSetMixin", FONTS),
			Map.entry("FontManagerMixin", FONTS),
			Map.entry("GlStateManagerMixin", DRIVER_CALLS),
			Map.entry("ShaderInstanceMixin", DRIVER_CALLS),
			Map.entry("TextureAtlasMixin", DRIVER_CALLS),
			Map.entry("UniformMixin", DRIVER_CALLS),
			Map.entry("LeavesMixin", new Rule("smart_leaves", "optifine", "cull_leaves", "cullleaves", "moreculling")),
			Map.entry("LeavesBlockMixin", LEAVES),
			Map.entry("LeavesStateMixin", LEAVES),
			Map.entry("LeavesQuadMixin", LEAVES),
			Map.entry("LeavesModelMixin", LEAVES),
			Map.entry("ForgeGuiMixin", HUD),
			Map.entry("GuiGraphicsMixin", HUD),
			Map.entry("HudFlushMixin", HUD),
			Map.entry("BlendMixin", UI),
			Map.entry("HudCacheMixin", UI),
			Map.entry("KeyboardInputMixin", UI),
			Map.entry("MouseInputMixin", UI),
			Map.entry("ScreenCacheMixin", UI),
			Map.entry("FramePacingMixin", new Rule("stable_fps_limit")),
			Map.entry("MixFramesMixin", new Rule("native_animations", "optifine", "embeddium", "rubidium")),
			Map.entry("GpuWaitMixin", new Rule("sleep_while_waiting")),
			Map.entry("EventPollMixin", new Rule("stable_fps_limit")),
			Map.entry("BufferBuilderMixin", CUBES),
			Map.entry("CubeMixin", CUBES),
			Map.entry("BufferSourceMixin", ENTITY_BATCHING),
			Map.entry("EntityBatchLevelRendererMixin", ENTITY_BATCHING),
			Map.entry("SynchedEntityDataMixin", new Rule("fast_entity_data", "radium", "canary", "lithium")),
			Map.entry("ChunkRenderDispatcherMixin", TERRAIN),
			Map.entry("CompiledChunkMixin", TERRAIN),
			Map.entry("FrustumAccessor", CULLING),
			Map.entry("FrustumLevelRendererMixin", CULLING),
			Map.entry("RenderChunkStorageMixin", CULLING),
			Map.entry("WorkerPriorityMixin", new Rule("background_workers", "smoothboot", "c2me")),
			Map.entry("ViewAreaMixin", TERRAIN),
			Map.entry("ChunkMapMixin", new Rule("fewer_save_scans", "c2me")),
			Map.entry("MinecraftServerMixin", new Rule("fast_world_join", "ksyxis")),
			Map.entry("RenderChunkMixin", TERRAIN),
			Map.entry("RebuildTaskMixin", TERRAIN),
			Map.entry("TerrainLevelRendererMixin", TERRAIN),
			Map.entry("VertexBufferMixin", TERRAIN),
			Map.entry("ClientLevelMixin", new Rule("biome_blend")),
			Map.entry("EntityMixin", CULL_ENTITIES),
			Map.entry("BlockEntityMixin", CULL_BLOCK_ENTITIES),
			Map.entry("BlockEntityCullingMixin", CULL_BLOCK_ENTITIES),
			Map.entry("StateHolderMixin", new Rule("compact_states", "ferritecore")),
			Map.entry("BackgroundFpsMixin", new Rule("background_fps", "dynamic_fps")));

	private static boolean active(Rule rule) {
		if (!MagnesiumConfig.enabled(rule.option)) return false;
		for (String mod : rule.conflicts) {
			if (LoadingModList.get().getModFileById(mod) != null) {
				MagnesiumConfig.LOGGER.info("{} disabled: already handled by {}", rule.option, mod);
				return false;
			}
		}
		return true;
	}

	@Override
	public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
		if (mixinClassName.startsWith("dev.magnesium.mixin.shaders.")) return ShaderEngine.ENABLED;
		if (mixinClassName.startsWith("dev.magnesium.mixin.etf.") || mixinClassName.startsWith("dev.magnesium.mixin.emf.")) return dev.magnesium.startup.EntityFeatures.ENABLED;
		if (mixinClassName.endsWith("EntityScreenButtonMixin")) return dev.magnesium.startup.EntityFeatures.ENABLED;
		String name = mixinClassName.substring(mixinClassName.lastIndexOf('.') + 1);
		if (mixinClassName.startsWith("dev.magnesium.mixin.client.extras.") && !name.endsWith("Accessor")) return ExtraSwitches.ENABLED;
		if (name.equals("LevelRendererMixin")) return active(CULL_ENTITIES) || active(CULL_BLOCK_ENTITIES);
		Rule rule = RULES.get(name);
		return rule == null || active(rule);
	}

	@Override
	public void onLoad(String mixinPackage) {
		HeapSettings.apply();
	}

	@Override
	public String getRefMapperConfig() {
		return null;
	}

	@Override
	public void acceptTargets(Set<String> myTargets, Set<String> otherTargets) {
	}

	@Override
	public List<String> getMixins() {
		if (FMLLoader.getDist() != Dist.CLIENT) return null;
		LoadingModList mods = LoadingModList.get();
		boolean sodium = mods.getModFileById("rubidium") != null || mods.getModFileById("sodium") != null || mods.getModFileById("xenon") != null;
		boolean embeddium = mods.getModFileById("embeddium") != null;
		if (!embeddium && !sodium) return null;
		List<String> mixins = new java.util.ArrayList<>();
		if (active(LEAVES)) mixins.add("client.leaves.LeavesEmbeddiumMixin");
		if (!embeddium) mixins.add("client.lod.SodiumOptionPagesMixin");
		else if (MagnesiumConfig.enabled("video_menu")) mixins.addAll(List.of("client.embeddium.EmbeddiumScreenMixin", "client.embeddium.OptionPageFrameMixin", "client.embeddium.OptionTintMixin", "client.embeddium.ScrollableFrameMixin"));
		return mixins;
	}

	@Override
	public void preApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {
		ClassPreloader.start();
	}

	@Override
	public void postApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {
	}
}
