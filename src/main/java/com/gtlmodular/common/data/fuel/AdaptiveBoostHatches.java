package com.gtlmodular.common.data.fuel;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.data.RotationState;
import com.gregtechceu.gtceu.api.machine.MachineDefinition;
import com.gregtechceu.gtceu.api.machine.multiblock.PartAbility;
import com.gregtechceu.gtceu.client.renderer.machine.OverlayTieredMachineRenderer;
import com.gtlmodular.GTLModular;
import com.gtlmodular.common.data.GTLModularMachines;
import com.gtlmodular.common.machine.fuel.AdaptiveAccelerateHatchPartMachine;
import com.gtlmodular.common.machine.fuel.AdaptiveOverclockHatchPartMachine;
import com.gtlmodular.common.machine.fuel.AdaptiveParallelHatchPartMachine;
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

    /** 自适配并行控制仓（单件，并行数由终端下发）。 */
    public static MachineDefinition ADAPTIVE_PARALLEL;

    public static void register() {
        ADAPTIVE_ACCELERATE = GTLModularMachines.REGISTRATE
                .machine("adaptive_accelerate_hatch",
                        holder -> new AdaptiveAccelerateHatchPartMachine(holder, GTValues.LV))
                .rotationState(RotationState.ALL)
                .abilities(AccelerateHatches.ACCELERATE_HATCH)
                .tier(GTValues.MAX)
                .renderer(() -> new OverlayTieredMachineRenderer(GTValues.MAX,
                        new ResourceLocation(GTLModular.MOD_ID, "block/machines/adaptive_accelerate_hatch")))
                .langValue("Adaptive Accelerate Hatch")
                .register();

        ADAPTIVE_OVERCLOCK = GTLModularMachines.REGISTRATE
                .machine("adaptive_overclock_hatch",
                        holder -> new AdaptiveOverclockHatchPartMachine(holder, GTValues.UV))
                .rotationState(RotationState.ALL)
                .abilities(OverclockHatches.OVERCLOCK_HATCH)
                .tier(GTValues.MAX)
                .renderer(() -> new OverlayTieredMachineRenderer(GTValues.MAX,
                        new ResourceLocation(GTLModular.MOD_ID, "block/machines/adaptive_overclock_hatch")))
                .langValue("Adaptive Overclock Hatch")
                .register();

        // ★ 自适配并行控制仓：直接挂标准 PartAbility.PARALLEL_HATCH，
        //   现有结构谓词 / GTRecipeModifiers.PARALLEL_HATCH 无需改一行即可识别。
        ADAPTIVE_PARALLEL = GTLModularMachines.REGISTRATE
                .machine("adaptive_parallel_hatch", AdaptiveParallelHatchPartMachine::new)
                .rotationState(RotationState.ALL)
                .abilities(PartAbility.PARALLEL_HATCH)
                .tier(GTValues.MAX)
                .renderer(() -> new OverlayTieredMachineRenderer(GTValues.MAX,
                        new ResourceLocation(GTLModular.MOD_ID, "block/machines/parallel_hatch_adaptive")))
                .langValue("Adaptive Parallel Hatch")
                .register();

        GTLModular.LOGGER.info("[gtlmodular] 已注册自适配增益仓 3 种（加速 / 超频 / 并行，数值由自适配电网终端下发）");
    }
}
