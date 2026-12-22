package dev.magnesium.emf.propeties;

import org.jetbrains.annotations.NotNull;
import dev.magnesium.emf.EMFManager;
import dev.magnesium.etf.features.property_reading.properties.generic_properties.SimpleIntegerArrayProperty;
import dev.magnesium.etf.features.state.ETFEntityRenderState;
import dev.magnesium.etf.utils.ETFEntity;

import java.util.Properties;

public class ModelSuffixProperty extends SimpleIntegerArrayProperty {
    protected ModelSuffixProperty(Properties properties, int propertyNum) throws RandomPropertyException {
        super(getGenericIntegerSplitWithRanges(properties, propertyNum, "modelSuffix", "model_suffix"));
    }

    public static ModelSuffixProperty getPropertyOrNull(Properties properties, int propertyNum) {
        try {
            return new ModelSuffixProperty(properties, propertyNum);
        } catch (RandomPropertyException var3) {
            return null;
        }
    }

    public @NotNull String[] getPropertyIds() {
        return new String[]{"modelSuffix", "model_suffix"};
    }

    protected int getValueFromEntity(ETFEntityRenderState entity) {
        int val = EMFManager.getInstance().lastModelSuffixOfEntity.get(entity.uuid());
        return Math.max(val, 0);
    }
}
