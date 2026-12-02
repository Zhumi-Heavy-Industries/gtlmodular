package com.gtlmodular.common.machine.multiblock;

import com.gregtechceu.gtceu.api.block.ICoilType;
import com.gregtechceu.gtceu.api.machine.IMachineBlockEntity;
import com.gregtechceu.gtceu.api.machine.multiblock.CoilWorkableElectricMultiblockMachine;
import com.gregtechceu.gtceu.api.pattern.MultiblockState;
import com.gregtechceu.gtceu.common.block.CoilBlock;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.Block;

import com.gtlmodular.common.config.GTLModularConfig;
import com.lowdragmc.lowdraglib.syncdata.annotation.DescSynced;
import com.lowdragmc.lowdraglib.syncdata.field.ManagedFieldHolder;
import org.jetbrains.annotations.NotNull;

import java.util.List;

public class CoilLargeChemicalReactorMachine extends CoilWorkableElectricMultiblockMachine {

    protected static final ManagedFieldHolder MANAGED_FIELD_HOLDER = new ManagedFieldHolder(
        CoilLargeChemicalReactorMachine.class,
        CoilWorkableElectricMultiblockMachine.MANAGED_FIELD_HOLDER
    );

    @DescSynced
    private int formedCoilTier = -1;

    private int coilRefreshCounter;

    public CoilLargeChemicalReactorMachine(@NotNull IMachineBlockEntity holder) {
        super(holder);
    }

    @Override
    public ManagedFieldHolder getFieldHolder() {
        return MANAGED_FIELD_HOLDER;
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (getLevel() != null && !getLevel().isClientSide()) {
            subscribeServerTick(this::tickCoilRefresh);
        }
    }

    @Override
    public void onStructureFormed() {
        super.onStructureFormed();
        readCoilFromStructure(true);
    }

    private void tickCoilRefresh() {
        if (++coilRefreshCounter < 20) {
            return;
        }
        coilRefreshCounter = 0;
        if (isFormed()) {
            readCoilFromStructure(false);
        }
    }

    private void readCoilFromStructure(boolean logWhenChanged) {
        if (getLevel() == null || getLevel().isClientSide()) {
            return;
        }
        MultiblockState state = getMultiblockState();
        if (state == null || state.cache == null) {
            return;
        }
        ICoilType found = null;
        for (BlockPos pos : state.getCache()) {
            Block block = getLevel().getBlockState(pos).getBlock();
            if (block instanceof CoilBlock coil && coil.coilType != null) {
                found = coil.coilType;
                break;
            }
        }
        if (found == null) {
            return;
        }
        int tier = found.getTier();
        if (tier != formedCoilTier) {
            formedCoilTier = tier;
            if (logWhenChanged) {

            } else {

            }
        }
    }

    public int getFormedCoilTier() {
        return formedCoilTier >= 0 ? formedCoilTier : getCoilTier();
    }

    public boolean isPerfectOverclockAvailable(int recipeTier) {
        return getFormedCoilTier() + GTLModularConfig.getLcrCoilTierAdvantage() > recipeTier;
    }

    public double getOverclockDurationFactor(int recipeTier) {
        if (!GTLModularConfig.isLcrCoilEnabled()) {
            return GTLModularConfig.getLcrCoilPerfectOverclockFactor();
        }
        return isPerfectOverclockAvailable(recipeTier) ? GTLModularConfig.getLcrCoilPerfectOverclockFactor() :
            GTLModularConfig.getLcrCoilNormalOverclockFactor();
    }

    @Override
    public void addDisplayText(@NotNull List<Component> textList) {
        super.addDisplayText(textList);
        if (!isFormed() || !GTLModularConfig.isLcrCoilEnabled()) {
            return;
        }
        textList.add(
            Component.translatable(
                "gtceu.multiblock.multi_furnace.heating_coil_level",
                getFormedCoilTier() + 1
            )
        );
    }
}
