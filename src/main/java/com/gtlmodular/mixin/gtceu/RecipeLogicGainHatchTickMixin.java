package com.gtlmodular.mixin.gtceu;

import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.machine.feature.IOverclockMachine;
import com.gregtechceu.gtceu.api.machine.trait.RecipeLogic;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.RecipeHelper;

import net.minecraft.server.level.ServerLevel;

import com.gtlmodular.common.machine.fuel.AccelerateHatchLogic;
import com.gtlmodular.common.machine.fuel.AccelerateHatchPredicate;
import com.gtlmodular.common.machine.fuel.OverclockHatchLogic;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.lang.reflect.Field;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.WeakHashMap;

@Mixin(value = RecipeLogic.class, remap = false, priority = 800)
public abstract class RecipeLogicGainHatchTickMixin {

    private static final Field GTLMODULAR$DURATION = gtlmodular$findDuration();

    private static Field gtlmodular$findDuration() {
        Class<?> type = RecipeLogic.class;
        while (type != null) {
            try {
                Field field = type.getDeclaredField("duration");
                field.setAccessible(true);
                return field;
            } catch (NoSuchFieldException ignored) {
                type = type.getSuperclass();
            }
        }
        return null;
    }

    @Inject(method = "serverTick", at = @At("RETURN"), remap = false)
    private void gtlmodular$applyGainHatches(CallbackInfo ci) {
        Field field = GTLMODULAR$DURATION;
        if (field == null) {
            return;
        }
        RecipeLogic self = (RecipeLogic) (Object) this;
        MetaMachine machine = self.getMachine();
        if (machine == null || machine.getDefinition() == null) {
            return;
        }
        if (machine.getLevel() == null || machine.getLevel().isClientSide()) {
            return;
        }
        GTRecipe recipe = self.getLastRecipe();
        if (recipe == null) {
            return;
        }
        gtlmodular$warnSuspiciousDuration(self, machine, recipe);
        gtlmodular$clampRunawayDuration(self, machine, recipe, field);
        if (!AccelerateHatchPredicate.runtimeEnabled() && !OverclockHatchLogic.enabled()) {
            return;
        }
        if (AccelerateHatchLogic.find(machine) == null && OverclockHatchLogic.find(machine) == null) {
            return;
        }
        try {
            int current = field.getInt(self);
            if (current <= 0) {
                return;
            }
            int original = gtlmodular$originalFor(machine, recipe);
            if (original <= 0) {
                return;
            }
            int adjusted = AccelerateHatchLogic.applyToDuration(
                machine, original, RecipeHelper.getRecipeEUtTier(recipe)
            );
            long maxEUt = machine instanceof IOverclockMachine oc ? oc.getOverclockVoltage() : 0L;
            adjusted = OverclockHatchLogic.applyToDuration(
                machine, adjusted, maxEUt, RecipeHelper.getInputEUt(recipe), 0.25D
            );
            if (adjusted > 0 && adjusted != current) {
                field.setInt(self, adjusted);
            }
        } catch (ReflectiveOperationException | RuntimeException ignored) {}
    }

    private static int gtlmodular$originalFor(MetaMachine machine, GTRecipe recipe) {
        synchronized (ORIGINALS) {
            Map<Object, Integer> byRecipe = ORIGINALS.computeIfAbsent(machine, m -> new HashMap<>());
            if (byRecipe.size() > 512) {
                byRecipe.clear();
            }
            Object key = recipe.id != null ? recipe.id : recipe;
            Integer cached = byRecipe.get(key);
            if (cached != null) {
                return cached;
            }
            int original = recipe.duration;
            if (original > 0) {
                byRecipe.put(key, original);
            }
            return original;
        }
    }

    /** 机器 →（配方 id / 配方对象 → 原始时长）。机器弱引用，不阻止回收；条目按机器上限清空。 */
    private static final Map<MetaMachine, Map<Object, Integer>> ORIGINALS = Collections
        .synchronizedMap(new WeakHashMap<>());

    private static final int SUSPICIOUS_DURATION = 100_000;

    private static final int RUNAWAY_RATIO = 64;

    private static final String SMALL_PCB_RECIPE_ID = "gtlmodular:small_pcb_factory";

    private static final Map<MetaMachine, Long> LAST_WARN = Collections.synchronizedMap(new WeakHashMap<>());

    private static void gtlmodular$clampRunawayDuration(
        RecipeLogic self, MetaMachine machine, GTRecipe recipe, Field field
    ) {
        try {
            int current = field.getInt(self);
            int original = recipe.duration;
            boolean smallPcb = recipe.id != null && "gtlmodular".equals(recipe.id.getNamespace()) &&
                "small_pcb_factory".equals(recipe.id.getPath());
            if (current <= SUSPICIOUS_DURATION && !smallPcb) {
                return;
            }
            if (original <= 0) {
                return;
            }
            String logicName = self.getClass().getName();
            if (
                logicName.startsWith("com.gtlmodular.") || logicName.contains("IvRecipeLogic") ||
                    logicName.contains("IvNative")
            ) {
                return;
            }
            int reference = original;
            var level = machine.getLevel();
            if (recipe.id != null && level instanceof ServerLevel serverLevel) {
                try {
                    var registered = serverLevel.getRecipeManager().byKey(recipe.id).orElse(null);
                    if (registered instanceof GTRecipe gt && gt.duration > 0) {
                        reference = gt.duration;
                    }
                } catch (Throwable ignored) {}
            }
            if ((long) current <= (long) reference * RUNAWAY_RATIO) {
                return;
            }
            field.setInt(self, Math.max(1, reference));
            long now = level == null ? 0L : level.getGameTime();
            Long last = LAST_WARN.get(machine);
            if (last == null || now - last >= 6000L) {
                LAST_WARN.put(machine, now);
            }
        } catch (Throwable ignored) {}
    }

    private static void gtlmodular$warnSuspiciousDuration(
        RecipeLogic self, MetaMachine machine, GTRecipe recipe
    ) {
        try {
            int duration = GTLMODULAR$DURATION == null ? 0 : GTLMODULAR$DURATION.getInt(self);
            if (duration <= SUSPICIOUS_DURATION) {
                return;
            }
            var level = machine.getLevel();
            long now = level == null ? 0L : level.getGameTime();
            Long last = LAST_WARN.get(machine);
            if (last != null && now - last < 6000L) {
                return;
            }
            LAST_WARN.put(machine, now);

        } catch (Throwable ignored) {}
    }
}
