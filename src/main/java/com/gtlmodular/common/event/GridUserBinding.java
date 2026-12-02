package com.gtlmodular.common.event;

import com.gregtechceu.gtceu.api.blockentity.MetaMachineBlockEntity;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.machine.feature.IRecipeLogicMachine;

import net.minecraftforge.event.entity.player.PlayerInteractEvent;

import com.gtlmodular.common.machine.engine.ThreadedRecipeLogic;

public final class GridUserBinding {

    private GridUserBinding() {}

    public static void onRightClick(PlayerInteractEvent.RightClickBlock event) {
        try {
            if (event.getLevel() == null || event.getLevel().isClientSide || event.getEntity() == null) {
                return;
            }
            if (!(event.getLevel().getBlockEntity(event.getPos()) instanceof MetaMachineBlockEntity mbe)) {
                return;
            }
            MetaMachine machine = mbe.getMetaMachine();
            if (
                machine instanceof IRecipeLogicMachine recipeMachine &&
                    recipeMachine.getRecipeLogic() instanceof ThreadedRecipeLogic logic
            ) {
                logic.setGridUser(event.getEntity().getUUID());
            }
        } catch (Throwable ignored) {}
    }
}
