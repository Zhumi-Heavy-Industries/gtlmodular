package com.gtlmodular.mixin.eco;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets = "cn.dancingsnow.neoecoae.client.gui.crafting.ECOCraftConfirmScreen", remap = false)
public abstract class EcoForceNativeCraftMixin {

    @Inject(
        method = "usesBigOrderSubmission",
        require = 1,
        at = @At("HEAD"),
        cancellable = true,
        remap = false
    )
    private void gtlmodular$forceNativeSubmission(
        boolean forced, CallbackInfoReturnable<Boolean> cir
    ) {
        cir.setReturnValue(false);
    }
}
