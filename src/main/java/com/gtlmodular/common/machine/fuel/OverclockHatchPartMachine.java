package com.gtlmodular.common.machine.fuel;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.machine.IMachineBlockEntity;
import com.gregtechceu.gtceu.api.machine.feature.multiblock.IMultiPart;
import com.gregtechceu.gtceu.api.machine.multiblock.part.MultiblockPartMachine;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;

import com.lowdragmc.lowdraglib.syncdata.field.ManagedFieldHolder;

import java.util.List;
import java.util.Locale;

/**
 * @author 小爱与大肥鱼
 */
public class OverclockHatchPartMachine extends GainHatchPartMachine
    implements IMultiPart, IOverclockHatchPart {

    public static final ManagedFieldHolder MANAGED_FIELD_HOLDER = new ManagedFieldHolder(
        OverclockHatchPartMachine.class, MultiblockPartMachine.MANAGED_FIELD_HOLDER
    );

    @Override
    public ManagedFieldHolder getFieldHolder() {
        return MANAGED_FIELD_HOLDER;
    }

    public OverclockHatchPartMachine(IMachineBlockEntity holder, int tier) {
        super(holder, tier);
    }

    public static double durationFactorForTier(int tier) {
        if (tier <= GTValues.UV) {
            return 0.45;
        }
        int d = Math.max(1, tier - 6);
        return 1.0 / d;
    }

    @Override
    public boolean isOverclockActive() {
        return isGainActive();
    }

    @Override
    public double getOverclockDurationFactor() {
        return durationFactorForTier(getTier());
    }

    /** 与 GTO 对齐：加速/超频仓不可被多台多方块共享。 */
    @Override
    public boolean canShared() {
        return false;
    }

    @Override
    public void addMultiText(List<Component> textList) {
        if (appendInactiveStatus(textList)) {
            return;
        }
        textList.add(
            Component.translatable(
                "gtlmodular.overclock_hatch.display",
                num(getOverclockDurationFactor() * 100.0)
            )
                .withStyle(ChatFormatting.AQUA)
        );
    }

    private static String num(double v) {
        if (v == Math.floor(v) && !Double.isInfinite(v)) {
            return Long.toString((long) v);
        }
        return String.format(Locale.ROOT, "%.1f", v);
    }
}
