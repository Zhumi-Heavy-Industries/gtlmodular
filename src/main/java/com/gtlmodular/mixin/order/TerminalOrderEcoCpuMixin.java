package com.gtlmodular.mixin.order;

import appeng.api.networking.energy.IEnergyService;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.GenericStack;
import appeng.me.service.CraftingService;
import com.gtlmodular.common.order.OrderBridge;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.HashSet;
import java.util.Set;

// NeoECOAE 包结构重构（对齐 1.21.1）后 CPU 逻辑迁至 grid.crafting.execution.cpu；保留旧路径以兼容旧版，缺失的目标仅告警。
@Mixin(
    targets = {
        "cn.dancingsnow.neoecoae.grid.crafting.execution.cpu.ECOCraftingCPULogic",
        "cn.dancingsnow.neoecoae.crafting.execution.ECOCraftingCPULogic"
    },
    remap = false
)
public abstract class TerminalOrderEcoCpuMixin {

    @Shadow(remap = false)
    protected abstract void finishJob(boolean success);

    @Shadow(remap = false)
    public abstract GenericStack getFinalJobOutput();

    @Shadow(remap = false)
    public abstract void getAllWaitingFor(Set<AEKey> waitingFor);

    @Inject(method = "tickCraftingLogic", at = @At("TAIL"), remap = false)
    private void gtlmodular$finishEcoOrder(
        IEnergyService energy, CraftingService service, CallbackInfo ci
    ) {
        GenericStack output = getFinalJobOutput();
        if (!OrderBridge.isMarker(output)) return;
        Set<AEKey> waiting = new HashSet<>();
        getAllWaitingFor(waiting);
        if (waiting.isEmpty()) {
            finishJob(true);
            OrderBridge.completeOrder(output);
        }
    }
}
