package dev.magnesium.emf.utils;

import dev.magnesium.emf.models.parts.EMFModelPartRoot;

public interface IEMFCustomModelHolder {

    default boolean emf$hasModel() {
        return emf$getModel() != null;
    }

    EMFModelPartRoot emf$getModel();

    void emf$setModel(EMFModelPartRoot model);
}
