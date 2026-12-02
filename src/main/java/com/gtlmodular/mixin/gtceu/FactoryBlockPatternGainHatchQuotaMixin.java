package com.gtlmodular.mixin.gtceu;

import com.gregtechceu.gtceu.api.pattern.BlockPattern;
import com.gregtechceu.gtceu.api.pattern.FactoryBlockPattern;

import com.gtlmodular.common.machine.fuel.AccelerateHatchPredicate;
import com.gtlmodular.common.machine.fuel.HatchQuotaRepair;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = FactoryBlockPattern.class, remap = false)
public abstract class FactoryBlockPatternGainHatchQuotaMixin {

    @Inject(method = "build", at = @At("RETURN"), remap = false)
    private void gtlmodular$normalizeGainHatches(CallbackInfoReturnable<BlockPattern> cir) {
        HatchQuotaRepair.normalizePattern(
            cir.getReturnValue(), AccelerateHatchPredicate.shouldExtend()
        );
    }
}
