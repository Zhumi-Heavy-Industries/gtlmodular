package com.gtlmodular.mixin;

import com.gregtechceu.gtceu.api.blockentity.MetaMachineBlockEntity;
import com.gtlmodular.common.machine.thread.ThreadHatchQuota;
import net.minecraft.nbt.CompoundTag;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import snownee.jade.api.Accessor;
import snownee.jade.api.BlockAccessor;

/**
 * 线程数的 Jade 口径修正：<b>装了线程仓就显示，没装就不动上游</b>。
 *
 * <p>GTLAdditions 的 {@code MachineModeProviderMixin} 在机器不是 {@code IThreadMachine}
 * 但配方逻辑是 {@code MultipleRecipesLogic} 时固定写入 {@code gtladditions_threads=64}。
 * 本模组的口径是 {@code max(机器自身, 线程仓)}。
 *
 * <p>★ 0.3.643：旧实现在「没装线程仓」时执行 {@code tag.remove("gtladditions_threads")}，
 * 把 ADD 原生机器（如量子虹吸矩阵）自带的 128 线程读数一并抹掉 ⇒ 玩家在 Jade 里看不到线程数。
 * 现在没装仓就<b>原样返回</b>，机器的原生读数保留。
 *
 * <p>注入点在 {@code @At("TAIL")}，优先级低于 ADD 的 mixin（默认 1000），
 * 保证在其 {@code @Overwrite} 之后执行。
 */
@Mixin(targets = "com.gregtechceu.gtceu.integration.jade.provider.MachineModeProvider",
        priority = 900, remap = false)
public abstract class MachineModeThreadDisplayMixin {

    @Inject(method = "appendServerData", at = @At("TAIL"), remap = false)
    private void gtlmodular$threadHatchOnly(CompoundTag tag, Accessor accessor, CallbackInfo ci) {
        if (!(accessor instanceof BlockAccessor blockAccessor)
                || !(blockAccessor.getBlockEntity() instanceof MetaMachineBlockEntity entity)) {
            return;
        }
        Object machine = entity.getMetaMachine();
        // ★ 0.3.660【铁律】只给<b>本模组自己的机器</b>写线程行。
        //   ADD 的机器（含量子虹吸矩阵）一律原样保留 —— 它的原生读数、并发档 /2 折半
        //   都是 ADD 自己的设计，我们不介入、不重算、不覆盖。
        if (!(machine instanceof com.gtlmodular.common.machine.engine.IThreadedRecipeMachine)) {
            return;
        }
        // 没装线程仓 ⇒ 不动上游（保留 ADD / gtlcore 自己的线程读数）。
        if (ThreadHatchQuota.total(machine) <= 0) {
            return;
        }
        int threads = ThreadHatchQuota.effective(machine);
        if (threads <= 0) {
            return;
        }
        // 仓比机器自身低时用机器自身的（取大）。
        int existing = tag.contains("gtladditions_threads") ? tag.getInt("gtladditions_threads") : 0;
        tag.putInt("gtladditions_threads", Math.max(existing, threads));
    }
}
