package com.gtlmodular.mixin.enhancedcore;

import com.gregtechceu.gtceu.api.machine.MultiblockMachineDefinition;

import com.gtl.enhancedcore.common.machine.galaxy.GalaxyEngineSupport;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = GalaxyEngineSupport.class, remap = false)
public abstract class GalaxyEngineTooltipMixin {

    // Enhancedcore uses this query only to decide whether to append the engine tooltip.
    @Inject(method = "supports", at = @At("HEAD"), cancellable = true)
    private static void gtlmodular$skipEngineTooltipCheck(
        MultiblockMachineDefinition definition,
        CallbackInfoReturnable<Boolean> callback
    ) {
        callback.setReturnValue(false);
    }
}
