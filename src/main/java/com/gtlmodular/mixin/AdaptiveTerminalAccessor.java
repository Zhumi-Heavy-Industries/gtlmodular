package com.gtlmodular.mixin;

import com.gregtechceu.gtceu.api.machine.trait.NotifiableItemStackHandler;
import com.xingmot.gtmadvancedhatch.common.machines.adaptivehatch.AdaptiveNetEnergyTerminal;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.UUID;

/** 让状态面板 Mixin 能读到终端的频率/UUID、样品槽和已加载数量。 */
@Mixin(value = AdaptiveNetEnergyTerminal.class, remap = false)
public interface AdaptiveTerminalAccessor {

    @Accessor("frequency")
    long gtlmodular$getFrequency();

    @Accessor("uuid")
    UUID gtlmodular$getUuid();

    @Accessor("gtlmodularAccelerateSlot")
    NotifiableItemStackHandler gtlmodular$getAccelerateSlot();

    @Accessor("gtlmodularOverclockSlot")
    NotifiableItemStackHandler gtlmodular$getOverclockSlot();

    @Accessor("gtlmodularAccelerateStat")
    int gtlmodular$getAccelerateStat();

    @Accessor("gtlmodularAccelerateStat")
    void gtlmodular$setAccelerateStat(int value);

    @Accessor("gtlmodularOverclockStat")
    int gtlmodular$getOverclockStat();

    @Accessor("gtlmodularOverclockStat")
    void gtlmodular$setOverclockStat(int value);
}
