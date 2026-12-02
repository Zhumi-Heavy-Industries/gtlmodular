package com.gtlmodular.common.data.fuel;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.data.RotationState;
import com.gregtechceu.gtceu.api.machine.MachineDefinition;
import com.gregtechceu.gtceu.api.machine.multiblock.PartAbility;
import com.gregtechceu.gtceu.api.pattern.Predicates;
import com.gregtechceu.gtceu.api.pattern.TraceabilityPredicate;
import com.gregtechceu.gtceu.client.renderer.machine.WorkableTieredHullMachineRenderer;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

import com.gtlmodular.GTLModular;
import com.gtlmodular.common.data.GTLModularMachines;
import com.gtlmodular.common.machine.fuel.AccelerateHatchPartMachine;

import java.util.ArrayList;
import java.util.List;

/**
 * @author 小爱与大肥鱼
 */
public final class AccelerateHatches {

    private AccelerateHatches() {}

    public static final PartAbility ACCELERATE_HATCH = new PartAbility("accelerate_hatch");

    public static final int[] TIERS = {
        GTValues.LV, GTValues.MV, GTValues.HV, GTValues.EV, GTValues.IV,
        GTValues.LuV, GTValues.ZPM, GTValues.UV, GTValues.UHV, GTValues.UEV,
        GTValues.UIV, GTValues.UXV, GTValues.OpV, GTValues.MAX
    };

    private static final String[] SUFFIXES = {
        "lv", "mv", "hv", "ev", "iv", "luv", "zpm", "uv", "uhv", "uev", "uiv", "uxv", "opv", "max"
    };

    public static final List<MachineDefinition> REGISTERED = new ArrayList<>(14);

    public static TraceabilityPredicate predicate() {
        return Predicates.abilities(ACCELERATE_HATCH).setMaxGlobalLimited(1).setPreviewCount(1);
    }

    public static void register() {
        for (int i = 0; i < TIERS.length; i++) {
            REGISTERED.add(registerOne(TIERS[i], SUFFIXES[i], i + 1));
        }
    }

    private static MachineDefinition registerOne(int tier, String suffix, int mk) {
        String id = "accelerate_hatch_" + suffix;
        ResourceLocation overlay = new ResourceLocation(
            GTLModular.MOD_ID,
            "block/machines/accelerate_hatch/accelerate_hatch_mk" + mk
        );

        return GTLModularMachines.REGISTRATE
            .machine(id, holder -> new AccelerateHatchPartMachine(holder, tier))
            .rotationState(RotationState.ALL)
            .abilities(ACCELERATE_HATCH)
            .tier(tier)
            .renderer(() -> new WorkableTieredHullMachineRenderer(tier, overlay))
            .langValue(GTValues.VN[tier] + " Accelerate Hatch")
            // 避免 %% / 单独 % 被 Minecraft 的占位符解析判成无效格式而整体回退。
            .tooltips(
                Component.empty()
                    .append(
                        Component.translatable(
                            "gtlmodular.accelerate_hatch.hatch.tooltip.head"
                        )
                    )
                    .append(
                        Component.literal(
                            AccelerateHatchPartMachine.minPercentage(tier) + "%"
                        )
                    )
                    .append(
                        Component.translatable(
                            "gtlmodular.accelerate_hatch.hatch.tooltip.tail"
                        )
                    )
            )
            .register();
    }
}
