package com.gtlmodular.common.machine.engine;

import com.gregtechceu.gtceu.api.machine.feature.multiblock.IMultiController;
import com.gregtechceu.gtceu.api.machine.feature.multiblock.IMultiPart;
import com.gregtechceu.gtceu.api.machine.trait.RecipeLogic;

import com.gtlmodular.common.machine.thread.IThreadHatchPart;
import org.gtlcore.gtlcore.api.machine.trait.IRecipeCapabilityMachine;

public interface IThreadedRecipeMachine {

    int baseThreads();

    int parallelMultiplier();

    default boolean usesParallelHatch() {
        return true;
    }

    default int effectiveParallel() {
        long parallel = Math.max(1L, parallelMultiplier());
        if (usesParallelHatch() && this instanceof IRecipeCapabilityMachine capabilityMachine) {
            var hatch = capabilityMachine.getParallelHatch();
            if (hatch != null) {
                parallel *= Math.max(1L, hatch.getCurrentParallel());
            }
        }
        return (int) Math.min(Integer.MAX_VALUE, parallel);
    }

    default int threadHatchThreads() {
        if (!(this instanceof IMultiController controller)) {
            return 0;
        }
        long total = 0L;
        for (IMultiPart part : controller.getParts()) {
            if (part instanceof IThreadHatchPart hatch) {
                total += Math.max(0, hatch.getThreads());
                if (total >= Integer.MAX_VALUE) {
                    return Integer.MAX_VALUE;
                }
            }
        }
        return (int) total;
    }

    default int effectiveThreads() {
        int hatch = threadHatchThreads();
        return Math.max(1, hatch > 0 ? hatch : baseThreads());
    }

    default boolean threadHatchRepeatedRecipes() {
        if (!(this instanceof IMultiController controller)) {
            return true;
        }
        for (IMultiPart part : controller.getParts()) {
            if (part instanceof IThreadHatchPart hatch && !hatch.isRepeatedRecipes()) {
                return false;
            }
        }
        return true;
    }

    default boolean threadHatchIndependent() {
        if (!(this instanceof IMultiController controller)) {
            return true;
        }
        boolean found = false;
        for (IMultiPart part : controller.getParts()) {
            if (part instanceof IThreadHatchPart hatch) {
                found = true;
                if (!hatch.isIndependentThread()) {
                    return false;
                }
            }
        }
        return true;
    }

    default boolean engineRequiresThreadHatch() {
        return false;
    }

    default RecipeLogic createEngineFallbackLogic() {
        return null;
    }
}
