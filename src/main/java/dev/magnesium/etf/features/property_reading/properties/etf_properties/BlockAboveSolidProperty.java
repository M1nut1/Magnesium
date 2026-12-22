package dev.magnesium.etf.features.property_reading.properties.etf_properties;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import dev.magnesium.etf.ETFApi;
import dev.magnesium.etf.features.property_reading.properties.optifine_properties.BlocksProperty;
import dev.magnesium.etf.features.state.ETFEntityRenderState;
import dev.magnesium.etf.utils.ETFEntity;

import java.util.Properties;

public class BlockAboveSolidProperty extends BlocksProperty {


    protected BlockAboveSolidProperty(final Properties properties, final int propertyNum, final String[] ids) throws RandomPropertyException {
        super(properties, propertyNum, ids);
    }

    public static BlocksProperty getPropertyOrNull(Properties properties, int propertyNum) {
        try {
            return new BlockAboveSolidProperty(properties, propertyNum, new String[]{"blockBelowSolid"});
        } catch (RandomPropertyException e) {
            return null;
        }
    }

    @Override
    protected @Nullable BlockState[] getTestingBlocks(final ETFEntityRenderState entity) {
        if (entity.uuid().getLeastSignificantBits() == ETFApi.ETF_SPAWNER_MARKER) {
            // entity is a mini mob spawner entity
            // return a blank mob spawner block state
            return new BlockState[]{Blocks.SPAWNER.defaultBlockState()};
        } else {
            if (entity.world() == null || entity.blockPos() == null){
                return null;
            }
            Level world = entity.world();
            BlockPos.MutableBlockPos mutablePos = new BlockPos.MutableBlockPos();
            mutablePos.set(entity.blockPos());

            if(world.canSeeSky(mutablePos)){
                return null;
            }

            int minBuildHeight =



            world.getMinBuildHeight();


            while (minBuildHeight <= mutablePos.getY() && !world.getBlockState(mutablePos).isSolidRender(

                    world, mutablePos

            )) {
                if (!world.getBlockState(mutablePos).isAir() && world.canSeeSky(mutablePos.above())) {
                    return null;
                }
                mutablePos.move(0, 1, 0);
            }
            if (minBuildHeight > mutablePos.getY()) {
                return null;
            }
            return new BlockState[]{world.getBlockState(mutablePos)};
        }

    }

    @Override
    public @NotNull String[] getPropertyIds() {
        return new String[]{"blockBelowSolid"};
    }
}
