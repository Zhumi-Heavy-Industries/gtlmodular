package com.gtlmodular.common.machine.print;

import com.gregtechceu.gtceu.api.machine.IMachineBlockEntity;
import com.gregtechceu.gtceu.api.machine.feature.IMachineLife;
import com.gregtechceu.gtceu.api.machine.multiblock.WorkableElectricMultiblockMachine;
import com.gregtechceu.gtceu.api.machine.trait.RecipeLogic;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import com.gtlmodular.common.machine.engine.IThreadedRecipeMachine;
import com.gtlmodular.common.machine.engine.ThreadedRecipeLogic;
import org.gtlcore.gtlcore.api.machine.multiblock.ParallelMachine;
import org.jetbrains.annotations.Nullable;

public class DisposableToolPrinterMultiblockMachine extends WorkableElectricMultiblockMachine
    implements IThreadedRecipeMachine, ParallelMachine, IMachineLife {

    @Override
    public int getMaxParallel() {
        return effectiveParallel();
    }

    public static final int THREADS = 8;

    public DisposableToolPrinterMultiblockMachine(IMachineBlockEntity holder, Object... args) {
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
    public void onStructureFormed() {
        super.onStructureFormed();
    }

    @Override
    public void onStructureInvalid() {
        super.onStructureInvalid();
    }

    @Override
    public int baseThreads() {
        return THREADS;
    }

    @Override
    public int parallelMultiplier() {
        return 1;
    }
}
