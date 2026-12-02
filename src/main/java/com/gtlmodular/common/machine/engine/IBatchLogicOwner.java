package com.gtlmodular.common.machine.engine;

import com.gregtechceu.gtceu.api.capability.recipe.RecipeCapability;
import com.gregtechceu.gtceu.api.machine.trait.RecipeLogic;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.GTRecipeType;

import it.unimi.dsi.fastutil.objects.Object2IntMap;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Map;

public interface IBatchLogicOwner {

    RecipeLogic asRecipeLogic();

    Map<RecipeCapability<?>, Object2IntMap<?>> chanceCaches();

    default List<GTRecipe> meCachedCandidates(GTRecipeType type) {
        return List.of();
    }

    boolean hasRealItemOrFluidInput();

    default GTRecipe modifyRecipe(GTRecipe raw) {
        return raw;
    }

    default boolean acceptsCandidate(GTRecipe raw) {
        return true;
    }

    default boolean crossTableScan() {
        return true;
    }

    @Nullable
    default GTRecipe prefetchedCandidate() {
        return null;
    }

    default boolean usesStandardParallel() {
        return true;
    }

    default GTRecipe prepareBatch(GTRecipe raw) {
        return null;
    }
}
