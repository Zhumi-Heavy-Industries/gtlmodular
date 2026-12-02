package com.gtlmodular.common.compat;

import com.gregtechceu.gtceu.api.machine.MachineDefinition;
import com.gregtechceu.gtceu.api.machine.MetaMachine;

import com.gtlmodular.common.data.GTLModularMachines;
import org.gtlcore.gtlcore.common.machine.multiblock.part.ae.MEPatternBufferPartMachineBase;

public final class PatternAssemblyManagerTargets {

    private PatternAssemblyManagerTargets() {}

    public static boolean isTarget(MetaMachine machine) {
        if (!(machine instanceof MEPatternBufferPartMachineBase)) {
            return false;
        }
        MachineDefinition definition = machine.getDefinition();
        if (definition == null) {
            return false;
        }
        if (definition == GTLModularMachines.SUPER_PATTERN_ASSEMBLY) {
            return true;
        }
        for (MachineDefinition tiered : GTLModularMachines.PATTERN_ASSEMBLY.values()) {
            if (tiered == definition) {
                return true;
            }
        }
        return false;
    }
}
