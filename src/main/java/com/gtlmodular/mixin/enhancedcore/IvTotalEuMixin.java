package com.gtlmodular.mixin.enhancedcore;

import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.machine.feature.IOverclockMachine;
import com.gregtechceu.gtceu.api.machine.trait.RecipeLogic;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.RecipeHelper;

import com.gtlmodular.common.machine.fuel.AccelerateHatchLogic;
import com.gtlmodular.common.machine.fuel.OverclockHatchLogic;
import org.gtlcore.gtlcore.common.machine.trait.MultipleRecipesLogic;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = MultipleRecipesLogic.class, remap = false)
public abstract class IvTotalEuMixin {

    @Inject(method = "getTotalEuOfRecipe", at = @At("RETURN"), cancellable = true, remap = false)
    private void gtlmodular$scaleByHatches(GTRecipe recipe, CallbackInfoReturnable<Double> cir) {
        Double totalEu = cir.getReturnValue();
        if (totalEu == null || !(totalEu > 0.0D) || recipe == null) {
            return;
        }
        MetaMachine machine = ((RecipeLogic) (Object) this).getMachine();
        if (machine == null) {
            return;
        }
        int original = recipe.duration;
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

        if (adjusted <= 0 || adjusted == original) {
            return;
        }
        cir.setReturnValue(totalEu * ((double) adjusted / (double) original));
    }
}
