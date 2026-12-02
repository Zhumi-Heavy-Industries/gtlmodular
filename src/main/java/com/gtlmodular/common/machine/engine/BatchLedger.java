package com.gtlmodular.common.machine.engine;

import com.gregtechceu.gtceu.api.capability.recipe.FluidRecipeCapability;
import com.gregtechceu.gtceu.api.capability.recipe.IRecipeCapabilityHolder;
import com.gregtechceu.gtceu.api.capability.recipe.ItemRecipeCapability;
import com.gregtechceu.gtceu.api.machine.feature.IRecipeLogicMachine;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;

import org.gtlcore.gtlcore.api.recipe.IParallelLogic;

public final class BatchLedger {

    private BatchLedger() {}

    private static final long PROBE_LIMIT = Integer.MAX_VALUE;

    public static boolean canSkip(IRecipeLogicMachine machine, GTRecipe recipe) {
        if (machine == null || recipe == null || recipe.inputs == null || recipe.inputs.isEmpty()) {
            return false;
        }
        IRecipeCapabilityHolder holder = machine.self() instanceof IRecipeCapabilityHolder h ? h : machine;
        try {
            boolean hasConsumableInput = recipe.inputs.keySet().stream()
                .anyMatch(
                    cap -> cap == ItemRecipeCapability.CAP || cap == FluidRecipeCapability.CAP
                );
            if (!hasConsumableInput) {
                return false;
            }
            long pool = IParallelLogic.getMaxParallel(holder, recipe, PROBE_LIMIT);
            return pool <= 0L;
        } catch (Throwable ignored) {
            return false;
        }
    }
}
