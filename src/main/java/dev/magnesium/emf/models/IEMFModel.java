package dev.magnesium.emf.models;

import dev.magnesium.emf.models.parts.EMFModelPartRoot;

public interface IEMFModel {


    boolean emf$isEMFModel();

    EMFModelPartRoot emf$getEMFRootModel();

}
