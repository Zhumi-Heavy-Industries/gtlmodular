package com.gtlmodular.mixin.gtceu;

import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.logic.OCParams;
import com.gregtechceu.gtceu.api.recipe.logic.OCResult;
import com.gregtechceu.gtceu.common.data.GTRecipeModifiers;

import com.gtlmodular.common.machine.fuel.OverclockHatchLogic;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = GTRecipeModifiers.ElectricOverclockModifier.class, remap = false)
public abstract class OverclockHatchEntryMixin {

    @Inject(method = "apply", at = @At("HEAD"), remap = false)
    private void gtlmodular$enter(
        MetaMachine machine,
        GTRecipe recipe,
        OCParams params,
        OCResult result,
        CallbackInfoReturnable<GTRecipe> cir
    ) {
        OverclockHatchLogic.enter(machine);
    }

    /** 正常返回（含提前 {@code return null}）时清理，避免串到别的机器。 */
    @Inject(method = "apply", at = @At("RETURN"), remap = false)
    private void gtlmodular$exit(
        MetaMachine machine,
        GTRecipe recipe,
        OCParams params,
        OCResult result,
        CallbackInfoReturnable<GTRecipe> cir
    ) {
        OverclockHatchLogic.exit(machine);
    }
}
