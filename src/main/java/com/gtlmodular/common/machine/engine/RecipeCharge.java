package com.gtlmodular.common.machine.engine;

import com.gregtechceu.gtceu.api.recipe.GTRecipe;

public interface RecipeCharge {

    boolean check(GTRecipe recipe);

    boolean commit();

    /** 回滚本次预留（提交前无副作用则为空操作）。 */
    void rollback();
}
