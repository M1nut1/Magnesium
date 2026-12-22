package dev.magnesium.emf.utils;







import net.minecraft.core.registries.BuiltInRegistries;


import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.entity.BlockEntityType;

public abstract class UEntityTypes {


















    public static BlockEntityType<?> BED = BlockEntityType.BED;
    public static BlockEntityType<?> CHEST = BlockEntityType.CHEST;
    public static BlockEntityType<?> TRAPPED_CHEST = BlockEntityType.TRAPPED_CHEST;
    public static BlockEntityType<?> ENDER_CHEST = BlockEntityType.ENDER_CHEST;
    public static BlockEntityType<?> SHULKER_BOX = BlockEntityType.SHULKER_BOX;
    public static BlockEntityType<?> BELL = BlockEntityType.BELL;
    public static BlockEntityType<?> SIGN = BlockEntityType.SIGN;
    public static BlockEntityType<?> DECORATED_POT = BlockEntityType.DECORATED_POT;
    public static BlockEntityType<?> ENCHANTING_TABLE = BlockEntityType.ENCHANTING_TABLE;
    public static BlockEntityType<?> LECTERN = BlockEntityType.LECTERN;

    public static EntityType<?> SPECTRAL_ARROW = EntityType.SPECTRAL_ARROW;



    public static EntityType<?> VILLAGER = EntityType.VILLAGER;
    public static EntityType<?> HORSE = EntityType.HORSE;
    public static EntityType<?> BLAZE = EntityType.BLAZE;





    public static String getSpecifiedModel(BlockEntityType<?> type){
        // TODO DONT FORGET TO REPLICATE CHANGES IN SPECIAL RENDERERS
        if (UEntityTypes.ENCHANTING_TABLE.equals(type))
            return "enchanting_book";
        else if (UEntityTypes.LECTERN.equals(type))
            return "lectern_book";
        else if (UEntityTypes.CHEST.equals(type))
            return "chest";
        else if (UEntityTypes.ENDER_CHEST.equals(type))
            return "ender_chest";
        else if (UEntityTypes.TRAPPED_CHEST.equals(type))
            return "trapped_chest";





        else if (BuiltInRegistries.BLOCK_ENTITY_TYPE.getResourceKey(type).isPresent()) {
            ResourceLocation id = BuiltInRegistries.BLOCK_ENTITY_TYPE.getResourceKey(type).get().location();

            if (id.getNamespace().equals("minecraft")) {
                return id.getPath();
            } else {
                return id.getNamespace() + ":" + id.getPath();
            }
        }
        return "";
    }

    public static String getSpecifiedModel(EntityType<?> type){




























        return "";
    }
}
