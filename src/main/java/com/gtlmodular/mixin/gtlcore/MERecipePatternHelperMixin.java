package com.gtlmodular.mixin.gtlcore;

import com.gregtechceu.gtceu.api.machine.feature.IRecipeLogicMachine;
import com.gregtechceu.gtceu.api.machine.feature.multiblock.IMultiController;
import com.gregtechceu.gtceu.api.recipe.GTRecipeType;

import org.gtlcore.gtlcore.integration.ae2.handler.MERecipePatternHelper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

@Mixin(value = MERecipePatternHelper.class, remap = false)
public abstract class MERecipePatternHelperMixin {

    @Inject(method = "getActiveRecipeTypes", at = @At("RETURN"), cancellable = true, remap = false)
    private static void gtlmodular$expandAllOurRecipeTypes(
        List<IMultiController> controllers, CallbackInfoReturnable<Set<GTRecipeType>> cir
    ) {
        Set<GTRecipeType> original = cir.getReturnValue();
        Set<GTRecipeType> result = original == null ? new LinkedHashSet<>() : new LinkedHashSet<>(original);
        if (controllers == null) {
            cir.setReturnValue(result);
            return;
        }
        for (IMultiController controller : controllers) {
            if (controller == null || !controller.isFormed()) {
                continue;
            }
            if (!(controller.self() instanceof IRecipeLogicMachine machine)) {
                continue;
            }
            String className = machine.self().getClass().getName();
            if (!className.startsWith("com.gtlmodular.")) {
                continue;
            }
            GTRecipeType[] types = machine.getRecipeTypes();
            if (types == null) {
                continue;
            }
            for (GTRecipeType type : types) {
                if (type != null) {
                    result.add(type);
                }
            }
        }
        cir.setReturnValue(result);
    }
}
