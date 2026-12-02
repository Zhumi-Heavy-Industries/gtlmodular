package com.gtlmodular.common.data.requester;

import com.gregtechceu.gtceu.api.data.RotationState;
import com.gregtechceu.gtceu.api.machine.MachineDefinition;

import net.minecraft.network.chat.Component;

import com.gtlmodular.common.data.GTLModularMachines;
import com.gtlmodular.common.machine.requester.RequesterMachine;

public final class RequesterMachines {

    private static final int TIER = 4;

    public static MachineDefinition REQUESTER;

    private RequesterMachines() {}

    public static void register() {
        REQUESTER = GTLModularMachines.REGISTRATE
            .machine("me_requester", RequesterMachine::new)
            .rotationState(RotationState.ALL)
            .tier(TIER)
            .overlayTieredHullRenderer("me_requester")
            .langValue("ME库存补充仓")
            .tooltips(
                Component.translatable("gtlmodular.requester.tooltip.order"),
                Component.translatable("gtlmodular.requester.tooltip.output")
            )
            .register();
    }
}
