package com.gtlmodular.common.compat;

import com.gregtechceu.gtceu.api.machine.feature.IRecipeLogicMachine;
import com.gregtechceu.gtceu.api.machine.multiblock.WorkableElectricMultiblockMachine;

import java.lang.reflect.Method;
import java.util.Map;
import java.util.WeakHashMap;

public final class EnhancedcoreIvModeCompat {

    private static final String SCOPE_CLASS = "com.gtl.enhancedcore.common.recipe.iv.IvMachineScope";
    private static final long CACHE_TICKS = 20L;

    private static final Map<Object, Cached> CACHE = new WeakHashMap<>();

    private static boolean resolved;
    private static Method crossRecipeEnabled;

    private EnhancedcoreIvModeCompat() {}

    public static boolean suppressesModeSwitch(IRecipeLogicMachine controller, long gameTime) {
        if (controller == null) {
            return false;
        }
        Object machine;
        try {
            machine = controller.self();
        } catch (RuntimeException failed) {
            return false;
        }
        return crossRecipeOn(machine, gameTime);
    }

    static boolean crossRecipeOn(Object machine, long gameTime) {
        if (machine == null) {
            return false;
        }
        Method judge = judge();
        if (judge == null) {
            return false;
        }
        Cached previous = CACHE.get(machine);
        if (previous != null && gameTime >= previous.tick && gameTime - previous.tick < CACHE_TICKS) {
            return previous.value;
        }
        boolean value;
        try {
            value = Boolean.TRUE.equals(judge.invoke(null, machine));
        } catch (ReflectiveOperationException | LinkageError failed) {
            value = false;
        }
        CACHE.put(machine, new Cached(gameTime, value));
        return value;
    }

    private static Method judge() {
        if (resolved) {
            return crossRecipeEnabled;
        }
        resolved = true;
        try {
            Class<?> scope = Class.forName(SCOPE_CLASS);
            try {
                crossRecipeEnabled = scope.getMethod("crossRecipeEnabled", Object.class);
            } catch (NoSuchMethodException objectOverloadMissing) {
                crossRecipeEnabled = scope.getMethod(
                    "crossRecipeEnabled", WorkableElectricMultiblockMachine.class
                );
            }

        } catch (ClassNotFoundException notInstalled) {

        } catch (ReflectiveOperationException | LinkageError failed) {

        }
        return crossRecipeEnabled;
    }

    private record Cached(long tick, boolean value) {}
}
