package com.gtlmodular.mixin.gtceu;

import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.machine.feature.IOverclockMachine;
import com.gregtechceu.gtceu.api.machine.trait.RecipeLogic;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;

import com.gtlmodular.common.machine.fuel.AccelerateHatchLogic;
import com.gtlmodular.common.machine.fuel.OverclockHatchLogic;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = RecipeLogic.class, remap = false, priority = 1300)
public abstract class RecipeLogicAccelerateSetupMixin {

    @Shadow(remap = false)
    protected int duration;

    private static final double DEFAULT_OC_FACTOR = 0.25D;

    @Inject(method = "setupRecipe", at = @At("RETURN"), remap = false)
    private void gtlmodular$applyGainHatches(GTRecipe recipe, CallbackInfo ci) {
        if (recipe == null) {
            return;
        }
        RecipeLogic self = (RecipeLogic) (Object) this;
        int before = recipe.duration;

        GTRecipe adjusted = AccelerateHatchLogic.applyIfNeeded(self.getMachine(), recipe);

        // 否则同一档数会被乘两次。
        if (OverclockHatchLogic.enabled() && !OverclockHatchLogic.wasHandled(recipe)) {
            long maxEUt = maxOverclockVoltage(self.getMachine());
            if (maxEUt > 0L) {
                adjusted = OverclockHatchLogic.applyForLevels(
                    self.getMachine(), adjusted, maxEUt, DEFAULT_OC_FACTOR
                );
            }
        }

        if (adjusted == null || adjusted.duration == before) {
            return;
        }
        this.duration = Math.max(1, adjusted.duration);
    }

    /** 机器可用的超频电压；不支持超频的机器返回 0（= 不处理超频仓）。 */
    private static long maxOverclockVoltage(MetaMachine machine) {
        if (machine instanceof IOverclockMachine oc) {
            return oc.getOverclockVoltage();
        }
        return 0L;
    }
}
