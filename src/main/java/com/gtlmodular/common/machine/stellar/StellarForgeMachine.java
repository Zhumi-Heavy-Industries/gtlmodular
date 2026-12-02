package com.gtlmodular.common.machine.stellar;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.machine.IMachineBlockEntity;
import com.gregtechceu.gtceu.api.machine.feature.IExplosionMachine;
import com.gregtechceu.gtceu.api.machine.trait.RecipeLogic;
import com.gregtechceu.gtceu.api.misc.EnergyContainerList;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;

import net.minecraft.network.chat.Component;

import org.gtlcore.gtlcore.common.machine.multiblock.electric.TierCasingMachine;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;

public class StellarForgeMachine extends TierCasingMachine implements IExplosionMachine {

    private static final float EXPLOSION_POWER = 20.0F;

    private int consecutiveRecipes;

    /** 爆炸只触发一次，避免 doExplosion 之后同 tick 又被 WAITING 重入。 */
    private boolean exploded;

    public StellarForgeMachine(IMachineBlockEntity holder) {
        super(holder, "SCTier");
    }

    @Override
    public void onStructureFormed() {
        super.onStructureFormed();
        this.tier = switch (this.getCasingTier()) {
            case 3 -> GTValues.MAX;
            case 2 -> GTValues.OpV;
            default -> GTValues.UXV;
        };
        this.exploded = false;
    }

    @Override
    public void onStructureInvalid() {
        super.onStructureInvalid();
        this.consecutiveRecipes = 0;
        this.exploded = false;
    }

    @Override
    public boolean beforeWorking(@Nullable GTRecipe recipe) {
        if (!super.beforeWorking(recipe)) {
            return false;
        }
        if (recipe != null) {
            this.consecutiveRecipes++;
            if (this.consecutiveRecipes > 1) {
                recipe.duration = Math.max(1, recipe.duration / 2);
            }
        }
        return true;
    }

    @Override
    public void onWaiting() {
        super.onWaiting();
        if (this.exploded || !this.isFormed() || this.getLevel() == null || this.getLevel().isClientSide()) {
            return;
        }
        RecipeLogic logic = this.getRecipeLogic();
        if (logic == null || logic.getProgress() <= 0) {
            return;
        }
        EnergyContainerList energy = this.getEnergyContainer();
        if (energy == null || energy.getEnergyStored() <= 0L) {
            this.exploded = true;
            logic.setWorkingEnabled(false);
            logic.resetRecipeLogic();

            this.doExplosion(EXPLOSION_POWER);
        }
    }

    @Override
    public void addDisplayText(@NotNull List<Component> textList) {
        super.addDisplayText(textList);
        if (this.isFormed()) {
            textList.add(
                Component.translatable(
                    "gtlmodular.machine.stellar_forge.display.tier", this.getCasingTier()
                )
            );
        }
    }
}
