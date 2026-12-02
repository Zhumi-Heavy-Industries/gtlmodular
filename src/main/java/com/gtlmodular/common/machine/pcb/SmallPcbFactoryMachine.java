package com.gtlmodular.common.machine.pcb;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.machine.IMachineBlockEntity;
import com.gregtechceu.gtceu.api.machine.feature.IMachineLife;
import com.gregtechceu.gtceu.api.machine.multiblock.WorkableElectricMultiblockMachine;
import com.gregtechceu.gtceu.api.machine.trait.RecipeLogic;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.RecipeHelper;
import com.gregtechceu.gtceu.api.recipe.logic.OCParams;
import com.gregtechceu.gtceu.api.recipe.logic.OCResult;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import com.gtlmodular.common.machine.engine.IThreadedRecipeMachine;
import com.gtlmodular.common.machine.engine.ThreadedRecipeLogic;
import org.gtlcore.gtlcore.api.machine.multiblock.ParallelMachine;
import org.jetbrains.annotations.Nullable;

public class SmallPcbFactoryMachine extends WorkableElectricMultiblockMachine
    implements IThreadedRecipeMachine, ParallelMachine, IMachineLife {

    @Override
    public int getMaxParallel() {
        return effectiveParallel();
    }

    public static final int THREADS = 2;

    public static final int PARALLEL = 1024;

    public static final long HIGH_TIER_EUT = GTValues.V[GTValues.LuV];

    public static final int HIGH_TIER_ENERGY_MULTIPLIER = 4;

    public SmallPcbFactoryMachine(IMachineBlockEntity holder, Object... args) {
        super(holder, args);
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
    public int baseThreads() {
        return THREADS;
    }

    @Override
    public int parallelMultiplier() {
        return PARALLEL;
    }

    @Override
    public boolean usesParallelHatch() {
        return false;
    }

    @Nullable
    @Override
    public GTRecipe fullModifyRecipe(GTRecipe recipe, OCParams params, OCResult result) {
        GTRecipe effective = recipe;
        long eut = RecipeHelper.getInputEUt(recipe);
        if (eut >= HIGH_TIER_EUT) {
            GTRecipe copy = recipe.copy();
            long scaled = eut > Long.MAX_VALUE / HIGH_TIER_ENERGY_MULTIPLIER ? Long.MAX_VALUE :
                eut * HIGH_TIER_ENERGY_MULTIPLIER;
            RecipeHelper.setInputEUt(copy, scaled);
            effective = copy;
        }
        return super.fullModifyRecipe(effective, params, result);
    }
}
