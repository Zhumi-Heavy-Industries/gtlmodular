package com.gtlmodular.common.machine.fuel;

import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.machine.feature.multiblock.IMultiController;
import com.gregtechceu.gtceu.api.machine.feature.multiblock.IMultiPart;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.OverclockingLogic;
import com.gregtechceu.gtceu.api.recipe.logic.OCParams;
import com.gregtechceu.gtceu.api.recipe.logic.OCResult;
import com.gregtechceu.gtceu.common.data.GTRecipeModifiers;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * @author 小爱与大肥鱼
 */
public final class OverclockProfiles {

    private OverclockProfiles() {}

    public static final OverclockingLogic DEFAULT_LOGIC = OverclockingLogic.PERFECT_OVERCLOCK_SUBTICK;

    @Nullable
    public static GTRecipe apply(
        @NotNull MetaMachine machine,
        @NotNull GTRecipe recipe,
        @NotNull OCParams params,
        @NotNull OCResult result
    ) {
        return apply(machine, recipe, params, result, logicFor(machine));
    }

    @Nullable
    public static GTRecipe apply(
        @NotNull MetaMachine machine,
        @NotNull GTRecipe recipe,
        @NotNull OCParams params,
        @NotNull OCResult result,
        @NotNull OverclockingLogic logic
    ) {
        return GTRecipeModifiers.ELECTRIC_OVERCLOCK
            .apply(logic)
            .apply(machine, recipe, params, result);
    }

    @NotNull
    public static OverclockingLogic logicFor(@NotNull MetaMachine machine) {
        IOverclockHatchPart hatch = findOverclockHatch(machine);
        if (hatch != null) {
            return new OverclockingLogic(
                hatch.getOverclockDurationFactor(), OverclockingLogic.STD_VOLTAGE_FACTOR, true
            );
        }
        if (machine instanceof ISpeedEnergyOverclockable se) {
            return se.overclockLogic();
        }
        return DEFAULT_LOGIC;
    }

    @Nullable
    public static IOverclockHatchPart findOverclockHatch(@NotNull MetaMachine machine) {
        if (!(machine instanceof IMultiController controller) || !controller.isFormed()) {
            return null;
        }
        IOverclockHatchPart found = null;
        for (IMultiPart part : controller.getParts()) {
            if (part instanceof IOverclockHatchPart hatch && hatch.isOverclockActive()) {
                found = hatch;
            }
        }
        return found;
    }

    public static void addOverclockDisplayLine(
        @NotNull MetaMachine machine, @NotNull List<Component> lines
    ) {
        IOverclockHatchPart hatch = findOverclockHatch(machine);
        if (hatch != null) {
            double pct = hatch.getOverclockDurationFactor() * 100.0;
            lines.add(
                Component.translatable("gtlmodular.overclock_hatch.display", num(pct))
                    .withStyle(ChatFormatting.AQUA)
            );
        } else {
            lines.add(
                Component.translatable("gtlmodular.overclock_hatch.display.default")
                    .withStyle(ChatFormatting.DARK_GRAY)
            );
        }
    }

    private static String num(double value) {
        if (value == Math.floor(value) && !Double.isInfinite(value)) {
            return Long.toString((long) value);
        }
        return Double.toString(value);
    }
}
