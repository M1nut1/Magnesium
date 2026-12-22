package dev.magnesium.emf;

import it.unimi.dsi.fastutil.Pair;
import net.minecraft.client.gui.components.toasts.SystemToast;

import net.minecraft.network.chat.Component;
import net.minecraft.server.packs.PackResources;
import org.jetbrains.annotations.Nullable;
import dev.magnesium.emf.mod_compat.EBEConfigModifier;
import dev.magnesium.emf.models.EMFModelMappings;
import dev.magnesium.emf.models.EMFModelHandler;
import dev.magnesium.emf.models.EMFModel_ID;
import dev.magnesium.emf.models.EMFPartialArmor;
import dev.magnesium.emf.models.animation.math.methods.emf.NBTMethod;
import dev.magnesium.emf.models.animation.math.variables.factories.GlobalVariableFactory;
import dev.magnesium.emf.models.animation.state.EMFState;
import dev.magnesium.emf.models.parts.EMFModelPartRoot;
import dev.magnesium.emf.models.jem_objects.EMFJemData;
import dev.magnesium.emf.utils.EMFResourceCaching;
import dev.magnesium.emf.utils.EMFUtils;
import dev.magnesium.emf.utils.UEntityTypes;
import dev.magnesium.etf.ETF;
import dev.magnesium.etf.utils.ETFLruCache;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.world.level.block.entity.BlockEntityType;


public class EMFManager {

    private static final Map<BlockEntityType<?>, String> EBETypes = Map.of(

            UEntityTypes.BED, "bed",

            UEntityTypes.CHEST, "chest",
            UEntityTypes.TRAPPED_CHEST, "chest",
            UEntityTypes.ENDER_CHEST, "chest",
            UEntityTypes.SHULKER_BOX, "shulker_box",
            UEntityTypes.BELL, "bell",
            UEntityTypes.SIGN, "sign",
            UEntityTypes.DECORATED_POT, "decorated_pot");

    public static EMFModelPartRoot lastCreatedRootModelPart = null;
    private static EMFManager self = null;
    public final boolean IS_PHYSICS_MOD_INSTALLED;
    public final boolean IS_EBE_INSTALLED;

    public final ETFLruCache.UUIDInteger lastModelRuleOfEntity;
    public final ETFLruCache.UUIDInteger lastModelSuffixOfEntity;
    public final Map<String, Set<EMFModelPartRoot>> rootPartsPerEntityTypeForDebug = new ConcurrentHashMap<>();

    public final Set<EMFModel_ID> modelsAnnounced = new HashSet<>();

    public final Map<String, Set<EMFModelPartRoot>> rootPartsPerEntityTypeForVariation = new ConcurrentHashMap<>();
    public final Map<String, EMFJemData> cache_JemDataByFileName = new HashMap<>();
    public boolean anyJemLoaded = false;
    public final Map<String, Pair<EMFModel_ID, ModelLayerLocation>> cache_LayersByModelName = new ConcurrentHashMap<>();
    public final Set<String> EBE_JEMS_FOUND_LAST = new HashSet<>();
    private final Set<String> EBE_JEMS_FOUND = new HashSet<>();
    private final ArrayList<String> KNOWN_RESOURCEPACK_ORDER;
    public UUID entityForDebugPrint = null;
    public long entityRenderCount = 0;
    public boolean isAnimationValidationPhase = false;
    public final ThreadLocal<String> currentSpecifiedModelLoading = ThreadLocal.withInitial(() -> "");
    public BlockEntityType<?> currentBlockEntityTypeLoading = null;
    public final List<Exception> loadingExceptions = new ArrayList<>();

    private final EMFModelHandler modelHandler = new EMFModelHandler(this);

    public EMFModelHandler getModelHandler() {
        return modelHandler;
    }

    public void receiveException(Exception exception) {
        if (exception == null
                || exception.getMessage() == null
                || exception.getMessage().trim().equals("null")
        ) return;
        loadingExceptions.add(exception);
    }

    private EMFManager() {
        IS_PHYSICS_MOD_INSTALLED = ETF.isThisModLoaded("physicsmod");
        IS_EBE_INSTALLED = ETF.isThisModLoaded("enhancedblockentities");
        lastModelRuleOfEntity = new ETFLruCache.UUIDInteger();
        lastModelRuleOfEntity.defaultReturnValue(0);
        lastModelSuffixOfEntity = new ETFLruCache.UUIDInteger();
        lastModelSuffixOfEntity.defaultReturnValue(0);
        KNOWN_RESOURCEPACK_ORDER = new ArrayList<>();
        managerInstanceHash++;
    }

    private static int managerInstanceHash = 0;
    public static int getManagerInstanceHash() { return managerInstanceHash; }

    public static EMFManager getInstance() {
        if (self == null) self = new EMFManager();
        return self;
    }

    public static void resetInstance() {
        EMFUtils.log("Clearing data for reload.", false);
        EMF.config().loadFromFile();
        EMFModelMappings.UNKNOWN_MODEL_MAP_CACHE.clear();
        EMFResourceCaching.clearCache();
        NBTMethod.CACHE.clear();
        GlobalVariableFactory.clear();
        self = new EMFManager();
        EMFState.clear();
    }

    public boolean wasEBEModified() {
        return !EBE_JEMS_FOUND_LAST.isEmpty();
    }

    public ArrayList<String> getResourcePackList() {
        if (KNOWN_RESOURCEPACK_ORDER.isEmpty()) {
            var list = EMFResourceCaching.getResourceManager().listPacks().toList();
            for (final PackResources pack : list) {
                this.KNOWN_RESOURCEPACK_ORDER.add(pack.packId());
            }
        }
        return KNOWN_RESOURCEPACK_ORDER;
    }

    public void markEBEJemFoundIfRequired() {
        if (IS_EBE_INSTALLED && currentBlockEntityTypeLoading != null) {
            String ebeType = EBETypes.get(currentBlockEntityTypeLoading);
            if (ebeType != null) EBE_JEMS_FOUND.add(ebeType);
        }
    }

    public void modifyEBEIfRequired() {
        if (IS_EBE_INSTALLED && !EBE_JEMS_FOUND.isEmpty() && EMF.config().getConfig().allowEBEModConfigModify) {
            try {
                EBEConfigModifier.modifyEBEConfig(EBE_JEMS_FOUND);
            } catch (Exception | Error e) {
                EMFUtils.logWarn("EBE config modification issue: " + e);
                if (e instanceof Exception f) EMFException.recordException(f);
            }
        }
        EBE_JEMS_FOUND_LAST.clear();
        EBE_JEMS_FOUND_LAST.addAll(EBE_JEMS_FOUND);
        EBE_JEMS_FOUND.clear();
    }

    public void reloadEnd(){
        if (EMF.config().getConfig().showReloadErrorToast && !loadingExceptions.isEmpty()){
            try {
                var toastManager = Minecraft.getInstance()





                    .getToasts();

                SystemToast.add(toastManager,



                        SystemToast.SystemToastIds.PERIODIC_NOTIFICATION

                        ,
                        Component.translatable("entity_model_features.config.load_warn.1"),
                        Component.translatable("entity_model_features.config.load_warn.3"));
            }catch (Exception ignored){}
        }
    }

    private EMFPartialArmor armorParts = null;

    public @Nullable EMFPartialArmor getArmorParts(){
        //inits with first armor layer
        if (armorParts == null){
            armorParts = new EMFPartialArmor();
        }

        return armorParts;
    }
}
