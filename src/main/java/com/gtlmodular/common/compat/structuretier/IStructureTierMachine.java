package com.gtlmodular.common.compat.structuretier;

/** 3.6 {@code IStructureTierMachine} 的本地替身。 */
public interface IStructureTierMachine {

    String RECIPE_TIER = "CATier";

    StructureTierTrait getStructureTierTrait();

    TierRequirement tierRequirement(int tier);
}
