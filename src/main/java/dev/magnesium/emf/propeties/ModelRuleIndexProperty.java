package dev.magnesium.emf.propeties;

import org.jetbrains.annotations.NotNull;
import dev.magnesium.emf.EMFManager;
import dev.magnesium.etf.features.property_reading.properties.RandomProperty;
import dev.magnesium.etf.features.property_reading.properties.generic_properties.SimpleIntegerArrayProperty;
import dev.magnesium.etf.features.state.ETFEntityRenderState;
import dev.magnesium.etf.utils.ETFEntity;

import java.util.Properties;

public class ModelRuleIndexProperty extends SimpleIntegerArrayProperty {
    protected ModelRuleIndexProperty(Properties properties, int propertyNum) throws RandomProperty.RandomPropertyException {
        super(getGenericIntegerSplitWithRanges(properties, propertyNum, "modelRule", "model_rule"));
    }

    public static ModelRuleIndexProperty getPropertyOrNull(Properties properties, int propertyNum) {
        try {
            return new ModelRuleIndexProperty(properties, propertyNum);
        } catch (RandomProperty.RandomPropertyException var3) {
            return null;
        }
    }

    public @NotNull String[] getPropertyIds() {
        return new String[]{"modelRule", "model_rule"};
    }

    protected int getValueFromEntity(ETFEntityRenderState entity) {
        return EMFManager.getInstance().lastModelRuleOfEntity.get(entity.uuid());
    }
}
