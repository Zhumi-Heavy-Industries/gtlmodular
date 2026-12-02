package com.gtlmodular.mixin.gtceu;

import com.gregtechceu.gtceu.api.machine.multiblock.PartAbility;
import com.gregtechceu.gtceu.api.pattern.Predicates;
import com.gregtechceu.gtceu.api.pattern.TraceabilityPredicate;

import com.gtlmodular.common.machine.fuel.ExtendHatchPredicate;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = Predicates.class, remap = false)
public abstract class PredicatesExtendHatchMixin {

    @Inject(method = "abilities", at = @At("RETURN"), cancellable = true, remap = false)
    private static void gtlmodular$allowExtendHatches(
        PartAbility[] abilities, CallbackInfoReturnable<TraceabilityPredicate> cir
    ) {
        if (!ExtendHatchPredicate.shouldExtend(abilities)) {
            return;
        }
        TraceabilityPredicate original = cir.getReturnValue();
        if (original == null) {
            return;
        }
        cir.setReturnValue(ExtendHatchPredicate.union(original));
    }
}
