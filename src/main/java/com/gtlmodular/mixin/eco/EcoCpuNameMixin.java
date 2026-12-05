package com.gtlmodular.mixin.eco;

import net.minecraft.network.chat.Component;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// NeoECOAE 包结构重构（对齐 1.21.1）后 CPU 迁至 grid.crafting.execution.cpu；保留旧路径以兼容旧版，缺失的目标仅告警。
@Mixin(
    targets = {
        "cn.dancingsnow.neoecoae.grid.crafting.execution.cpu.ECOCraftingCPU",
        "cn.dancingsnow.neoecoae.crafting.execution.ECOCraftingCPU"
    },
    remap = false
)
public abstract class EcoCpuNameMixin {

    @Inject(method = "getName", require = 1, at = @At("RETURN"), cancellable = true, remap = false)
    private void gtlmodular$fallbackName(CallbackInfoReturnable<Component> cir) {
        if (cir.getReturnValue() == null) {
            cir.setReturnValue(Component.literal("ECO CPU"));
        }
    }
}
