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
import com.gtlmodular.common.machine.fuel.OverclockHatchPartMachine;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * @author 小爱与大肥鱼
 */
public final class OverclockHatches {

    private OverclockHatches() {}

    public static final PartAbility OVERCLOCK_HATCH = new PartAbility("overclock_hatch");

    public static final int[] TIERS = {
        GTValues.UV,
        GTValues.UHV,
        GTValues.UEV,
        GTValues.UIV,
        GTValues.UXV,
        GTValues.OpV,
        GTValues.MAX
    };

    private static final String[] SUFFIXES = { "uv", "uhv", "uev", "uiv", "uxv", "opv", "max" };

    public static final List<MachineDefinition> REGISTERED = new ArrayList<>(7);

    public static TraceabilityPredicate predicate() {
        return Predicates.abilities(OVERCLOCK_HATCH).setMaxGlobalLimited(1).setPreviewCount(1);
    }

    public static TraceabilityPredicate branch() {
        return Predicates.abilities(OVERCLOCK_HATCH).setMaxGlobalLimited(1);
    }

    public static void register() {
        for (int i = 0; i < TIERS.length; i++) {
            REGISTERED.add(registerOne(TIERS[i], SUFFIXES[i], i + 1));
        }
    }

    private static MachineDefinition registerOne(int tier, String suffix, int mk) {
        String id = "overclock_hatch_" + suffix;
        ResourceLocation overlay = new ResourceLocation(
            GTLModular.MOD_ID,
            "block/machines/overclock_hatch/overclock_hatch_mk" + mk
        );
        double pct = OverclockHatchPartMachine.durationFactorForTier(tier) * 100.0;

        return GTLModularMachines.REGISTRATE
            .machine(id, holder -> new OverclockHatchPartMachine(holder, tier))
            .rotationState(RotationState.ALL)
            .abilities(OVERCLOCK_HATCH)
            .tier(tier)
            .renderer(() -> new WorkableTieredHullMachineRenderer(tier, overlay))
            .langValue(GTValues.VN[tier] + " Overclock Hatch")
            .tooltips(
                Component.translatable(
                    "gtlmodular.overclock_hatch.tooltip", fmt(pct) + "%"
                )
            )
            .register();
    }

    private static String fmt(double v) {
        if (v == Math.floor(v) && !Double.isInfinite(v)) {
            return Long.toString((long) v);
        }
        return String.format(Locale.ROOT, "%.2f", v).replaceAll("0+$", "").replaceAll("\\.$", "");
    }
}
