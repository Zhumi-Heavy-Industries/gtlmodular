package com.gtlmodular.common.compat.adaptive;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.data.RotationState;
import com.gregtechceu.gtceu.api.machine.IMachineBlockEntity;
import com.gregtechceu.gtceu.api.machine.multiblock.PartAbility;
import com.gregtechceu.gtceu.client.renderer.machine.WorkableTieredHullMachineRenderer;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

import com.gtlmodular.GTLModular;
import com.gtlmodular.common.data.GTLModularMachines;
import com.gtlmodular.common.machine.fuel.AccelerateHatchPartMachine;
import com.gtlmodular.common.machine.fuel.AdaptiveParallelHatchPartMachine;
import com.gtlmodular.common.machine.fuel.GainHatchPartMachine;
import com.gtlmodular.common.machine.fuel.OverclockHatchPartMachine;
import com.gtlmodular.common.machine.thread.ThreadHatchPartMachine;

public final class AdaptiveGainHatches {

    private AdaptiveGainHatches() {}

    public static void register() {
        register(AdaptiveGainHatchKind.ACCELERATE, "Adaptive Acceleration Hatch");
        register(AdaptiveGainHatchKind.THREAD, "Adaptive Thread Hatch");
        register(AdaptiveGainHatchKind.OVERCLOCK, "Adaptive Overclock Hatch");
        registerParallel();
    }

    /**
     * 自适配并行控制仓：与其余三仓同一套自适应网络技术路线（{@code INetEndpoint} +
     * {@code AdaptiveSlave}，由终端下发数值），但它实现的是 {@code IParallelHatch}、
     * 数值语义与增益仓（档位）不同，因此不走 {@link GainHatchPartMachine} 基类。
     */
    private static void registerParallel() {
        GTLModularMachines.REGISTRATE
            .machine("adaptive_parallel_hatch", AdaptiveParallelHatchPartMachine::new)
            .rotationState(RotationState.ALL)
            .abilities(PartAbility.PARALLEL_HATCH)
            .tier(GTValues.MAX)
            .renderer(
                () -> new WorkableTieredHullMachineRenderer(
                    GTValues.MAX,
                    ResourceLocation.tryParse(GTLModular.MOD_ID + ":block/machines/parallel_hatch_adaptive")
                )
            )
            .langValue("Adaptive Parallel Hatch")
            .tooltips(Component.translatable("gtlmodular.adaptive_hatch.tooltip"))
            .register();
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
