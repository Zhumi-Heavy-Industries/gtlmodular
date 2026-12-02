package com.gtlmodular.mixin.enhancedcore;

import com.gregtechceu.gtceu.api.machine.MetaMachine;

import com.gtl.enhancedcore.common.assembly.AssemblyManagerIndex;
import com.gtlmodular.common.compat.PatternAssemblyManagerTargets;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(
    value = AssemblyManagerIndex.class,
    remap = false,
    priority = 1300
)
public abstract class AssemblyManagerTargetMixin {

    private static int gtlmodular$diagBudget = 16;

    @Inject(method = "isTarget", at = @At("HEAD"), cancellable = true, require = 0)
    private static void gtlmodular$acceptOwnAssemblies(
        MetaMachine machine, CallbackInfoReturnable<Boolean> cir
    ) {
        try {
            if (machine == null || !PatternAssemblyManagerTargets.isTarget(machine)) {
                return;
            }
            if (gtlmodular$diagBudget > 0) {
                gtlmodular$diagBudget--;
            }
            cir.setReturnValue(true);
        } catch (Throwable ignored) {
            // 兼容补丁失败只影响总成管理器是否列出我们，绝不牵连同机其它逻辑。
        }
    }
}
