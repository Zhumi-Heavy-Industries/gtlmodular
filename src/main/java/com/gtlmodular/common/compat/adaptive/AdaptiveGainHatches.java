package com.gtlmodular.common.compat.adaptive;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.data.RotationState;
import com.gregtechceu.gtceu.api.machine.IMachineBlockEntity;
import com.gregtechceu.gtceu.client.renderer.machine.WorkableTieredHullMachineRenderer;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

import com.gtlmodular.GTLModular;
import com.gtlmodular.common.data.GTLModularMachines;
import com.gtlmodular.common.machine.fuel.AccelerateHatchPartMachine;
import com.gtlmodular.common.machine.fuel.GainHatchPartMachine;
import com.gtlmodular.common.machine.fuel.OverclockHatchPartMachine;
import com.gtlmodular.common.machine.thread.ThreadHatchPartMachine;

public final class AdaptiveGainHatches {

    private AdaptiveGainHatches() {}

    public static void register() {
        register(AdaptiveGainHatchKind.ACCELERATE, "Adaptive Acceleration Hatch");
        register(AdaptiveGainHatchKind.THREAD, "Adaptive Thread Hatch");
        register(AdaptiveGainHatchKind.OVERCLOCK, "Adaptive Overclock Hatch");
    }

    private static void register(AdaptiveGainHatchKind kind, String name) {
        String texture = kind.id + "_hatch";
        ResourceLocation overlay = ResourceLocation.tryParse(
            GTLModular.MOD_ID + ":block/machines/" + texture + "/" + texture + "_mk" + kind.overlayMark
        );
        GTLModularMachines.REGISTRATE
            .machine("adaptive_" + kind.id + "_hatch", holder -> createHatch(holder, kind))
            .rotationState(RotationState.ALL)
            .abilities(kind.ability)
            .tier(kind.modelTier)
            .renderer(() -> new WorkableTieredHullMachineRenderer(GTValues.MAX, overlay))
            .langValue(name)
            .tooltips(
                Component.translatable("gtlmodular.adaptive_hatch.tooltip"),
                Component.translatable("gtlmodular.adaptive_hatch.required", AdaptiveGainHatchKind.REQUIRED_COUNT)
            )
            .register();
    }

    private static GainHatchPartMachine createHatch(IMachineBlockEntity holder, AdaptiveGainHatchKind kind) {
        // Preserve the user's requested values up to MAX, clamping them to the network tier when used.
        GainHatchPartMachine hatch = switch (kind) {
            case ACCELERATE -> new AccelerateHatchPartMachine(holder, GTValues.MAX);
            case THREAD -> new ThreadHatchPartMachine(holder, GTValues.MAX);
            case OVERCLOCK -> new OverclockHatchPartMachine(holder, GTValues.MAX);
        };
        hatch.attachAdaptiveLink(new AdaptiveGainHatchLink(hatch, kind));
        return hatch;
    }
}
