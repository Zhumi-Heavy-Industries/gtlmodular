package com.gtlmodular.common.machine.engine;

import com.gregtechceu.gtceu.api.capability.IParallelHatch;
import com.gregtechceu.gtceu.api.machine.feature.IRecipeLogicMachine;
import com.gregtechceu.gtceu.api.machine.feature.multiblock.IMultiController;
import com.gregtechceu.gtceu.api.machine.feature.multiblock.IMultiPart;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;

import net.minecraft.resources.ResourceLocation;

import com.gtlmodular.common.machine.thread.IThreadHatchPart;
import it.unimi.dsi.fastutil.objects.ObjectOpenHashSet;
import it.unimi.dsi.fastutil.objects.ObjectSet;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class CrossRecipeTrait {

    private final IRecipeLogicMachine machine;
    private final IThreadedRecipeMachine threaded;
    private final ConcurrentRecipeEngine engine;

    private final List<IThreadHatchPart> threadHatches = new ArrayList<>();

    private final List<IParallelHatch> parallelHatches = new ArrayList<>();

    /** GTO 的 {@code lastRecipes}：本工程用配方 id 代替定义对象，避免依赖 GTM 内部结构。 */
    public final ObjectSet<ResourceLocation> lastRecipes = new ObjectOpenHashSet<>();

    private final Map<ResourceLocation, ResourceLocation> realRecipeIds = new HashMap<>();

    public long maxParallel = 0L;
    public long availableParallel = 0L;
    public long lastParallel = 0L;

    private BatchFinder finder;

    private long checkedTick = Long.MIN_VALUE;
    private int cachedThreads = 1;
    private int cachedParallel = 1;
    private boolean cachedRepeated = true;
    private boolean cachedIndependent = false;

    public CrossRecipeTrait(
        IRecipeLogicMachine machine,
        IThreadedRecipeMachine threaded,
        ConcurrentRecipeEngine engine
    ) {
        this.machine = machine;
        this.threaded = threaded;
        this.engine = engine;
    }

    /** {@link BatchFinder} 构造完成后回填，避免构造期循环依赖。 */
    public void attachFinder(BatchFinder finder) {
        this.finder = finder;
    }

    public void onPartScan(IMultiPart part) {
        if (part instanceof IThreadHatchPart hatch) {
            threadHatches.add(hatch);
        }
        if (part instanceof IParallelHatch parallel) {
            parallelHatches.add(parallel);
        }
    }

    public void onStructureInvalid() {
        threadHatches.clear();
        parallelHatches.clear();
        lastRecipes.clear();
        realRecipeIds.clear();
        maxParallel = 0L;
        availableParallel = 0L;
        lastParallel = 0L;
        checkedTick = Long.MIN_VALUE;
        cachedThreads = 1;
        cachedParallel = 1;
        cachedRepeated = true;
        cachedIndependent = false;
    }

    private void refresh() {
        long now;
        try {
            var self = machine.self();
            now = self == null || self.getLevel() == null ? Long.MIN_VALUE : self.getOffsetTimer();
        } catch (Throwable t) {
            now = Long.MIN_VALUE;
        }
        if (now != Long.MIN_VALUE && now == checkedTick) {
            return;
        }
        checkedTick = now;
        threadHatches.clear();
        parallelHatches.clear();
        if (machine.self() instanceof IMultiController controller && controller.isFormed()) {
            List<IMultiPart> parts = controller.getParts();
            if (parts != null) {
                for (IMultiPart part : parts) {
                    onPartScan(part);
                }
            }
        }
        long threads = 0L;
        for (IThreadHatchPart hatch : threadHatches) {
            threads += Math.max(0, hatch.getThreads());
            if (threads >= Integer.MAX_VALUE) {
                break;
            }
        }
        cachedThreads = threads > 0 ? (int) Math.min(Integer.MAX_VALUE, threads) : Math.max(1, threaded.baseThreads());
        long parallel = Math.max(1, threaded.parallelMultiplier());
        if (threaded.usesParallelHatch()) {
            int maxHatch = 1;
            for (IParallelHatch hatch : parallelHatches) {
                maxHatch = Math.max(maxHatch, hatch.getCurrentParallel());
            }
            parallel *= maxHatch;
        }
        cachedParallel = (int) Math.min(Integer.MAX_VALUE, parallel);
        cachedRepeated = threaded.threadHatchRepeatedRecipes();
        cachedIndependent = threaded.threadHatchIndependent();
    }

    public int getThread() {
        refresh();
        return Math.max(1, cachedThreads);
    }

    public int getParallel() {
        refresh();
        return Math.max(1, cachedParallel);
    }

    public boolean isRepeatedRecipes() {
        refresh();
        return cachedRepeated;
    }

    public boolean isIndependentThread() {
        refresh();
        return cachedIndependent;
    }

    public int slotCount() {
        return isIndependentThread() ? getThread() : 1;
    }

    public int parallelBudget() {
        long perLong = originParallel();
        int per = (int) Math.min(Integer.MAX_VALUE, Math.max(1L, perLong));
        if (isIndependentThread()) {
            int threads = Math.max(1, getThread());
            return (int) Math.max(1L, per / (long) threads);
        }
        long merged = perLong * getThread();
        return (int) Math.min(Integer.MAX_VALUE, Math.max(1L, merged));
    }

    @Nullable
    public GTRecipe getRecipe() {
        return engine.isEmpty() ? null : engine.get(0).recipe;
    }

    public long currentRecipeParallel() {
        GTRecipe recipe = getRecipe();
        return recipe == null ? 0L : Math.max(0L, recipe.parallels);
    }

    public long originParallel() {
        refresh();
        long origin = 1L;
        if (threaded.usesParallelHatch()) {
            for (IParallelHatch hatch : parallelHatches) {
                long cur = hatch.getCurrentParallel();
                if (cur > origin) {
                    origin = cur;
                }
            }
        }
        return Math.max(1L, origin);
    }

    public ResourceLocation getRealRecipe(@Nullable GTRecipe raw, @Nullable GTRecipe selected) {
        ResourceLocation rawId = raw == null ? null : raw.getId();
        ResourceLocation selectedId = selected == null ? null : selected.getId();
        if (rawId != null && selectedId != null && !rawId.equals(selectedId)) {
            if (realRecipeIds.size() >= 256) {
                realRecipeIds.clear();
            }
            realRecipeIds.put(selectedId, rawId);
        }
        return rawId != null ? rawId : selectedId;
    }

    public ResourceLocation realIdOf(@Nullable ResourceLocation id) {
        if (id == null) {
            return null;
        }
        ResourceLocation real = realRecipeIds.get(id);
        return real != null ? real : id;
    }

    private final ObjectSet<ResourceLocation> runningIdsScratch = new ObjectOpenHashSet<>();

    public ObjectSet<ResourceLocation> runningRecipeIds() {
        ObjectSet<ResourceLocation> ids = runningIdsScratch;
        ids.clear();
        for (int i = 0; i < engine.size(); i++) {
            GTRecipe recipe = engine.get(i).recipe;
            if (recipe != null && recipe.getId() != null) {
                ids.add(realIdOf(recipe.getId()));
            }
        }
        return ids;
    }

    public void refreshParallelStats() {
        long cap = (long) parallelBudget() * slotCount();
        maxParallel = Math.min(Integer.MAX_VALUE, Math.max(1L, cap));
        long used = 0L;
        for (int i = 0; i < engine.size(); i++) {
            used += engine.get(i).use;
        }
        availableParallel = Math.max(0L, maxParallel - Math.max(0L, used));
    }

    @Nullable
    public GTRecipe lookupRecipe(@Nullable RecipeCharge charge) {
        return finder == null ? null : finder.lookupRecipe(charge);
    }

    public void noteThreadOpened(@Nullable GTRecipe raw, @Nullable GTRecipe selected) {
        ResourceLocation id = getRealRecipe(raw, selected);
        if (id != null) {
            if (lastRecipes.size() >= 64) {
                lastRecipes.clear();
            }
            lastRecipes.add(id);
        }
        long use = selected == null ? 1L : Math.max(1L, selected.parallels);
        lastParallel = use;
        availableParallel = Math.max(0L, availableParallel - use);
    }
}
