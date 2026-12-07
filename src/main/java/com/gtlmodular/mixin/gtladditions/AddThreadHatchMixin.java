package com.gtlmodular.mixin.gtladditions;

import com.gtlmodular.common.machine.thread.ThreadHatchQuota;
import com.gtladd.gtladditions.api.machine.MultipleRecipesMachine;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * ADD 机器的线程仓接入：只提供线程数。
 *
 * <p>分两类（判定见 {@link com.gtlmodular.common.mode.AddModeOwnership}）：
 * <ol>
 *   <li><b>本身已有 ADD 模式</b>：我们什么都不加、不改页签，线程仓只提供线程数，
 *       最终线程取 {@code max(机器自身, 仓)} —— 仓更高就以仓为准，仓更低不降级；</li>
 *   <li><b>本身没有 ADD 模式</b>：由本模组补 ADD 模式页，线程以仓为准。</li>
 * </ol>
 *
 * <h2>为什么并发档要抬到 2 倍</h2>
 * <p>ADD 的 {@code getThreads()} 固定是 {@code getThread() / SLOT_DIVISOR}（= 2）。
 * 并发档把 {@code getThread()} 反向补偿成 {@code 2 × 实际线程}：
 * 上游 {@code getThreads()} 与 {@code MultiModeRecipeLogic.slotCount()} 都回到实际线程数，
 * 不改写上游任何常量。均分 / 极限档不并发，原样返回。
 */
@Mixin(value = MultipleRecipesMachine.class, remap = false, priority = 900)
public abstract class AddThreadHatchMixin {

    @Inject(method = "getThread", at = @At("RETURN"), cancellable = true)
    private void gtlmodular$threadHatchQuota(CallbackInfoReturnable<Integer> cir) {
        // 没装线程仓：保持上游原值，引擎与显示都回到原生口径。
        if (ThreadHatchQuota.total(this) <= 0) {
            return;
        }
        int effective;
        if ((Object) this
                instanceof com.gtlmodular.common.machine.engine.IThreadedRecipeMachine threaded) {
            // 本模组机器：与 AddThreadedRecipeLogic#slotCount() 同一口径（装了仓以仓为准）。
            effective = Math.max(1, threaded.effectiveThreads());
        } else if (com.gtlmodular.common.mode.AddModeOwnership.gated(this)) {
            // 其它没有 ADD 模式的机器（如增强版复合机器）：由本模组补模式，线程以仓为准。
            effective = Math.max(1, ThreadHatchQuota.total(this));
        } else {
            // 本身已有 ADD 模式的机器：线程仓只提供线程数，取 max(机器自身, 仓)。
            effective = ThreadHatchQuota.effective(this, cir.getReturnValue());
        }
        if (effective <= 0 || !concurrent()) {
            return;
        }
        // 上游 getThreads() = getThread() / 2；补偿后正好等于实际线程数。
        cir.setReturnValue((int) Math.min(Integer.MAX_VALUE, 2L * effective));
    }

    /** 当前是否处于 ADD 的并发档（三档机器的 addMode.isConcurrent）。 */
    private boolean concurrent() {
        return (Object) this instanceof com.gtladd.gtladditions.api.machine.IGTLAddMachine add
                && add.getAddMode().isConcurrent();
    }
}
