package com.gtlmodular.mixin.enhancedcore;

import com.gregtechceu.gtceu.api.machine.feature.IOverclockMachine;
import com.gregtechceu.gtceu.api.machine.multiblock.WorkableMultiblockMachine;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.RecipeHelper;

import com.gtl.enhancedcore.common.recipe.GalaxyBatchAccounting;
import com.gtl.enhancedcore.common.recipe.iv.IvNativeEngine;
import com.gtladd.gtladditions.api.machine.trait.IWirelessNetworkEnergyHandler;
import com.gtlmodular.common.machine.fuel.AccelerateHatchLogic;
import com.gtlmodular.common.machine.fuel.OverclockHatchLogic;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.Slice;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.math.BigInteger;

@Mixin(value = IvNativeEngine.class, remap = false)
public abstract class IvNativeEngineGainHatchMixin {

    @Unique
    private static final String GTLMODULAR$PREPARE = "prepare(Lcom/gtl/enhancedcore/common/recipe/iv/IvNativeEngine$Ref;JJLjava/lang/String;)V";
    @Unique
    private static final String GTLMODULAR$CHECK_CONDITIONS = "Lcom/gregtechceu/gtceu/api/recipe/GTRecipe;checkConditions(Lcom/gregtechceu/gtceu/api/machine/trait/RecipeLogic;)Lcom/gregtechceu/gtceu/api/recipe/GTRecipe$ActionResult;";

    @Shadow
    @Final
    private WorkableMultiblockMachine machine;

    @Redirect(
        method = GTLMODULAR$PREPARE,
        at = @At(
            value = "FIELD",
            target = "Lcom/gregtechceu/gtceu/api/recipe/GTRecipe;duration:I",
            opcode = Opcodes.GETFIELD
        ),
        slice = @Slice(to = @At(value = "INVOKE", target = GTLMODULAR$CHECK_CONDITIONS)),
        require = 1
    )
    private int gtlmodular$costDuration(GTRecipe recipe) {
        return gtlmodular$adjustDuration(recipe);
    }

    @Inject(
        method = GTLMODULAR$PREPARE,
        at = @At(value = "INVOKE", target = GTLMODULAR$CHECK_CONDITIONS),
        require = 1
    )
    private void gtlmodular$planTiming(
        CallbackInfo ci,
        @Local(index = 10) LocalRef<GTRecipe> timingRef,
        @Local IWirelessNetworkEnergyHandler wireless,
        @Local(index = 12) LocalRef<BigInteger> wirelessEUt,
        @Local(index = 13) BigInteger wirelessTotal
    ) {
        GTRecipe timing = timingRef.get();
        int duration = gtlmodular$adjustDuration(timing);
        if (
            wireless != null && wirelessTotal != null &&
                wirelessEUt.get().multiply(BigInteger.valueOf(duration)).compareTo(wirelessTotal) < 0
        ) {
            // 总电费已经计入增益仓折算。时长缩短后，让原引擎重新安排每 tick 的扣电。
            BigInteger power = wireless.getMaxAvailableEnergy().max(wirelessEUt.get()).max(BigInteger.ONE);
            var plan = GalaxyBatchAccounting.plan(wirelessTotal, duration, power);
            if (plan == null) {
                return;
            }
            duration = plan.duration();
            wirelessEUt.set(plan.eut());
        }
        if (duration != timing.duration) {
            GTRecipe adjusted = timing.copy();
            adjusted.duration = duration;
            timingRef.set(adjusted);
        }
    }

    @Unique
    private int gtlmodular$adjustDuration(GTRecipe recipe) {
        int duration = recipe.duration;
        if (duration <= 0) {
            return duration;
        }
        int adjusted = AccelerateHatchLogic.applyToDuration(machine, duration, RecipeHelper.getRecipeEUtTier(recipe));
        long maxEUt = machine instanceof IOverclockMachine oc ? oc.getOverclockVoltage() : 0L;
        return OverclockHatchLogic.applyToDuration(
            machine, adjusted, maxEUt, RecipeHelper.getInputEUt(recipe), 0.25D
        );
    }
}
