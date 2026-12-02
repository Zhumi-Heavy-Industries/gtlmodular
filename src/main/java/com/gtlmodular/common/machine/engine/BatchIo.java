package com.gtlmodular.common.machine.engine;

import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.machine.feature.IRecipeLogicMachine;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;

import com.gtlmodular.GTLModular;
import org.gtlcore.gtlcore.api.recipe.RecipeRunnerHelper;

final class BatchIo {

    private final IRecipeLogicMachine machine;
    private final IBatchLogicOwner owner;
    private final BatchFinder finder;
    private final BatchDiagnostics diag;

    BatchIo(
        IRecipeLogicMachine machine,
        IBatchLogicOwner owner,
        BatchFinder finder,
        BatchDiagnostics diag
    ) {
        this.machine = machine;
        this.owner = owner;
        this.finder = finder;
        this.diag = diag;
    }

    boolean consumeInputs(GTRecipe recipe) {
        if (!machine.beforeWorking(recipe)) {
            diag.reject("beforeWorking 拒绝（线圈温度/配方门槛）: " + recipe.getId(), null, null);
            return false;
        }
        recipe.preWorking(machine);
        if (!RecipeRunnerHelper.handleRecipeInput(machine, recipe)) {
            diag.reject("扣料失败(输入仓/ME样板仓不够): " + recipe.getId(), null, null);
            machine.afterWorking();
            return false;
        }
        finder.clearCooldowns();
        return true;
    }

    boolean tickInputs(GTRecipe recipe) {
        if (!recipe.matchTickRecipe(machine).isSuccess()) {
            return false;
        }
        return recipe.handleTickRecipeIO(IO.IN, machine, owner.chanceCaches());
    }

    void finishOutputs(GTRecipe recipe) {
        try {
            machine.afterWorking();
            recipe.postWorking(machine);
            if (!RecipeRunnerHelper.handleRecipeOutput(machine, recipe)) {
                GTLModular.LOGGER.warn("线程批次产物未完全输出 @{}", machine.self().getPos());
            }
        } catch (Throwable failure) {
            GTLModular.LOGGER.warn(
                "[gtlmodular] 线程批次收尾异常 @{}: {}", machine.self().getPos(), failure.toString()
            );
        }
    }
}
