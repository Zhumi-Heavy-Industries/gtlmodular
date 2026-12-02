package com.gtlmodular.common.machine.engine;

import com.gregtechceu.gtceu.api.machine.feature.IRecipeLogicMachine;
import com.gregtechceu.gtceu.api.machine.trait.RecipeLogic;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;

import org.gtlcore.gtlcore.api.machine.trait.ILockRecipe;
import org.gtlcore.gtlcore.api.recipe.RecipeRunnerHelper;
import org.jetbrains.annotations.Nullable;

public final class LockRecipeSupport {

    private LockRecipeSupport() {}

    @Nullable
    private static ILockRecipe lockOf(@Nullable RecipeLogic logic) {
        return logic instanceof ILockRecipe l ? l : null;
    }

    @Nullable
    public static GTRecipe lockedRecipe(@Nullable RecipeLogic logic) {
        ILockRecipe l = lockOf(logic);
        if (l == null || !l.isLock()) {
            return null;
        }
        try {
            return l.getLockRecipe();
        } catch (Throwable ignored) {
            return null;
        }
    }

    public static boolean isAllowed(@Nullable RecipeLogic logic, @Nullable GTRecipe candidate) {
        ILockRecipe l = lockOf(logic);
        if (l == null || !l.isLock() || candidate == null) {
            return true;
        }
        GTRecipe locked = null;
        try {
            locked = l.getLockRecipe();
        } catch (Throwable ignored) {
            return true;
        }
        if (locked == null) {
            return true;
        }
        return sameRecipe(locked, candidate);
    }

    public static void remember(@Nullable RecipeLogic logic, @Nullable GTRecipe raw) {
        if (raw == null) {
            return;
        }
        ILockRecipe l = lockOf(logic);
        if (l == null || !l.isLock()) {
            return;
        }
        try {
            if (l.getLockRecipe() == null) {
                l.setLockRecipe(raw);
            }
        } catch (Throwable ignored) {}
    }

    public static boolean stillValid(
        IRecipeLogicMachine machine,
        @Nullable RecipeLogic logic,
        @Nullable GTRecipe locked,
        boolean runningNow
    ) {
        if (locked == null || machine == null) {
            return true;
        }
        if (runningNow) {
            return true;
        }
        try {
            if (!RecipeRunnerHelper.matchRecipeInput(machine, locked)) {
                return false;
            }
            if (!locked.matchTickRecipe(machine).isSuccess()) {
                return false;
            }
            return locked.checkConditions(logic).isSuccess();
        } catch (Throwable ignored) {
            return true;
        }
    }

    private static boolean sameRecipe(GTRecipe a, GTRecipe b) {
        if (a == b) {
            return true;
        }
        if (a == null || b == null) {
            return false;
        }
        var idA = a.getId();
        var idB = b.getId();
        return idA != null && idA.equals(idB);
    }
}
