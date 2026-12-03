package com.gtlmodular.common.machine.fuel;

import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.machine.feature.multiblock.IMultiController;
import com.gregtechceu.gtceu.api.machine.feature.multiblock.IMultiPart;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.OverclockingLogic;
import com.gregtechceu.gtceu.api.recipe.RecipeHelper;

import com.gtlmodular.common.config.GTLModularConfig;

import java.util.ArrayDeque;
import java.util.IdentityHashMap;
import java.util.Map;

public final class OverclockHatchLogic {

    private OverclockHatchLogic() {}

    public static boolean enabled() {
        return GTLModularConfig.isExtendHatchesEnabled();
    }

    private static final ThreadLocal<ArrayDeque<MetaMachine>> CURRENT_MACHINE = ThreadLocal
        .withInitial(ArrayDeque::new);

    public static void enter(MetaMachine machine) {
        CURRENT_MACHINE.get().push(machine);
    }

    public static void exit(MetaMachine machine) {
        ArrayDeque<MetaMachine> stack = CURRENT_MACHINE.get();
        while (!stack.isEmpty()) {
            if (stack.pop() == machine) {
                break;
            }
        }
        if (stack.isEmpty()) {
            CURRENT_MACHINE.remove();
        }
    }

    public static OverclockingLogic override(OverclockingLogic original) {
        MetaMachine machine = CURRENT_MACHINE.get().peek();
        if (machine == null || !enabled()) {
            return original;
        }
        OverclockHatchPartMachine hatch = find(machine);
        if (hatch == null) {
            return original;
        }
        double factor = hatch.getOverclockDurationFactor();
        if (!(factor > 0.0D) || Double.isNaN(factor) || Double.isInfinite(factor)) {
            return original;
        }
        return new OverclockingLogic(factor, OverclockingLogic.STD_VOLTAGE_FACTOR, true);
    }

    public static OverclockHatchPartMachine find(MetaMachine machine) {
        if (!(machine instanceof IMultiController controller) || !controller.isFormed()) {
            return null;
        }
        for (IMultiPart part : controller.getParts()) {
            if (part instanceof OverclockHatchPartMachine hatch && hatch.isGainActive()) {
                return hatch;
            }
        }
        return null;
    }

    public static boolean shouldApply(MetaMachine machine) {
        return find(machine) != null;
    }

    public static GTRecipe applyForLevels(
        MetaMachine machine, GTRecipe recipe, long maxEUt, double defaultFactor
    ) {
        if (recipe == null || machine == null || !enabled()) {
            return recipe;
        }
        if (!(defaultFactor > 0.0D) || Double.isNaN(defaultFactor) || Double.isInfinite(defaultFactor)) {
            return recipe;
        }
        OverclockHatchPartMachine hatch = find(machine);
        if (hatch == null) {
            return recipe;
        }
        double factor = hatch.getOverclockDurationFactor();
        if (!(factor > 0.0D) || Double.isNaN(factor) || Double.isInfinite(factor)) {
            return recipe;
        }
        int levels = overclockLevels(maxEUt, RecipeHelper.getInputEUt(recipe));
        if (levels <= 0) {
            return recipe;
        }
        double ratio = Math.pow(factor / defaultFactor, levels);
        if (!(ratio > 0.0D) || Double.isNaN(ratio) || Double.isInfinite(ratio)) {
            return recipe;
        }
        long adjusted = Math.max(
            1L,
            Math.min(Integer.MAX_VALUE, (long) Math.floor(recipe.duration * ratio))
        );
        recipe.duration = (int) adjusted;
        return recipe;
    }

    public static int overclockLevels(long maxEUt, long recipeEUt) {
        if (maxEUt <= 0L || recipeEUt <= 0L || maxEUt <= recipeEUt) {
            return 0;
        }
        double ratio = (double) maxEUt / (double) recipeEUt;
        int levels = (int) Math.round(Math.log(ratio) / Math.log(4.0D));
        return Math.max(0, levels);
    }

    private static final Map<GTRecipe, Boolean> HANDLED = new IdentityHashMap<>();
    private static final int HANDLED_MAX = 2048;

    public static void markHandled(GTRecipe recipe) {
        if (recipe == null) {
            return;
        }
        synchronized (HANDLED) {
            HANDLED.put(recipe, Boolean.TRUE);
            if (HANDLED.size() > HANDLED_MAX) {
                HANDLED.clear();
                HANDLED.put(recipe, Boolean.TRUE);
            }
        }
    }

    public static boolean wasHandled(GTRecipe recipe) {
        if (recipe == null) {
            return false;
        }
        synchronized (HANDLED) {
            return HANDLED.containsKey(recipe);
        }
    }

    public static int applyToDuration(
        MetaMachine machine, int duration, long maxEUt, long recipeEUt, double defaultFactor
    ) {
        if (duration <= 0 || machine == null || !enabled()) {
            return duration;
        }
        if (!(defaultFactor > 0.0D)) {
            return duration;
        }
        OverclockHatchPartMachine hatch = find(machine);
        if (hatch == null) {
            return duration;
        }
        double factor = hatch.getOverclockDurationFactor();
        if (!(factor > 0.0D) || Double.isNaN(factor) || Double.isInfinite(factor)) {
            return duration;
        }
        int levels = overclockLevels(maxEUt, recipeEUt);
        if (levels <= 0) {
            return duration;
        }
        double ratio = Math.pow(factor / defaultFactor, levels);
        if (!(ratio > 0.0D) || Double.isNaN(ratio) || Double.isInfinite(ratio)) {
            return duration;
        }
        return (int) Math.max(1L, Math.min(Integer.MAX_VALUE, (long) Math.floor(duration * ratio)));
    }

    public static double currentFactor(MetaMachine machine) {
        OverclockHatchPartMachine hatch = find(machine);
        return hatch == null ? -1.0D : hatch.getOverclockDurationFactor();
    }
}
