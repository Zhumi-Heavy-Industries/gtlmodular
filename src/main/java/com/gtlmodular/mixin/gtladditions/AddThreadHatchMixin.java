package com.gtlmodular.mixin.gtladditions;

import com.gregtechceu.gtceu.api.gui.fancy.ConfiguratorPanel;
import com.gtlmodular.common.machine.thread.ThreadHatchQuota;
import com.gtlmodular.common.mode.AddModePanelGate;
import com.gtladd.gtladditions.api.machine.MultipleRecipesMachine;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * ADD 机器的线程仓接入。
 *
 * <ul>
 *   <li>装了线程仓：线程数 = {@code min(上限, max(机器自身, 仓))}；</li>
 *   <li>没装线程仓：不进入 ADD 线程引擎（{@code engineEngaged=false}），退回原生逻辑，
 *       并且不显示「GTLADD 机器配置」页。</li>
 * </ul>
 *
 * <p>「机器配置页」的显隐在面板每帧绘制时再同步一次（见 {@code ConfiguratorPanelGateMixin}），
 * 所以拆/装线程仓不需要重开界面，也不只在成形时判断。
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

    @Inject(method = "engineEngaged", at = @At("RETURN"), cancellable = true)
    private void gtlmodular$gateEngine(CallbackInfoReturnable<Boolean> cir) {
        if (ThreadHatchQuota.total(this) <= 0) {
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "attachConfigurators", at = @At("TAIL"))
    private void gtlmodular$gateModePage(ConfiguratorPanel panel, CallbackInfo ci) {
        AddModePanelGate.attach(panel, this);
    }
}
