package com.gtlmodular.common.machine.fuel;

import com.gregtechceu.gtceu.api.pattern.Predicates;
import com.gregtechceu.gtceu.api.pattern.TraceabilityPredicate;

import com.gtlmodular.common.config.GTLModularConfig;
import com.gtlmodular.common.data.fuel.AccelerateHatches;

public final class AccelerateHatchPredicate {

    private AccelerateHatchPredicate() {}

    public static boolean enabled() {
        return GTLModularConfig.isAccelerateHatchAnyMultiblock();
    }

    public static boolean shouldExtend() {
        return enabled() && !ExtendHatchPredicate.inExtendBuild();
    }

    public static boolean runtimeEnabled() {
        return enabled();
    }

    public static TraceabilityPredicate branch() {
        return Predicates.abilities(AccelerateHatches.ACCELERATE_HATCH).setMaxGlobalLimited(1);
    }

    public static TraceabilityPredicate attachToStructure(TraceabilityPredicate original) {
        if (original == null) {
            return null;
        }
        return original.or(branch());
    }
}
