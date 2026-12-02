package com.gtlmodular.mixin.gtceu;

import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.OverclockingLogic;
import com.gregtechceu.gtceu.api.recipe.RecipeHelper;
import com.gregtechceu.gtceu.api.recipe.logic.OCParams;
import com.gregtechceu.gtceu.api.recipe.logic.OCResult;

import com.gtlmodular.common.machine.fuel.OverclockHatchLogic;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = RecipeHelper.class, remap = false)
public abstract class OverclockHatchLogicMixin {

    @ModifyVariable(method = "applyOverclock", at = @At("HEAD"), argsOnly = true, remap = false)
    private static OverclockingLogic gtlmodular$overrideLogic(OverclockingLogic logic) {
        return OverclockHatchLogic.override(logic);
    }

    @Inject(method = "applyOverclock", at = @At("RETURN"), remap = false)
    private static void gtlmodular$rememberLevels(
        OverclockingLogic logic,
        GTRecipe recipe,
        long maxOverclockVoltage,
        OCParams params,
        OCResult result,
        CallbackInfoReturnable<GTRecipe> cir
    ) {
        OverclockHatchLogic.markHandled(recipe);
    }
}
