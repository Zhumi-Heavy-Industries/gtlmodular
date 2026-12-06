package com.gtlmodular.mixin;

import com.gtladd.gtladditions.api.machine.MultipleRecipesMachine;
import com.gtladd.gtladditions.engine.MultiModeRecipeLogic;
import com.gtlmodular.common.machine.engine.IThreadedRecipeMachine;
import com.gtlmodular.common.machine.thread.ThreadHatchQuota;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 取消 ADD 3.3 并发引擎的 {@code slotCount() = getThread() / 2} 折半。
 *
 * <p>折半来自 ADD 自己的 {@code IThreadedRecipeMachine.SLOT_DIVISOR = 2}：
 * {@code MultiModeRecipeLogic.slotCount()} 与 {@code MultipleRecipesMachine.getThreads()}
 * 都按「2 条线程折 1 个并发槽」计算，不是本模组加的。本模组口径已改为
 * <b>线程仓给多少线程就是多少并发槽</b>，因此在这里只对「装了本模组线程仓」的机器
 * 绕过折半；没装仓的机器完全不受影响（仍走原生逻辑）。
 */
@Mixin(value = MultiModeRecipeLogic.class, priority = 900, remap = false)
public abstract class ThreadSlotNoHalvingMixin {

    @Inject(method = "slotCount", at = @At("HEAD"), cancellable = true, remap = false)
    private void gtlmodular$noSlotHalving(CallbackInfoReturnable<Integer> cir) {
        MultiModeRecipeLogic self = (MultiModeRecipeLogic) (Object) this;
        Object machine = self.machine();
        if (machine == null || ThreadHatchQuota.total(machine) <= 0) {
            return;
        }
        int threads;
        if (machine instanceof IThreadedRecipeMachine threaded) {
            // gtlmodular 机器：min(天花板, max(机器自身, 仓))
            threads = threaded.effectiveThreads();
        } else if (machine instanceof MultipleRecipesMachine multiple) {
            // Enhancedcore 复合机器：getThread() 已是 max(机器自身, 仓)
            threads = Math.max(1, multiple.getThread());
        } else {
            threads = ThreadHatchQuota.total(machine);
        }
        cir.setReturnValue(Math.max(1, threads));
    }
}
