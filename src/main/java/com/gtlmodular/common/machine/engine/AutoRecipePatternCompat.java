package com.gtlmodular.common.machine.engine;

import com.gregtechceu.gtceu.api.machine.feature.multiblock.IMultiController;
import com.gregtechceu.gtceu.api.machine.feature.multiblock.IMultiPart;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;

import org.gtlcore.gtlcore.common.machine.multiblock.part.ae.MERecipePatternBufferPartMachine;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

public final class AutoRecipePatternCompat {

    private AutoRecipePatternCompat() {}

    private record Cached(long revision, List<GTRecipe> recipes) {}

    private static final Map<MERecipePatternBufferPartMachine, Cached> CACHE = new WeakHashMap<>();

    public static List<GTRecipe> expandedRecipes(IMultiController controller) {
        if (controller == null || !controller.isFormed()) {
            return List.of();
        }
        List<GTRecipe> out = new ArrayList<>();
        try {
            for (IMultiPart part : controller.getParts()) {
                if (!(part instanceof MERecipePatternBufferPartMachine auto)) {
                    continue;
                }
                try {
                    long revision = auto.getConfigurationRevision();
                    Cached cached = CACHE.get(auto);
                    if (cached != null && cached.revision() == revision) {
                        out.addAll(cached.recipes());
                        continue;
                    }
                    List<GTRecipe> recipes = new ArrayList<>();
                    var patterns = auto.searchRecipes("", Set.of());
                    if (patterns != null) {
                        for (var pattern : patterns) {
                            if (pattern != null && pattern.recipe() != null) {
                                recipes.add(pattern.recipe());
                            }
                        }
                    }
                    CACHE.put(auto, new Cached(revision, List.copyOf(recipes)));
                    out.addAll(recipes);
                } catch (Throwable ignored) {}
            }
        } catch (Throwable ignored) {
            return out;
        }
        return out;
    }
}
