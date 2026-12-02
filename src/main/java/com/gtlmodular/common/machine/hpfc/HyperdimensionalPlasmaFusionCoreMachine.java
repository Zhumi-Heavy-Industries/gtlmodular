package com.gtlmodular.common.machine.hpfc;

import com.gregtechceu.gtceu.api.block.ICoilType;
import com.gregtechceu.gtceu.api.machine.IMachineBlockEntity;
import com.gregtechceu.gtceu.api.machine.feature.IMachineLife;
import com.gregtechceu.gtceu.api.machine.multiblock.CoilWorkableElectricMultiblockMachine;
import com.gregtechceu.gtceu.api.machine.trait.RecipeLogic;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import com.gtlmodular.common.machine.engine.IThreadedRecipeMachine;
import com.gtlmodular.common.machine.engine.ThreadedRecipeLogic;
import org.gtlcore.gtlcore.common.data.GTLRecipeTypes;
import org.jetbrains.annotations.Nullable;

public final class HyperdimensionalPlasmaFusionCoreMachine extends CoilWorkableElectricMultiblockMachine
    implements IThreadedRecipeMachine, IMachineLife {

    private static final int SUPER_HEAT_CAPACITY = 32_000;

    public HyperdimensionalPlasmaFusionCoreMachine(IMachineBlockEntity holder) {
        super(holder);
    }

    public boolean hasThreadHatch() {
        return threadHatchThreads() > 0;
    }

    @Override
    public int baseThreads() {
        return 1;
    }

    @Override
    public int parallelMultiplier() {
        return 1;
    }

    @Override
    protected RecipeLogic createRecipeLogic(Object... args) {
        return new ThreadedRecipeLogic(this) {

            @Override
            protected boolean useNativeRecipeLogic() {
                return !hasThreadHatch();
            }

            @Override
            public boolean crossTableScan() {
                return false;
            }

            @Override
            public boolean acceptsCandidate(GTRecipe recipe) {
                // Skip invalid batches before the native beforeWorking hook can interrupt active work.
                return acceptsThreadedRecipe(recipe) && recipe.checkConditions(this).isSuccess();
            }
        };
    }

    private boolean acceptsThreadedRecipe(GTRecipe recipe) {
        if (recipe.getType() != getRecipeType()) {
            return false;
        }
        ICoilType coil = getCoilType();
        if (coil == null) {
            return false;
        }
        int heat = coil.getCoilTemperature();
        // GTLCore reports its super-heat-capacity coil as 273 K.
        heat = heat == 273 ? SUPER_HEAT_CAPACITY : heat;
        return recipe.getType() == GTLRecipeTypes.STELLAR_FORGE_RECIPES ? heat == SUPER_HEAT_CAPACITY :
            recipe.data.getInt("ebf_temp") <= heat;
    }

    @Override
    public void onMachinePlaced(@Nullable LivingEntity player, ItemStack stack) {
        if (player instanceof Player owner && getRecipeLogic() instanceof ThreadedRecipeLogic logic) {
            logic.setGridUser(owner.getUUID());
        }
    }
}
