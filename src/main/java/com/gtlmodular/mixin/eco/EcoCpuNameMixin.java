package com.gtlmodular.mixin.eco;

import net.minecraft.network.chat.Component;

import cn.dancingsnow.neoecoae.crafting.execution.ECOCraftingCPU;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = ECOCraftingCPU.class, remap = false)
public abstract class EcoCpuNameMixin {

    @Inject(method = "getName", require = 1, at = @At("RETURN"), cancellable = true, remap = false)
    private void gtlmodular$fallbackName(CallbackInfoReturnable<Component> cir) {
        if (cir.getReturnValue() == null) {
            cir.setReturnValue(Component.literal("ECO CPU"));
        }
    }
}
