package com.gtlmodular.common.machine.component;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.gui.fancy.TabsWidget;
import com.gregtechceu.gtceu.api.machine.IMachineBlockEntity;
import com.gregtechceu.gtceu.api.machine.feature.IDropSaveMachine;
import com.gregtechceu.gtceu.api.machine.feature.IMachineLife;
import com.gregtechceu.gtceu.api.machine.multiblock.WorkableElectricMultiblockMachine;
import com.gregtechceu.gtceu.api.machine.trait.RecipeLogic;
import com.gregtechceu.gtceu.api.pattern.BlockPattern;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.logic.OCParams;
import com.gregtechceu.gtceu.api.recipe.logic.OCResult;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import com.gtladd.gtladditions.api.machine.feature.IStructureTierMachine;
import com.gtladd.gtladditions.api.machine.feature.TierRequirement;
import com.gtladd.gtladditions.common.machine.trait.StructureTierTrait;
import com.gtlmodular.common.machine.engine.IThreadedRecipeMachine;
import com.gtlmodular.common.machine.engine.ThreadedRecipeLogic;
import com.gtlmodular.common.machine.upgrade.StructureUpgradeSupport;
import com.lowdragmc.lowdraglib.syncdata.annotation.DescSynced;
import com.lowdragmc.lowdraglib.syncdata.annotation.Persisted;
import com.lowdragmc.lowdraglib.syncdata.field.ManagedFieldHolder;
import org.gtlcore.gtlcore.api.machine.multiblock.ParallelMachine;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Set;
import java.util.function.Predicate;
import java.util.function.Supplier;

public class ComponentAssemblerMachine extends WorkableElectricMultiblockMachine
    implements IThreadedRecipeMachine,
    ParallelMachine,
    IMachineLife,
    IStructureTierMachine,
    IDropSaveMachine {

    @Persisted
    @DescSynced
    private final StructureTierTrait structureTierTrait;
    private static ManagedFieldHolder FIELD_HOLDER;

    @Override
    public int getMaxParallel() {
        return effectiveParallel();
    }

    public static final String RECIPE_TIER_KEY = "CATier";

    public ComponentAssemblerMachine(
        IMachineBlockEntity holder,
        Supplier<BlockPattern> pattern,
        Supplier<String[][]> slices,
        Predicate<Character> tierCells,
        Object... args
    ) {
        super(holder, args);
        this.structureTierTrait = new StructureTierTrait(
            this,
            StructureUpgradeSupport.layout(pattern, slices, tierCells),
            null,
            Set.of("CoilType"),
            StructureUpgradeSupport.noOpSync()
        );
    }

    private boolean upgraded() {
        return structureTierTrait.getStructureTier() >= 2;
    }

    private int maxRecipeTier() {
        return upgraded() ? GTValues.UV : GTValues.IV;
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
            StructureUpgradeSupport.cost("gtceu:steel_machine_casing", 32),
            StructureUpgradeSupport.cost("gtceu:high_power_casing", 32),
            StructureUpgradeSupport.cost("gtceu:clean_machine_casing", 32)
        );
    }

    @Override
    public boolean checkPattern() {
        return structureTierTrait.checkPattern();
    }

    @Override
    public ManagedFieldHolder getFieldHolder() {
        if (FIELD_HOLDER == null) {
            FIELD_HOLDER = new ManagedFieldHolder(ComponentAssemblerMachine.class, super.getFieldHolder());
        }
        return FIELD_HOLDER;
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
        textList.add(Component.translatable("gtlmodular.structure_upgrade.component_assembler"));
    }

    @Override
    protected RecipeLogic createRecipeLogic(Object... args) {
        return new ThreadedRecipeLogic(this);
    }

    @Override
    public void onMachinePlaced(@Nullable LivingEntity player, ItemStack stack) {
        if (player instanceof Player p && getRecipeLogic() instanceof ThreadedRecipeLogic logic) {
            logic.setGridUser(p.getUUID());
        }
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
    public int baseThreads() {
        return upgraded() ? 8 : 4;
    }

    @Override
    public int parallelMultiplier() {
        return 1;
    }

    @Nullable
    @Override
    public GTRecipe fullModifyRecipe(GTRecipe recipe, OCParams params, OCResult result) {
        CompoundTag data = recipe.data;
        if (data != null && data.contains(RECIPE_TIER_KEY) && data.getInt(RECIPE_TIER_KEY) > maxRecipeTier()) {
            return null;
        }
        return super.fullModifyRecipe(recipe, params, result);
    }
}
