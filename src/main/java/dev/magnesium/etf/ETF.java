package dev.magnesium.etf;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import dev.magnesium.etf.config.ETFConfig;
import dev.magnesium.etf.config.ETFConfigWarning;
import dev.magnesium.etf.config.ETFConfigWarnings;
import dev.magnesium.etf.config.screens.ETFConfigScreenMain;
import dev.magnesium.etf.config.screens.ETFConfigScreenWarnings;
import dev.magnesium.etf.features.state.ETFEntityRenderState;
import dev.magnesium.etf.features.state.ETFEntityRenderStateViaReference;
import dev.magnesium.etf.utils.ETFEntity;
import dev.magnesium.etf.tconfig.TConfigHandler;
import dev.magnesium.etf.utils.ETFUtils2;

import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.nio.file.Path;




import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.loading.FMLPaths;
import net.minecraftforge.fml.loading.LoadingModList;
import net.minecraftforge.forgespi.language.IModInfo;
import net.minecraftforge.fml.loading.moddiscovery.ModFileInfo;







public class ETF {
    public static final String MOD_ID = "entity_texture_features";
    public final static Logger LOGGER = LoggerFactory.getLogger("Entity Texture Features");
    public static final int EMISSIVE_FEATURE_LIGHT_VALUE = ETFUtils2.FULL_BRIGHT + 2;
    public static TConfigHandler<ETFConfigScreenWarnings.WarningConfig> warningConfigHandler = null;
    public static boolean IRIS_DETECTED = false;
    public static boolean FABRIC_API = false;
    public static final int EYES_FEATURE_LIGHT_VALUE = ETFUtils2.FULL_BRIGHT + 1;

    public static ETFEntityRenderState.ETFRenderStateInit etfRenderStateConstructor = (it)-> new ETFEntityRenderStateViaReference(it); // todo 1.21+ impl that doesn't smuggle entity

    public static boolean SKIN_LAYERS_DETECTED = false;

    public static Set<TConfigHandler<?>> configHandlers = null;
    private static TConfigHandler<ETFConfig> CONFIG = null;

    public static TConfigHandler<ETFConfig> config() {
        if (CONFIG == null) {
            CONFIG = new TConfigHandler<>(ETFConfig::new, MOD_ID, "ETF_load");
        }
        return CONFIG;
    }

    public static void start() {
        // set true config and load from file
        CONFIG = new TConfigHandler<>(ETFConfig::new, MOD_ID, "ETF");
        registerConfigHandler(CONFIG);

        // check only once
        SKIN_LAYERS_DETECTED = isThisModLoaded("skinlayers3d");
        IRIS_DETECTED = isThisModLoaded("iris") || isThisModLoaded("oculus");
        FABRIC_API = isThisModLoaded("fabric") || isThisModLoaded("fabric-api");

        LOGGER.info("Loading Entity Texture Features, {}", randomQuip());

        warningConfigHandler = new TConfigHandler<>(ETFConfigScreenWarnings.WarningConfig::new, "etf_warnings.json", "ETF");
        registerConfigHandler(warningConfigHandler);

        ETFUtils2.checkModCompatibility();

        ETFConfigWarnings.registerConfigWarning(
                // figura
                new ETFConfigWarning.Simple(
                        "figura",
                        "figura",
                        "config." + ETF.MOD_ID + ".warn.figura.text.1",
                        "config." + ETF.MOD_ID + ".warn.figura.text.2",
                        () -> {
                            CONFIG.getConfig().skinFeaturesEnabled = false;
                            CONFIG.saveToFile();
                        }),
                // EBE
                new ETFConfigWarning.Simple(
                        "enhancedblockentities",
                        "enhancedblockentities",
                        "config." + ETF.MOD_ID + ".warn.ebe.text.1",
                        "config." + ETF.MOD_ID + ".warn.ebe.text.2",
                        null),
                // quark
                new ETFConfigWarning.Simple(
                        "quark",
                        "quark",
                        "config." + ETF.MOD_ID + ".warn.quark.text.3",
                        "config." + ETF.MOD_ID + ".warn.quark.text.4",
                        null),
                // iris and 3d skin layers trim warning
                new ETFConfigWarning.Simple(
                        "iris & 3d skin layers",
                        () -> ETF.IRIS_DETECTED && ETF.SKIN_LAYERS_DETECTED,
                        "config." + ETF.MOD_ID + ".warn.iris_3d.text.1",
                        "config." + ETF.MOD_ID + ".warn.iris_3d.text.2",
                        null),
                // no CEM mod, recommend EMF
                new ETFConfigWarning.Simple(
                        "emf",
                        () -> !isThisModLoaded("entity_model_features") && !isThisModLoaded("cem"),
                        "config." + ETF.MOD_ID + ".warn.no_emf.text.1",
                        "config." + ETF.MOD_ID + ".warn.no_emf.text.2",
                        null)
        );
    }

    private static String randomQuip() {
        String[] quips = new String[]{
                "also try EMF!",
                "also known as ETF!",
                "not to be confused with CIT, seriously, why does that keep happening?",
                "the worst server plugin one guy on my discord has ever seen!",
                "your third cousin's, dog's, previous owner's, uncle's, old boss's, fourth favourite mod!",
                "Thanks for 10 Million plus downloads!!",
                "why does no one download Solid Mobs :(",
                "breaking your resource packs since 17 Jan 2022.",
                "not fit for consumption in the US.",
                "one of the mods ever made!",
                ",serutaeF erutxeT ytitnE gnidoaL",
                "hello there!",
                "you just lost the game.",
                "did you know if you turn off the lights and whisper 'OptiFine' 3 times you will lose 20fps.",
                "now compatible with Minecraft!",
                "now available for Terraria!",
                "OptiFine's weirder younger half-brother that runs around making train noises.",
                ":)",
                "did you know this mod was made because I missed the glowing drowned textures in the Fresh animations addons.",
                "0% Opti, 100% Fine.",
                "Curse you Perry the Platypus!",
                "Lisa needs braces.",
                "Paranormal ResourcePacktivity.",
                "Has Anyone Really Been Far Even as Decided to Use Even Go Want to do Look More Like?"
        };
        int rand = new Random().nextInt(quips.length);
        return quips[rand];
    }

    public static void registerConfigHandler(TConfigHandler<?> configHandler) {
        if (configHandlers == null) configHandlers = new HashSet<>();
        configHandlers.add(configHandler);
    }

    public static Screen getConfigScreen(Screen parent) {
        try {
            return new ETFConfigScreenMain(parent);
        } catch (Exception e) {
            return null;
        }
    }

    public static Screen getConfigScreen(Minecraft ignored, Screen parent) {
        return getConfigScreen(parent);
    }

    // the below act as handlers for minecraft version differences that have come up during development
    // for instance biome code changed in 1.18.2
    @Nullable
    public static String getBiomeString(Level world, BlockPos pos) {
        if (world == null || pos == null) return null;
        return world.getBiome(pos).unwrapKey().map(key -> key.location().toString()).orElse(null);
    }

    @NotNull
    public static Component getTextFromTranslation(String translationKey) {
        return Component.translatable(translationKey);
    }

    /// these are fabric/forge/neoforge common differences used by ETF and its dependants
    public static Path getConfigDirectory() {



        return FMLPaths.GAMEDIR.get().resolve(FMLPaths.CONFIGDIR.get());

    }
    public static boolean isThisModLoaded(String modId) {
        // Dentro Magnesium: EMF c'e' sempre insieme a ETF, e il motore degli shader conta come Iris
        if (modId.equals("entity_model_features") || modId.equals("entity_texture_features")) return true;
        if ((modId.equals("iris") || modId.equals("oculus")) && dev.magnesium.startup.ShaderEngine.ENABLED) return true;






















        try {
            ModList list = ModList.get();
            if (list != null) {
                return list.isLoaded(modId);
            } else {
                LoadingModList list2 = LoadingModList.get();
                if (list2 != null) {
                    return list2.getModFileById(modId) != null;
                } else {
                    ETFUtils2.logError("Forge ModList checking failed!");
                }
            }
        } catch (Exception e) {
            ETFUtils2.logError("Forge ModList checking failed, via exception!");
        }
        return false;

    }

    public static List<String> modsLoaded() {




















        try {
            ModList list = ModList.get();
            if (list != null) {
                return list.getMods().stream().map(IModInfo::getModId).toList();
            } else {
                LoadingModList list2 = LoadingModList.get();
                if (list2 != null) {
                    return list2.getModFiles().stream()
                            .flatMap(it -> it.getMods().stream())
                            .map(IModInfo::getModId)
                            .toList();
                } else {
                    ETFUtils2.logError("Forge ModList checking failed!");
                }
            }
        } catch (Exception e) {
            ETFUtils2.logError("Forge ModList checking failed, via exception!");
        }
        return List.of();
        

    }

    @SuppressWarnings("unused")
    public static boolean isForge() {
        return !isFabric();
    }

    public static boolean isFabric() {



        return false;

    }

}
