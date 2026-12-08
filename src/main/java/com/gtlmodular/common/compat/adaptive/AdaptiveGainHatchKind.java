package com.gtlmodular.common.compat.adaptive;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.machine.MachineDefinition;
import com.gregtechceu.gtceu.api.machine.multiblock.PartAbility;

import net.minecraft.world.item.ItemStack;

import com.gtlmodular.common.data.fuel.AccelerateHatches;
import com.gtlmodular.common.data.fuel.OverclockHatches;
import com.gtlmodular.common.data.thread.ThreadHatchMachines;

public enum AdaptiveGainHatchKind {

    ACCELERATE("accelerate", GTValues.EV, 3, AccelerateHatches.ACCELERATE_HATCH),
    THREAD("thread", GTValues.UHV, 1, ThreadHatchMachines.THREAD_HATCH),
    OVERCLOCK("overclock", GTValues.UHV, 1, OverclockHatches.OVERCLOCK_HATCH);

    public static final int REQUIRED_COUNT = 64;

    final String id;
    final int modelTier;
    final int overlayMark;
    final PartAbility ability;

    AdaptiveGainHatchKind(String id, int modelTier, int overlayMark, PartAbility ability) {
        this.id = id;
        this.modelTier = modelTier;
        this.overlayMark = overlayMark;
        this.ability = ability;
    }

    public String translationKey() {
        return "gtlmodular.adaptive_hatch." + id;
    }

    public int stackTier(ItemStack stack) {
        if (stack.isEmpty()) {
            return -1;
        }
        Iterable<MachineDefinition> definitions = switch (this) {
            case ACCELERATE -> AccelerateHatches.REGISTERED;
            case THREAD -> ThreadHatchMachines.THREAD_HATCHES.values();
            case OVERCLOCK -> OverclockHatches.REGISTERED;
        };
        for (MachineDefinition definition : definitions) {
            if (stack.is(definition.getItem())) {
                return definition.getTier();
            }
        }
        return -1;
    }

    public boolean supportsTier(int tier) {
        return tier >= (this == ACCELERATE ? GTValues.LV : GTValues.UV) && tier <= GTValues.MAX;
    }

    int activeTier(ItemStack stack) {
        return stack.getCount() >= REQUIRED_COUNT ? stackTier(stack) : -1;
    }

    String dataKey() {
        return "gtlmodular:" + id + "_hatch_tier";
    }
}
