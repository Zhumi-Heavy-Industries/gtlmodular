package com.gtlmodular.common.machine.fuel;

import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.machine.feature.multiblock.IMaintenanceMachine;

import com.gtlmodular.common.config.GTLModularConfig;
import org.gtlcore.gtlcore.api.machine.trait.IRecipeCapabilityMachine;
import org.gtlcore.gtlcore.common.machine.multiblock.part.maintenance.IAutoConfigurationMaintenanceHatch;

public final class GainHatchArbiter {

    private GainHatchArbiter() {}

    public static boolean enabled() {
        return GTLModularConfig.isGainHatchArbiter();
    }

    public static float maintenanceFactor(MetaMachine machine) {
        if (!(machine instanceof IRecipeCapabilityMachine cap)) {
            return 1.0f;
        }
        IMaintenanceMachine maint = cap.getMaintenanceMachine();
        if (maint instanceof IAutoConfigurationMaintenanceHatch hatch) {
            float f = hatch.getDurationMultiplier();
            return f > 0.0f ? f : 1.0f;
        }
        return 1.0f;
    }
}
