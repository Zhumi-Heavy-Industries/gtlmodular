package com.gtlmodular.common.machine.fuel;

import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.machine.feature.multiblock.IMultiController;
import com.gregtechceu.gtceu.api.machine.feature.multiblock.IMultiPart;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.RecipeHelper;

import com.gtlmodular.common.config.GTLModularConfig;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.WeakHashMap;

public final class AccelerateHatchLogic {

    private AccelerateHatchLogic() {}

    public static AccelerateHatchPartMachine find(MetaMachine machine) {
        if (!(machine instanceof IMultiController controller) || !controller.isFormed()) {
            return null;
        }
        for (IMultiPart part : controller.getParts()) {
            if (part instanceof AccelerateHatchPartMachine hatch && hatch.isGainActive()) {
                return hatch;
            }
        }
        return null;
    }

    public static GTRecipe applyIfNeeded(MetaMachine machine, GTRecipe recipe) {
        if (recipe == null || machine == null || !AccelerateHatchPredicate.runtimeEnabled()) {
            return recipe;
        }
        AccelerateHatchPartMachine hatch = find(machine);
        if (hatch == null) {
            return recipe;
        }
        // 幂等：记住上一次本方法写出的结果；当前时长正好等于它就说明是
        int base = recipe.duration;
        if (base <= 0) {
            return recipe;
        }
        // 幂等：记住上一次本方法写出的结果；当前时长正好等于它 就说明是
        Integer last = lastResult(machine, recipe);
        if (last != null && last == base) {
            return recipe;
        }

        float maintFactor = GainHatchArbiter.enabled() ? GainHatchArbiter.maintenanceFactor(machine) : 1.0f;
        if (Float.compare(maintFactor, 1.0f) != 0) {
            float accFactor = accelerationFactor(hatch, recipe);
            if (accFactor >= maintFactor) {
                // 记下当前值用于幂等，避免 setupRecipe 重复调用时又走到这里。
                rememberResult(machine, recipe, recipe.duration);
                return recipe;
            }
            recipe.duration = Math.max(1, Math.round(recipe.duration / maintFactor));
        }

        GTRecipe result = AccelerateHatchPartMachine.applyTo(recipe, hatch.getPercentage(), hatch.getTier());
        if (result == recipe) {
            rememberResult(machine, recipe, recipe.duration);
        }
        return result;
    }

    private static float accelerationFactor(AccelerateHatchPartMachine hatch, GTRecipe recipe) {
        int reduction = hatch.getPercentage();
        int t = RecipeHelper.getRecipeEUtTier(recipe) - hatch.getTier();
        if (t > 0) {
            reduction = Math.min(100, reduction + 20 * t);
        }
        return reduction / 100.0f;
    }

    /** 机器 →（配方 id / 配方对象 → 上一次换算结果）。机器弱引用，不阻止回收。 */
    private static final Map<MetaMachine, Map<Object, Integer>> LAST_RESULTS = Collections
        .synchronizedMap(new WeakHashMap<>());

    private static Integer lastResult(MetaMachine machine, GTRecipe recipe) {
        synchronized (LAST_RESULTS) {
            Map<Object, Integer> byRecipe = LAST_RESULTS.get(machine);
            return byRecipe == null ? null : byRecipe.get(resultKey(recipe));
        }
    }

    private static void rememberResult(MetaMachine machine, GTRecipe recipe, int duration) {
        synchronized (LAST_RESULTS) {
            Map<Object, Integer> byRecipe = LAST_RESULTS.computeIfAbsent(machine, m -> new HashMap<>());
            if (byRecipe.size() > 512) {
                byRecipe.clear();
            }
            byRecipe.put(resultKey(recipe), duration);
        }
    }

    private static Object resultKey(GTRecipe recipe) {
        return recipe.id != null ? recipe.id : recipe;
    }

    public static int applyToDuration(MetaMachine machine, int duration, int recipeTier) {
        if (duration <= 0 || machine == null || !AccelerateHatchPredicate.runtimeEnabled()) {
            return duration;
        }
        AccelerateHatchPartMachine hatch = find(machine);
        if (hatch == null) {
            return duration;
        }
        int reduction = hatch.getPercentage();
        int t = recipeTier - hatch.getTier();
        if (t > 0) {
            reduction = Math.min(100, reduction + 20 * t);
        }
        return Math.max(1, duration * reduction / 100);
    }

    public static int currentPercentage(MetaMachine machine) {
        AccelerateHatchPartMachine hatch = find(machine);
        return hatch == null ? -1 : hatch.getPercentage();
    }

    /** 开关现读一次，供 mixin 快速短路（避免每条配方都去遍历部件表）。 */
    public static boolean enabled() {
        return GTLModularConfig.isAccelerateHatchAnyMultiblock();
    }
}
