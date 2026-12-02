package com.gtlmodular.common.data.fuel;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.data.RotationState;
import com.gregtechceu.gtceu.api.machine.MachineDefinition;
import com.gregtechceu.gtceu.client.renderer.machine.WorkableTieredHullMachineRenderer;
import com.gtlmodular.GTLModular;
import com.gtlmodular.common.data.GTLModularMachines;
import com.gtlmodular.common.machine.fuel.AdaptiveAccelerateHatchPartMachine;
import com.gtlmodular.common.machine.fuel.AdaptiveOverclockHatchPartMachine;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/**
 * 自适配加速仓 / 自适配超频仓的注册。
 *
 * <p>两台仓都复用普通加速仓/超频仓的 {@code PartAbility}，因此现有结构谓词
 * （{@code AccelerateHatches.predicate()} / {@code OverclockHatches.predicate()}）无需改一行
 * 就能接受它们；引擎侧同样靠 {@code instanceof} 自动识别。
 *
 * <p>必须在 {@link GTLModularMachines#init()} 中、普通仓注册之后调用，
 * 因为 {@code PartAbility.getAllBlocks()} 是懒记忆化快照。
 */
public final class AdaptiveBoostHatches {

    private AdaptiveBoostHatches() {
    }

    /** 自适配加速仓（单件，档位由终端下发）。 */
    public static MachineDefinition ADAPTIVE_ACCELERATE;

    /** 自适配超频仓（单件，档位由终端下发）。 */
    public static MachineDefinition ADAPTIVE_OVERCLOCK;

    public static void register() {
        ADAPTIVE_ACCELERATE = GTLModularMachines.REGISTRATE
                .machine("adaptive_accelerate_hatch",
                        holder -> new AdaptiveAccelerateHatchPartMachine(holder, GTValues.MAX))
                .rotationState(RotationState.ALL)
                .abilities(AccelerateHatches.ACCELERATE_HATCH)
                .tier(GTValues.MAX)
                .renderer(() -> new WorkableTieredHullMachineRenderer(GTValues.MAX,
                        new ResourceLocation(GTLModular.MOD_ID,
                                "block/machines/accelerate_hatch/accelerate_hatch_mk14")))
                .langValue("Adaptive Accelerate Hatch")
                .tooltips(Component.translatable("gtlmodular.adaptive_hatch.hatch.tooltip.accelerate"))
                .register();

        ADAPTIVE_OVERCLOCK = GTLModularMachines.REGISTRATE
                .machine("adaptive_overclock_hatch",
                        holder -> new AdaptiveOverclockHatchPartMachine(holder, GTValues.MAX))
                .rotationState(RotationState.ALL)
                .abilities(OverclockHatches.OVERCLOCK_HATCH)
                .tier(GTValues.MAX)
                .renderer(() -> new WorkableTieredHullMachineRenderer(GTValues.MAX,
                        new ResourceLocation(GTLModular.MOD_ID,
                                "block/machines/overclock_hatch/overclock_hatch_mk7")))
                .langValue("Adaptive Overclock Hatch")
                .tooltips(Component.translatable("gtlmodular.adaptive_hatch.hatch.tooltip.overclock"))
                .register();

        GTLModular.LOGGER.info("[gtlmodular] 已注册自适配增益仓 2 种（加速 / 超频，档位由自适配电网终端下发）");
    }
}
