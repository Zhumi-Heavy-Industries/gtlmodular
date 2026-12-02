package com.gtlmodular.mixin.order;

import appeng.api.networking.energy.IEnergyService;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.GenericStack;
import appeng.crafting.execution.CraftingCpuLogic;
import appeng.me.service.CraftingService;
import com.gtlmodular.common.order.OrderBridge;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.HashSet;
import java.util.Set;

@Mixin(CraftingCpuLogic.class)
public abstract class TerminalOrderCpuMixin {

    @Shadow(remap = false)
    private void finishJob(boolean success) {
        throw new AssertionError();
    }

    @Shadow(remap = false)
    public abstract GenericStack getFinalJobOutput();

    @Shadow(remap = false)
    public abstract void getAllWaitingFor(Set<AEKey> waitingFor);

    @Inject(method = "tickCraftingLogic", at = @At("TAIL"), remap = false)
    private void gtlmodular$finishOrderJob(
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
