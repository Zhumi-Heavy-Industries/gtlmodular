package com.gtlmodular.common.machine.petrochem;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.block.ICoilType;
import com.gregtechceu.gtceu.api.gui.fancy.TabsWidget;
import com.gregtechceu.gtceu.api.machine.IMachineBlockEntity;
import com.gregtechceu.gtceu.api.machine.feature.IDropSaveMachine;
import com.gregtechceu.gtceu.api.machine.multiblock.CoilWorkableElectricMultiblockMachine;
import com.gregtechceu.gtceu.api.machine.trait.RecipeLogic;
import com.gregtechceu.gtceu.api.pattern.BlockPattern;

import net.minecraft.network.chat.Component;

import com.gtladd.gtladditions.api.machine.feature.IStructureTierMachine;
import com.gtladd.gtladditions.api.machine.feature.TierRequirement;
import com.gtladd.gtladditions.common.machine.trait.StructureTierTrait;
import com.gtlmodular.common.machine.engine.IIndependentThreadHost;
import com.gtlmodular.common.machine.engine.IThreadedRecipeMachine;
import com.gtlmodular.common.machine.engine.ThreadedRecipeLogic;
import com.gtlmodular.common.machine.upgrade.StructureUpgradeSupport;
import com.lowdragmc.lowdraglib.syncdata.annotation.DescSynced;
import com.lowdragmc.lowdraglib.syncdata.annotation.Persisted;
import com.lowdragmc.lowdraglib.syncdata.field.ManagedFieldHolder;

import java.util.List;
import java.util.Set;
import java.util.function.Supplier;

public class FuelRefiningComplexMachine extends CoilWorkableElectricMultiblockMachine
    implements IThreadedRecipeMachine,
    IIndependentThreadHost,
    IStructureTierMachine,
    IDropSaveMachine {

    @Persisted
    @DescSynced
    private final StructureTierTrait structureTierTrait;
    private static ManagedFieldHolder FIELD_HOLDER;

    public static final int BASE_THREADS = 1;

    public static final int PARALLEL_TEMPERATURE_STEP = 900;

    public static final int TEMPERATURE_BONUS_BASE_TIER = GTValues.MV;

    public static final int TEMPERATURE_BONUS_PER_TIER = 100;

    public FuelRefiningComplexMachine(
        IMachineBlockEntity holder,
        Supplier<BlockPattern> pattern,
        Supplier<String[][]> slices,
        String tierChars
    ) {
        super(holder);
        this.structureTierTrait = new StructureTierTrait(
            this,
            StructureUpgradeSupport.layout(
                pattern, slices, ch -> tierChars.indexOf(ch) >= 0
            ),
            null,
            Set.of("CoilType"),
            StructureUpgradeSupport.noOpSync()
        );
    }

    @Override
    public StructureTierTrait getStructureTierTrait() {
        return structureTierTrait;
    }

    @Override
    public TierRequirement tierRequirement(int tier) {
        if (tier != 2) {
            return null;
        }
        return StructureUpgradeSupport.requirement(
            StructureUpgradeSupport.cost("gtceu:robust_machine_casing", 32),
            StructureUpgradeSupport.cost("gtceu:clean_machine_casing", 32),
            StructureUpgradeSupport.cost("gtceu:inert_machine_casing", 32)
        );
    }

    @Override
    public boolean checkPattern() {
        return structureTierTrait.checkPattern();
    }

    @Override
    public ManagedFieldHolder getFieldHolder() {
        if (FIELD_HOLDER == null) {
            FIELD_HOLDER = new ManagedFieldHolder(
                FuelRefiningComplexMachine.class, super.getFieldHolder()
            );
        }
        return FIELD_HOLDER;
    }

    @Override
    public void onStructureFormed() {
        super.onStructureFormed();
        structureTierTrait.onStructureFormed();
    }

    @Override
    public void onStructureInvalid() {
        super.onStructureInvalid();
        structureTierTrait.onStructureInvalid();
    }

    @Override
    public boolean saveBreak() {
        return structureTierTrait.getHasDropData() || IDropSaveMachine.super.saveBreak();
    }

    @Override
    public void attachSideTabs(TabsWidget tabs) {
        super.attachSideTabs(tabs);
        StructureUpgradeSupport.attachTab(tabs, this);
    }

    @Override
    public void addDisplayText(List<Component> textList) {
        super.addDisplayText(textList);
        textList.add(StructureUpgradeSupport.display(structureTierTrait));
        textList.add(Component.translatable("gtlmodular.structure_upgrade.fuel_refining_complex"));
    }

    @Override
    protected RecipeLogic createRecipeLogic(Object... args) {
        return new ThreadedRecipeLogic(this);
    }

    @Override
    public int baseThreads() {
        return BASE_THREADS;
    }

    public int effectiveTemperature() {
        ICoilType coil = getCoilType();
        int coilTemperature = coil == null ? 0 : coil.getCoilTemperature();
        int bonus = TEMPERATURE_BONUS_PER_TIER * Math.max(0, getTier() - TEMPERATURE_BONUS_BASE_TIER);
        return coilTemperature + bonus;
    }

    @Override
    public int parallelMultiplier() {
        int temperature = effectiveTemperature();
        if (temperature <= 0) {
            return 1;
        }
        int exponent = temperature / PARALLEL_TEMPERATURE_STEP;
        if (exponent <= 0) {
            return 1;
        }
        if (exponent >= 30) {
            return Integer.MAX_VALUE;
        }
        return 1 << exponent;
    }

    @Override
    public boolean usesParallelHatch() {
        return true;
    }

    @Override
    public boolean engineRequiresThreadHatch() {
        return false;
    }
}
