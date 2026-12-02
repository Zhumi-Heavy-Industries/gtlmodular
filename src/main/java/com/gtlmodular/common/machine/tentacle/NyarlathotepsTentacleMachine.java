package com.gtlmodular.common.machine.tentacle;

import com.gregtechceu.gtceu.api.block.ICoilType;
import com.gregtechceu.gtceu.api.machine.IMachineBlockEntity;
import com.gregtechceu.gtceu.api.machine.feature.IMachineLife;
import com.gregtechceu.gtceu.api.machine.feature.multiblock.IMultiPart;
import com.gregtechceu.gtceu.api.machine.multiblock.CoilWorkableElectricMultiblockMachine;
import com.gregtechceu.gtceu.api.machine.trait.RecipeLogic;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.logic.OCParams;
import com.gregtechceu.gtceu.api.recipe.logic.OCResult;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import com.gtlmodular.common.machine.engine.IIndependentThreadHost;
import com.gtlmodular.common.machine.engine.IThreadedRecipeMachine;
import com.gtlmodular.common.machine.engine.ThreadedRecipeLogic;
import com.gtlmodular.common.machine.thread.IThreadHatchPart;
import org.gtlcore.gtlcore.api.machine.multiblock.ParallelMachine;
import org.gtlcore.gtlcore.api.machine.trait.IRecipeCapabilityMachine;
import org.jetbrains.annotations.Nullable;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class NyarlathotepsTentacleMachine extends CoilWorkableElectricMultiblockMachine
    implements IThreadedRecipeMachine, IIndependentThreadHost, ParallelMachine, IMachineLife {

    @Override
    public int getMaxParallel() {
        return effectiveParallel();
    }

    private boolean hasParallelHatch() {
        return this instanceof IRecipeCapabilityMachine capabilityMachine &&
            capabilityMachine.getParallelHatch() != null;
    }

    public static final int BASE_THREADS = 1;

    public static final int BASE_COIL_TEMPERATURE = 1800;

    public static final int TEMPERATURE_STEP = 900;

    public static final int MAX_PARALLEL = Integer.MAX_VALUE;

    public NyarlathotepsTentacleMachine(IMachineBlockEntity holder, Object... args) {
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

    private int dedupeSkips;

    @Override
    public GTRecipe fullModifyRecipe(GTRecipe recipe, OCParams ocParams, OCResult ocResult) {
        if (isThreadDedupeActive() && isRecipeOccupiedByThread(recipe)) {
            dedupeSkips++;
            return null;
        }
        return super.fullModifyRecipe(recipe, ocParams, ocResult);
    }

    @Override
    public void addDisplayText(List<Component> textList) {
        super.addDisplayText(textList);
    }

    public String threadStateSummary() {
        return "threads=" + totalThreads() + " repeated=" + isRepeatedRecipesAllowed() + " independentRequested=" +
            isIndependentThreadRequested() + " dedupe=" + isThreadDedupeActive() + " skips=" + dedupeSkips;
    }

    @Override
    public boolean usesParallelHatch() {
        return true;
    }

    @Override
    public int parallelMultiplier() {
        if (!hasParallelHatch()) {
            return 1;
        }
        ICoilType coil = getCoilType();
        int temperature = coil == null ? BASE_COIL_TEMPERATURE : coil.getCoilTemperature();
        int steps = Math.max(0, (temperature - BASE_COIL_TEMPERATURE) / TEMPERATURE_STEP);
        long parallel = 1L << Math.min(steps, 30);
        return (int) Math.min(MAX_PARALLEL, parallel);
    }

    public int getCoilTemperature() {
        ICoilType coil = getCoilType();
        return coil == null ? BASE_COIL_TEMPERATURE : coil.getCoilTemperature();
    }
}
