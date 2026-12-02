package com.gtlmodular.common.machine.engine;

import com.gregtechceu.gtceu.api.machine.feature.IRecipeLogicMachine;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.GTRecipeType;
import com.gregtechceu.gtceu.common.data.GTRecipeModifiers;

import net.minecraft.resources.ResourceLocation;

import com.gtlmodular.common.config.GTLModularConfig;
import com.mojang.datafixers.util.Pair;
import it.unimi.dsi.fastutil.objects.ObjectOpenHashSet;
import it.unimi.dsi.fastutil.objects.ObjectSet;
import org.gtlcore.gtlcore.api.recipe.RecipeRunnerHelper;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public final class BatchFinder {

    static final int SCAN_BUDGET = 24;
    static final int IDLE_COOLDOWN_TICKS = 10;

    static final int MAX_STARTS_PER_TICK = 8;

    private final IRecipeLogicMachine machine;
    private final IBatchLogicOwner owner;
    private final ConcurrentRecipeEngine engine;
    private final BatchDiagnostics diag;
    private final CrossRecipeTrait trait;

    private int startsThisTick;

    /** 合并模式日志节流：同一台机器每 100 tick 最多一行，避免刷屏。 */
    private long lastMergeLogAt;

    private static final class TableScanState {

        int cursor;
        long cooldownUntil;
        int idlePasses;
    }

    private final Map<GTRecipeType, TableScanState> scanStates = new IdentityHashMap<>();
    private int lastSuccessfulTypeIdx;

    private final List<GTRecipe> prefetchPending = new ArrayList<>();

    private final List<GTRecipe> prefetchScratch = new ArrayList<>();

    private static final class CachedTable {

        final Object branch;
        final int nodes;
        final int specialNodes;
        final List<GTRecipe> recipes;

        CachedTable(Object branch, int nodes, int specialNodes, List<GTRecipe> recipes) {
            this.branch = branch;
            this.nodes = nodes;
            this.specialNodes = specialNodes;
            this.recipes = recipes;
        }

        boolean matches(Object branch, int nodes, int specialNodes) {
            return this.branch == branch && this.nodes == nodes && this.specialNodes == specialNodes;
        }
    }

    private static final Map<GTRecipeType, CachedTable> TABLE_CACHE = new ConcurrentHashMap<>();

    static List<GTRecipe> recipesFor(GTRecipeType type) {
        var branch = type.getLookup().getLookup();
        int nodes = branch.getNodes().size();
        int special = branch.getSpecialNodes().size();
        CachedTable cached = TABLE_CACHE.get(type);
        if (cached != null && cached.matches(branch, nodes, special)) {
            return cached.recipes;
        }
        // compute：并发下同一张表只展开一次；返回的 recipes 是不可变 toList()，多线程读安全。
        CachedTable fresh = TABLE_CACHE.compute(
            type,
            (k, old) -> {
                if (old != null && old.matches(branch, nodes, special)) {
                    return old;
                }
                List<GTRecipe> recipes = branch.getRecipes(true).filter(r -> !r.isFuel()).toList();
                return new CachedTable(branch, nodes, special, recipes);
            }
        );
        return fresh.recipes;
    }

    public BatchFinder(
        IRecipeLogicMachine machine,
        IBatchLogicOwner owner,
        ConcurrentRecipeEngine engine,
        BatchDiagnostics diag,
        CrossRecipeTrait trait
    ) {
        this.machine = machine;
        this.owner = owner;
        this.engine = engine;
        this.diag = diag;
        this.trait = trait;
    }

    public void beginTick() {
        lastSuccessfulTypeIdx = 0;
        startsThisTick = 0;
    }

    public void clearCooldowns() {
        for (TableScanState s : scanStates.values()) {
            s.cooldownUntil = 0;
            s.idlePasses = 0;
        }
    }

    public void reset() {
        scanStates.clear();
        lastSuccessfulTypeIdx = 0;
        prefetchPending.clear();
    }

    private static long idleCooldown(TableScanState state) {
        state.idlePasses = Math.min(4, state.idlePasses + 1);
        return (long) IDLE_COOLDOWN_TICKS << (state.idlePasses - 1);
    }

    private boolean tryAcceptMerged(
        GTRecipeType type,
        GTRecipe raw,
        boolean repeated,
        @Nullable ObjectSet<ResourceLocation> seenIds,
        List<GTRecipe> accepted
    ) {
        if (raw.getType() != type) {
            diag.noteScanReject(type, raw, "合并：非本表配方（假人/跨表）", null);
            return false;
        }
        if (!repeated && raw.getId() != null && !seenIds.add(raw.getId())) {
            return false;
        }
        if (!RecipeRunnerHelper.matchRecipeInput(machine, raw)) {
            diag.noteScanReject(type, raw, "合并：原料不足", null);
            return false;
        }
        if (!owner.acceptsCandidate(raw)) {
            diag.noteScanReject(type, raw, "合并：机器准入门槛拒绝", null);
            return false;
        }
        // 超出机器实际可用料，就必须停止再收——否则合并配方要 N 份料、机器只有 1 份，
        accepted.add(raw);
        if (accepted.size() == 1) {
            return true;
        }
        GTRecipe probe = RecipeMerger.merge(accepted);
        if (probe != null && !RecipeRunnerHelper.matchRecipeInput(machine, probe)) {
            accepted.remove(accepted.size() - 1); // 回滚：这批料只够已收的那些
            diag.noteScanReject(type, raw, "合并：累积输入已超出可用料（本条不并入）", null);
            return false;
        }
        return true;
    }

    @Nullable
    public GTRecipe lookupRecipe(@Nullable RecipeCharge charge) {
        if (startsThisTick >= MAX_STARTS_PER_TICK) {
            return null;
        }
        GTRecipeType current = machine.getRecipeType();
        if (current == null) {
            return null;
        }

        trait.refreshParallelStats();
        boolean repeated = trait.isRepeatedRecipes();

        if (GTLModularConfig.isThreadingRecipeLock()) {
            GTRecipe locked = LockRecipeSupport.lockedRecipe(owner.asRecipeLogic());
            if (locked != null) {
                boolean runningNow = locked.getId() != null && trait.runningRecipeIds().contains(locked.getId());
                if (
                    !LockRecipeSupport.stillValid(
                        machine, owner.asRecipeLogic(), locked, runningNow
                    )
                ) {
                    diag.reject("配方锁定：锁定的配方当前做不了，停机等待（不改跑其它配方）", locked, null);
                    return null;
                }
            }
        }

        if (!trait.isIndependentThread()) {
            return lookupMerged(charge, repeated);
        }

        int parallelBudget = trait.parallelBudget();
        ObjectSet<ResourceLocation> runningIds = null;
        if (!repeated) {
            runningIds = trait.runningRecipeIds();
        }

        GTRecipeType[] types = machine.getRecipeTypes();
        boolean allTypes = owner.crossTableScan() && types != null && types.length > 1;
        if (!allTypes) {
            return findForType(current, charge, repeated, parallelBudget, runningIds);
        }
        int n = types.length;
        int startIdx = lastSuccessfulTypeIdx % n;
        int candidatesSum = 0;
        List<String> perTable = new ArrayList<>(n);
        for (int i = 0; i < n; i++) {
            int idx = (startIdx + i) % n;
            diag.forgetScannedThisCall();
            GTRecipe recipe = findForType(types[idx], charge, repeated, parallelBudget, runningIds);
            if (recipe != null) {
                lastSuccessfulTypeIdx = idx;
                return recipe;
            }
            if (diag.scannedThisCall()) {
                candidatesSum += diag.candidates();
                perTable.add(String.valueOf(types[idx].registryName) + " → " + diag.detail());
                diag.clearRecipeContext();
            }
        }
        if (!perTable.isEmpty()) {
            diag.setCandidates(candidatesSum);
            diag.reject("全部配方表都无可用配方（共 " + n + " 张）｜" + String.join("；", perTable), null, null);
        }
        return null;
    }

    private GTRecipe lookupMerged(@Nullable RecipeCharge charge, boolean repeated) {
        List<GTRecipe> accepted = new ArrayList<>();
        GTRecipeType[] types = machine.getRecipeTypes();
        List<GTRecipeType> scanTypes = (owner.crossTableScan() && types != null && types.length > 1) ? List.of(types) :
            List.of(machine.getRecipeType());
        ObjectSet<ResourceLocation> seenIds = repeated ? null : new ObjectOpenHashSet<>();

        for (GTRecipeType type : scanTypes) {
            if (type == null) {
                continue;
            }
            diag.startTableScan(type);

            // ③ 整表扫描带 cursor 轮转，避免只扫前 24 条导致后面的配方永远看不到。
            List<GTRecipe> meCandidates = owner.meCachedCandidates(type);
            int start = 0;
            int meLimit = Math.min(SCAN_BUDGET, meCandidates.size());
            boolean hasRealInput = owner.hasRealItemOrFluidInput() || BatchSupport.hasWaitingMePattern(machine);

            for (int i = 0; i < meLimit; i++) {
                GTRecipe raw = meCandidates.get(i);
                if (raw == null) {
                    continue;
                }
                diag.addCandidate();
                if (tryAcceptMerged(type, raw, repeated, seenIds, accepted)) {}
            }

            // 再扫整表：缓存为空时必须扫；缓存有料不够时也要兜底扫。
            if (!hasRealInput) {
                continue;
            }
            List<GTRecipe> table = recipesFor(type);
            int total = table.size();
            if (total == 0) {
                continue;
            }
            TableScanState state = scanStates.computeIfAbsent(type, t -> new TableScanState());
            start = state.cursor % total;
            int limit = Math.min(SCAN_BUDGET * 2, total);
            for (int i = 0; i < limit; i++) {
                GTRecipe raw = table.get((start + i) % total);
                if (raw == null) {
                    continue;
                }
                diag.addCandidate();
                tryAcceptMerged(type, raw, repeated, seenIds, accepted);
            }
            state.cursor = (start + limit) % total;
        }

        GTRecipe merged = RecipeMerger.merge(accepted);
        if (merged == null) {
            String why = diag.detail();
            diag.reject("合并模式：没有可合并的配方｜" + why, null, null);
            return null;
        }
        GTRecipe selected = owner.modifyRecipe(merged);
        if (selected == null && accepted.size() > 1) {
            int tried = accepted.size();
            while (selected == null && accepted.size() > 1) {
                accepted.remove(accepted.size() - 1);
                merged = RecipeMerger.merge(accepted);
                if (merged == null) {
                    break;
                }
                selected = owner.modifyRecipe(merged);
            }
            if (selected != null) {}
        }
        if (selected == null) {
            diag.reject("合并模式：合并配方修改器返回 null（含逐条回退）", null, null);
            return null;
        }
        if (owner.usesStandardParallel()) {
            Pair<GTRecipe, Integer> par = GTRecipeModifiers.accurateParallel(
                machine.self(), selected, trait.parallelBudget(), false
            );
            selected = par.getFirst();
            if (selected == null) {
                diag.reject("合并模式：并行计算返回 null", null, null);
                return null;
            }
        }
        if (!RecipeRunnerHelper.matchRecipeInput(machine, selected)) {
            diag.reject("合并模式：合并后输入不足", null, null);
            return null;
        }
        GTRecipe.ActionResult tickResult = selected.matchTickRecipe(machine);
        if (!tickResult.isSuccess()) {
            diag.reject("合并模式：每tick输入不足(EU等)", null, BatchSupport.reasonText(tickResult));
            return null;
        }
        if (charge != null) {
            if (!charge.check(selected) || !charge.commit()) {
                charge.rollback();
                diag.reject("合并模式：资源预留失败", null, null);
                return null;
            }
        }
        startsThisTick++;
        long now = machine.self().getOffsetTimer();
        if (now - lastMergeLogAt >= 100L) {
            lastMergeLogAt = now;
        }
        diag.reject("合并配方已就绪（" + accepted.size() + " 条）", null, null);
        trait.noteThreadOpened(merged, selected);
        return selected;
    }

    private GTRecipe findForType(
        GTRecipeType type,
        @Nullable RecipeCharge charge,
        boolean repeated,
        int parallelBudget,
        @Nullable ObjectSet<ResourceLocation> runningIds
    ) {
        long now = machine.self().getOffsetTimer();
        TableScanState state = scanStates.computeIfAbsent(type, t -> new TableScanState());
        if (now < state.cooldownUntil) {
            return null;
        }
        diag.startTableScan(type);

        List<GTRecipe> candidates = owner.meCachedCandidates(type);
        boolean fromMeCache = !candidates.isEmpty();
        int start = 0;
        int limit;
        List<GTRecipe> prefetched = null;
        if (!fromMeCache) {
            prefetched = prefetchScratch;
            prefetched.clear();
            for (int i = prefetchPending.size() - 1; i >= 0; i--) {
                GTRecipe held = prefetchPending.get(i);
                if (held.getType() == type) {
                    prefetched.add(held);
                    prefetchPending.remove(i);
                }
            }
            for (int p = 0; p < SCAN_BUDGET && prefetched.size() < SCAN_BUDGET; p++) {
                GTRecipe pre = owner.prefetchedCandidate();
                if (pre == null) {
                    break;
                }
                if (pre.getType() == type) {
                    prefetched.add(pre);
                } else if (owner.crossTableScan()) {
                    prefetchPending.add(pre);
                }
            }
        }
        if (prefetched != null && !prefetched.isEmpty()) {
            candidates = prefetched;
            limit = candidates.size();
            diag.setCandidates(limit);
        } else if (fromMeCache) {
            limit = candidates.size();
        } else {
            if (!owner.hasRealItemOrFluidInput() && !BatchSupport.hasWaitingMePattern(machine)) {
                diag.reject(
                    "无实际物品/流体输入（ME 样板缓存为空、样板仓里也没有样板，跳过整表扫描）｜" + BatchSupport.describeInputCaps(machine),
                    null,
                    null
                );
                state.cooldownUntil = now + idleCooldown(state);
                return null;
            }
            candidates = recipesFor(type);
            int total = candidates.size();
            if (total == 0) {
                diag.reject("候选=0（配方表为空）", null, null);
                return null;
            }
            start = state.cursor % total;
            limit = Math.min(SCAN_BUDGET, total);
        }

        for (int i = 0; i < limit; i++) {
            int idx = fromMeCache ? i : (start + i) % candidates.size();
            GTRecipe raw = candidates.get(idx);
            diag.addCandidate();
            if (GTLModularConfig.isThreadingRecipeLock() && !LockRecipeSupport.isAllowed(owner.asRecipeLogic(), raw)) {
                diag.noteScanReject(type, raw, "配方锁定：非锁定配方，跳过", null);
                continue;
            }
            if (
                !repeated && raw != null && raw.getId() != null && runningIds != null &&
                    runningIds.contains(raw.getId())
            ) {
                diag.noteScanReject(type, raw, "并行重复配方关闭：该配方已在别的线程", null);
                continue;
            }
            if (GTLModularConfig.isThreadingLedgerAlloc() && BatchLedger.canSkip(machine, raw)) {
                diag.noteScanReject(type, raw, "料池账本预判：连1份都做不了，跳过空扫", null);
                continue;
            }
            if (!RecipeRunnerHelper.matchRecipeInput(machine, raw)) {
                diag.noteScanReject(type, raw, "原料不足(含ME样板仓)", null);
                continue;
            }
            if (!owner.acceptsCandidate(raw)) {
                diag.noteScanReject(type, raw, "机器准入门槛拒绝（层级/条件/温度）", null);
                continue;
            }
            GTRecipe selected;
            if (!owner.usesStandardParallel()) {
                try {
                    selected = owner.prepareBatch(raw);
                } catch (RuntimeException e) {
                    diag.noteScanReject(type, raw, "自备折算异常：" + e, null);
                    continue;
                }
                if (selected == null) {
                    diag.noteScanReject(type, raw, "自备折算返回 null", null);
                    continue;
                }
            } else {
                GTRecipe modified = owner.modifyRecipe(raw);
                if (modified == null) {
                    diag.noteScanReject(type, raw, "配方修改器返回 null（去重/门槛拒绝）", null);
                    continue;
                }
                Pair<GTRecipe, Integer> par = GTRecipeModifiers.accurateParallel(
                    machine.self(), modified, parallelBudget, false
                );
                selected = par.getFirst();
                if (selected == null) {
                    diag.noteScanReject(type, raw, "并行计算返回 null", null);
                    continue;
                }
                if (!RecipeRunnerHelper.matchRecipeInput(machine, selected)) {
                    diag.noteScanReject(type, selected, "物品/流体不匹配(含ME样板仓)", null);
                    continue;
                }
                GTRecipe.ActionResult tickResult = selected.matchTickRecipe(machine);
                if (!tickResult.isSuccess()) {
                    diag.noteScanReject(
                        type, selected, "每tick输入不足(EU等)", BatchSupport.reasonText(tickResult)
                    );
                    continue;
                }
                GTRecipe.ActionResult conditionResult = selected.checkConditions(owner.asRecipeLogic());
                if (!conditionResult.isSuccess()) {
                    diag.noteScanReject(
                        type, selected, "配方条件不满足", BatchSupport.reasonText(conditionResult)
                    );
                    continue;
                }
            }

            if (charge != null) {
                if (!charge.check(selected)) {
                    diag.noteScanReject(type, selected, "资源预留检查失败", null);
                    continue;
                }
                if (!charge.commit()) {
                    charge.rollback();
                    diag.noteScanReject(type, selected, "资源预留提交失败（已回滚）", null);
                    continue;
                }
            }
            return acceptThread(raw, selected, fromMeCache, state, candidates, idx);
        }

        boolean fullPass;
        if (fromMeCache) {
            state.cooldownUntil = now + idleCooldown(state);
            fullPass = true;
        } else {
            int total = candidates.size();
            if (start + limit >= total) {
                state.cooldownUntil = now + idleCooldown(state);
                state.cursor = 0;
                fullPass = true;
            } else {
                state.cursor = (start + limit) % total;
                fullPass = false;
            }
        }
        if (diag.candidates() == 0) {
            diag.reject("候选=0（查表没命中：物品/流体/电路是否齐全）", null, null);
        }
        if (fullPass) {
            diag.dumpScanDetail(type);
        }
        return null;
    }

    private GTRecipe acceptThread(
        GTRecipe raw,
        GTRecipe selected,
        boolean fromMeCache,
        TableScanState state,
        List<GTRecipe> candidates,
        int idx
    ) {
        diag.reject("有配方可跑", raw, null);
        state.cooldownUntil = 0;
        state.idlePasses = 0;
        if (!fromMeCache && candidates != null && !candidates.isEmpty()) {
            state.cursor = (idx + 1) % candidates.size();
        }
        startsThisTick++;
        trait.noteThreadOpened(raw, selected);
        if (GTLModularConfig.isThreadingRecipeLock()) {
            LockRecipeSupport.remember(owner.asRecipeLogic(), raw);
        }
        return selected;
    }
}
