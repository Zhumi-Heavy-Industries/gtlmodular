package com.gtlmodular.common.machine.engine;

import com.gregtechceu.gtceu.api.machine.feature.IRecipeLogicMachine;
import com.gregtechceu.gtceu.api.machine.feature.multiblock.IMultiController;
import com.gregtechceu.gtceu.api.machine.feature.multiblock.IMultiPart;
import com.gregtechceu.gtceu.api.recipe.GTRecipeType;

import com.gtlmodular.common.machine.MoltenPatternAssemblyPartMachine;
import org.gtlcore.gtlcore.api.machine.trait.MEPart.IMEPatternPartMachine;
import org.gtlcore.gtlcore.common.machine.multiblock.part.ae.MEPatternBufferPartMachineBase;
import org.gtlcore.gtlcore.common.machine.multiblock.part.ae.MEPatternBufferProxyPartMachine;
import org.gtlcore.gtlcore.common.machine.multiblock.part.ae.MERecipePatternBufferPartMachine;

final class IdleTableFollow {

    /** 总开关（一行回退用）。 */
    static boolean ENABLED = true;

    static final int IDLE_DWELL_TICKS = 100;

    private int idleTicks;

    void tick(IRecipeLogicMachine machine, int runningBatches) {
        if (!ENABLED || machine == null) {
            return;
        }
        if (runningBatches > 0) {
            this.idleTicks = 0;
            return;
        }
        try {
            if (!isEligible(machine)) {
                this.idleTicks = 0;
                return;
            }
            if (++this.idleTicks < IDLE_DWELL_TICKS) {
                return;
            }
            this.idleTicks = 0;
            GTRecipeType[] types = machine.getRecipeTypes();
            int current = machine.getActiveRecipeType();
            if (types == null || types.length <= 1 || current < 0 || current >= types.length) {
                return;
            }
            int next = (current + 1) % types.length;
            machine.setActiveRecipeType(next);

        } catch (Throwable ignored) {}
    }

    private static boolean isEligible(IRecipeLogicMachine machine) {
        if (!(machine.self() instanceof IIndependentThreadHost)) {
            return false;
        }
        GTRecipeType[] types = machine.getRecipeTypes();
        if (types == null || types.length <= 1) {
            return false;
        }
        if (!(machine.self() instanceof IMultiController controller) || !controller.isFormed()) {
            return false;
        }
        for (IMultiPart part : controller.getParts()) {
            // 本类必须让位，否则两边同时对 activeRecipeType 下手。
            if (part instanceof MoltenPatternAssemblyPartMachine) {
                return false;
            }
            if (hasActiveRecipeBuffer(part)) {
                return true;
            }
        }
        return false;
    }

    private static boolean hasActiveRecipeBuffer(IMultiPart part) {
        if (part instanceof MERecipePatternBufferPartMachine) {
            IMEPatternPartMachine me = (IMEPatternPartMachine) part;
            return BatchSupport.hasActiveMeSlot(me);
        }
        if (part instanceof MEPatternBufferProxyPartMachine) {
            MEPatternBufferPartMachineBase buffer = ((MEPatternBufferProxyPartMachine) part).getBuffer();
            if (buffer instanceof MERecipePatternBufferPartMachine) {
                IMEPatternPartMachine me = (IMEPatternPartMachine) buffer;
                return BatchSupport.hasActiveMeSlot(me);
            }
        }
        return false;
    }

    private static String nameOf(GTRecipeType[] types, int index) {
        try {
            GTRecipeType type = types[index];
            return type == null || type.registryName == null ? "?" : type.registryName.toString();
        } catch (Throwable ignored) {
            return "?";
        }
    }
}
