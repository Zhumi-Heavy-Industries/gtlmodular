package com.gtlmodular.common.machine.hpfc;

import com.gregtechceu.gtceu.api.block.ICoilType;
import com.gregtechceu.gtceu.api.machine.IMachineBlockEntity;
import com.gregtechceu.gtceu.api.machine.feature.IMachineLife;
import com.gregtechceu.gtceu.api.machine.feature.multiblock.IMultiPart;
import com.gregtechceu.gtceu.api.machine.multiblock.CoilWorkableElectricMultiblockMachine;
import com.gregtechceu.gtceu.api.machine.trait.RecipeLogic;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.logic.OCParams;
import com.gregtechceu.gtceu.api.recipe.logic.OCResult;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import com.gtlmodular.common.machine.engine.IIndependentThreadHost;
import com.gtlmodular.common.machine.engine.IThreadedRecipeMachine;
import com.gtlmodular.common.machine.engine.ThreadedRecipeLogic;
import com.gtlmodular.common.machine.thread.IThreadHatchPart;
import org.gtlcore.gtlcore.api.machine.multiblock.ParallelMachine;
import org.jetbrains.annotations.Nullable;

import java.util.HashSet;
import java.util.Set;

public class HyperdimensionalPlasmaFusionCoreMachine extends CoilWorkableElectricMultiblockMachine
    implements IThreadedRecipeMachine, IIndependentThreadHost, ParallelMachine, IMachineLife {

    @Override
    public int getMaxParallel() {
        return effectiveParallel();
    }

    public static final int BASE_THREADS = 1;

    public static final int URUIUM_TEMPERATURE = 32000;

    private static final int URUIUM_RAW_TEMPERATURE = 273;

    public HyperdimensionalPlasmaFusionCoreMachine(IMachineBlockEntity holder, Object... args) {
        super(holder);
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
    public boolean engineRequiresThreadHatch() {
        return false;
    }

    @Override
    public int baseThreads() {
        return BASE_THREADS;
    }

    public int totalThreads() {
        return effectiveThreads();
    }

    @Override
    public int parallelMultiplier() {
        return 1;
    }

    @Override
    public boolean usesParallelHatch() {
        return true;
    }

    public int coilTemperature() {
        ICoilType coil = getCoilType();
        if (coil == null) {
            return 0;
        }
        int temperature = coil.getCoilTemperature();
        return temperature == URUIUM_RAW_TEMPERATURE ? URUIUM_TEMPERATURE : temperature;
    }

    @Override
    public boolean beforeWorking(GTRecipe recipe) {
        if (recipe.data.getInt("ebf_temp") > coilTemperature()) {
            return false;
        }
        return super.beforeWorking(recipe);
    }

    private long threadStateTick = Long.MIN_VALUE;
    private boolean threadStateRepeated = true;
    private boolean threadStateIndependent;

    private void refreshThreadState() {
        if (getLevel() == null) {
            return;
        }
        long now = getOffsetTimer();
        if (now == threadStateTick) {
            return;
        }
        threadStateTick = now;
        boolean repeated = true;
        boolean independent = false;
        for (IMultiPart part : getParts()) {
            if (part instanceof IThreadHatchPart hatch) {
                if (!hatch.isRepeatedRecipes()) {
                    repeated = false;
                }
                if (hatch.isIndependentThread()) {
                    independent = true;
                }
            }
        }
        threadStateRepeated = repeated;
        threadStateIndependent = independent;
    }

    public boolean isRepeatedRecipesAllowed() {
        refreshThreadState();
        return threadStateRepeated;
    }

    public boolean isIndependentThreadRequested() {
        refreshThreadState();
        return threadStateIndependent;
    }

    public boolean isThreadDedupeActive() {
        refreshThreadState();
        return !threadStateRepeated;
    }

    private long dedupeCacheTick = Long.MIN_VALUE;
    private int dedupeCacheSize = -1;
    private Set<ResourceLocation> dedupeCache = Set.of();

    private boolean isRecipeOccupiedByThread(GTRecipe recipe) {
        if (recipe == null || recipe.getId() == null) {
            return false;
        }
        if (!(getRecipeLogic() instanceof ThreadedRecipeLogic logic)) {
            return false;
        }
        long now = getOffsetTimer();
        int size = logic.runningBatches();
        if (now != dedupeCacheTick || size != dedupeCacheSize) {
            Set<ResourceLocation> ids = new HashSet<>();
            for (ThreadedRecipeLogic.BatchView view : logic.snapshotBatches()) {
                GTRecipe running = view.recipe();
                if (running != null && running.getId() != null) {
                    ids.add(running.getId());
                }
            }
            this.dedupeCache = ids;
            this.dedupeCacheTick = now;
            this.dedupeCacheSize = size;
        }
        return dedupeCache.contains(recipe.getId());
    }

    @Override
    public GTRecipe fullModifyRecipe(GTRecipe recipe, OCParams ocParams, OCResult ocResult) {
        if (isThreadDedupeActive() && isRecipeOccupiedByThread(recipe)) {
            return null;
        }
        return super.fullModifyRecipe(recipe, ocParams, ocResult);
    }

    public String threadStateSummary() {
        return "threads=" + totalThreads() + " repeated=" + isRepeatedRecipesAllowed() + " independentRequested=" +
            isIndependentThreadRequested() + " dedupe=" + isThreadDedupeActive();
    }
}
