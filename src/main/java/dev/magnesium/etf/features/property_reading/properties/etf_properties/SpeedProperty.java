package dev.magnesium.etf.features.property_reading.properties.etf_properties;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import dev.magnesium.etf.features.property_reading.properties.generic_properties.FloatRangeFromStringArrayProperty;
import dev.magnesium.etf.features.state.ETFEntityRenderState;
import dev.magnesium.etf.utils.ETFEntity;

import java.util.Properties;

import net.minecraft.world.entity.LivingEntity;

public class SpeedProperty extends FloatRangeFromStringArrayProperty {


    protected SpeedProperty(Properties properties, int propertyNum) throws RandomPropertyException {
        super(readPropertiesOrThrow(properties, propertyNum, "speed", "maxSpeed", "speeds"));
    }

    public static SpeedProperty getPropertyOrNull(Properties properties, int propertyNum) {
        try {
            return new SpeedProperty(properties, propertyNum);
        } catch (RandomPropertyException e) {
            return null;
        }
    }

    @Nullable
    @Override
    protected Float getRangeValueFromEntity(ETFEntityRenderState entity) {
        if (entity != null && entity.entity() instanceof LivingEntity alive)
            return alive.getSpeed();
        return null;
    }


    @Override
    public @NotNull String[] getPropertyIds() {
        return new String[]{"speed", "maxSpeed", "speeds"};
    }

}
