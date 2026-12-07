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
 * <p>ADD 的机器模式（三档配置页）是 ADD 自带的，本模组既不摘除也不追加；
 * 装不装线程仓都不影响它的表现。这里仅当结构里有线程仓时，把
 * {@code getThread()} 抬到 {@code min(上限, max(机器自身, 仓))}。
 */
@Mixin(value = MultipleRecipesMachine.class, remap = false, priority = 900)
public abstract class AddThreadHatchMixin {

    @Inject(method = "getThread", at = @At("RETURN"), cancellable = true)
    private void gtlmodular$threadHatchQuota(CallbackInfoReturnable<Integer> cir) {
        // 传入原始返回值，避免 ThreadHatchQuota 再回调 getThread() 造成无限递归。
        int effective = ThreadHatchQuota.effective(this, cir.getReturnValue());
        if (effective > 0) {
            // 含动力模块天花板（ThreadHatchQuota#effective 已 min(threadCap)）
            cir.setReturnValue(Math.max(cir.getReturnValue(), effective));
        }
    }
}
