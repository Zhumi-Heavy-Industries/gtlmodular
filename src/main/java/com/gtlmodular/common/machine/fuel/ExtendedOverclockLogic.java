package com.gtlmodular.common.machine.fuel;

import com.gregtechceu.gtceu.api.capability.IEnergyContainer;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.machine.multiblock.WorkableElectricMultiblockMachine;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.OverclockingLogic;
import com.gregtechceu.gtceu.api.recipe.RecipeHelper;
import com.gregtechceu.gtceu.api.recipe.logic.OCParams;
import com.gregtechceu.gtceu.api.recipe.logic.OCResult;

import com.gtlmodular.common.config.GTLModularConfig;

public final class ExtendedOverclockLogic {

    private ExtendedOverclockLogic() {}

    private static final int HARD_MAX_LEVELS = 16;

    public static boolean enabled() {
        return GTLModularConfig.isExtendedOverclockEnabled();
    }

    public static GTRecipe apply(MetaMachine machine, GTRecipe recipe) {
        if (recipe == null || machine == null || !enabled()) {
            return recipe;
        }
        OverclockHatchPartMachine hatch = OverclockHatchLogic.find(machine);
        if (hatch == null) {
            return recipe;
        }
        long eut = RecipeHelper.getInputEUt(recipe);
        if (eut <= 0L) {
            return recipe;
        }
        long budget = powerBudget(machine);
        if (budget <= eut) {
            return recipe;
        }

        int limit = Math.min(
            HARD_MAX_LEVELS,
            Math.max(0, GTLModularConfig.getExtendedOverclockMaxLevels())
        );
        int levels = 0;
        for (long probe = eut; levels < limit && probe <= budget / 4L; probe *= 4L) {
            levels++;
        }
        if (levels <= 0) {
            return recipe;
        }

        OCParams params = new OCParams();
        params.initialize(eut, recipe.duration, levels);
        OCResult result = new OCResult();
        OverclockingLogic.standardOverclockingLogic(
            params,
            result,
            budget,
            hatch.getOverclockDurationFactor(),
            OverclockingLogic.STD_VOLTAGE_FACTOR
        );

        int applied = result.getOcLevel();
        int duration = result.getDuration();
        long newEut = result.getEut();
        if (applied <= 0 || duration < 1 || newEut <= 0L) {
            return recipe;
        }

        RecipeHelper.setInputEUt(recipe, newEut);
        recipe.duration = duration;
        recipe.ocTier += applied;
        return recipe;
    }

    private static long powerBudget(MetaMachine machine) {
        long cap = GTLModularConfig.getExtendedOverclockPowerCap();
        if (cap > 0L) {
            return cap;
        }
        if (!(machine instanceof WorkableElectricMultiblockMachine workable)) {
            return 0L;
        }
        IEnergyContainer container = workable.getEnergyContainer();
        if (container == null) {
            return 0L;
        }
        long voltage = Math.max(0L, container.getInputVoltage());
        long amperage = Math.max(0L, container.getInputAmperage());
        if (voltage <= 0L || amperage <= 0L) {
            return 0L;
        }
        return saturatedMultiply(voltage, amperage);
    }

    /** 饱和乘（避免电压 × 电流越界成负数）。 */
    private static long saturatedMultiply(long a, long b) {
        if (a <= 0L || b <= 0L) {
            return 0L;
        }
        return b > 0L && a > Long.MAX_VALUE / b ? Long.MAX_VALUE : a * b;
    }
}
