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
 * 去掉 GTLAdditions 给「gtlcore 多配方逻辑」写死的 64 条线程。
 *
 * <p>GTLAdditions 的 {@code MachineModeProviderMixin} 在机器不是 {@code IThreadMachine}
 * 但配方逻辑是 {@code MultipleRecipesLogic} 时固定写入 {@code gtladditions_threads=64}。
 * 本模组的口径是：<b>只有结构里装了线程仓才有线程</b>，并且线程数取
 * {@code max(机器自身, 线程仓)}；没装仓就不显示线程行。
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
        int threads = ThreadHatchQuota.effective(machine);
        if (threads <= 0) {
            tag.remove("gtladditions_threads");
        } else {
            tag.putInt("gtladditions_threads", threads);
        }
    }
}
