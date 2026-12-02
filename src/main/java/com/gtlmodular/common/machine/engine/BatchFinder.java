package com.gtlmodular.common.machine.engine;

import com.gregtechceu.gtceu.api.machine.feature.IRecipeLogicMachine;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.GTRecipeType;
import com.gregtechceu.gtceu.common.data.GTRecipeModifiers;
import com.mojang.datafixers.util.Pair;
import com.gtlmodular.GTLModular;
import it.unimi.dsi.fastutil.objects.ObjectSet;
import net.minecraft.resources.ResourceLocation;
import org.gtlcore.gtlcore.api.recipe.RecipeRunnerHelper;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/**
 * ★ 2026-11-26：<b>跨配方找线程</b>（GTO {@code CrossRecipeTrait.lookupRecipe} 的搜索内核）。
 *
 * <p>所有线程仓/并行仓读数都来自 {@link CrossRecipeTrait}，本类不再自己遍历部件表。
 * 入口 {@link #lookupRecipe(RecipeCharge)} 既负责挑配方，也通过 {@link RecipeCharge}
 * 完成资源预留：所有只读判定通过后 {@code check}，收下时 {@code commit}，失败 {@code rollback}。
 *
 * <h2>一条合格线程要过六关</h2>
 * <ol>
 *   <li>候选来源：ME 样板仓缓存优先；没有缓存才退回整表分片轮扫；</li>
 *   <li>原配方只读输入匹配（不够就不必 copy/超频/精确并行）；</li>
 *   <li>机器准入门槛 + 配方修改器；</li>
 *   <li>额度 = {@link CrossRecipeTrait#parallelBudget()}：独立线程开 = 每线程并行，
 *       关 = 每线程并行 × 线程数（GTO「单线程大并行」，产能守恒）；</li>
 *   <li>精确并行后的输入、每 tick 输入、配方条件三重匹配；</li>
 *   <li>{@link RecipeCharge#check(GTRecipe)} → {@link RecipeCharge#commit()}。</li>
 * </ol>
 */
public final class BatchFinder {

    static final int SCAN_BUDGET = 24;
    static final int IDLE_COOLDOWN_TICKS = 10;

    /** 每 tick 最多新开几条线程：256 槽机器首轮不把一整个 tick 吃掉。 */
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

    /**
     * ★ 0.3.528：从共享队列 poll 出来但不属于本表的候选，暂存到下次轮转（避免跨表时白丢）。
     * 只在主线程单 tick 内读写，无并发问题；beginTick 时不清，跨 tick 保留。
     */
    private final List<GTRecipe> prefetchPending = new ArrayList<>();

    /**
     * ★ 0.3.531：预取候选的复用暂存。{@link #findForType} 每 tick 会被跨表轮转调用多次，
     * 原先每次都 {@code new ArrayList<>()}；这里复用同一份，函数开头 clear、返回的只是 GTRecipe 引用，
     * 不存在跨调用持有 list 的路径（不匹配的候选逐个转存 {@link #prefetchPending}）。
     */
    private final List<GTRecipe> prefetchScratch = new ArrayList<>();

    /**
     * ★ 0.3.521：整表候选的<b>全局共享缓存</b>（0.3.517 的按机器 tick 缓存再进一步）。
     *
     * <p>0.3.517 的缓存是每台机器一份、每 tick 清空：机器多时同一 tick 仍有 N 次重复展开。
     * 配方表是全局只读的，改成 {@code static} 共享后所有机器只展开一次；用
     * {@code Branch} 引用 + 两个节点表的 size 做指纹，reload/换表下一 tick 自动重建。
     * ★ 0.3.528：WeakHashMap → ConcurrentHashMap。虚拟线程预取与主线程扫描会并发读写这张表，
     * WeakHashMap 非线程安全，并发 put 会破坏内部链。配方表是注册表全局对象、生命周期随游戏，
     * 用强引用不泄漏（条目数 = 配方表种类数，通常个位数）。
     */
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

    private static final Map<GTRecipeType, CachedTable> TABLE_CACHE = new java.util.concurrent.ConcurrentHashMap<>();

    /** ★ 0.3.528：改为包可见，供虚拟线程预取队列读全局静态配方表（只读，安全）。 */
    static List<GTRecipe> recipesFor(GTRecipeType type) {
        var branch = type.getLookup().getLookup();
        int nodes = branch.getNodes().size();
        int special = branch.getSpecialNodes().size();
        CachedTable cached = TABLE_CACHE.get(type);
        if (cached != null && cached.matches(branch, nodes, special)) {
            return cached.recipes;
        }
        // compute：并发下同一张表只展开一次；返回的 recipes 是不可变 toList()，多线程读安全。
        CachedTable fresh = TABLE_CACHE.compute(type, (k, old) -> {
            if (old != null && old.matches(branch, nodes, special)) {
                return old;
            }
            List<GTRecipe> recipes = branch.getRecipes(true).filter(r -> !r.isFuel()).toList();
            return new CachedTable(branch, nodes, special, recipes);
        });
        return fresh.recipes;
    }

    public BatchFinder(IRecipeLogicMachine machine, IBatchLogicOwner owner,
                       ConcurrentRecipeEngine engine, BatchDiagnostics diag, CrossRecipeTrait trait) {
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

    /**
     * 合并模式的一条候选准入：同配方去重 → 原料匹配 → 机器门槛 → 收进 {@code accepted}。
     * ME 缓存扫描与整表扫描共用这一份，保证两条路的判定口径完全一致。
     *
     * @return 是否成功收下这条配方
     */
    private boolean tryAcceptMerged(GTRecipeType type, GTRecipe raw, boolean repeated,
                                    @Nullable ObjectSet<ResourceLocation> seenIds,
                                    List<GTRecipe> accepted) {
        // ★ 0.3.535：只收真正属于本表的配方。ME 缓存候选里混着 gtceu:dummy（假人）
        //   等别的表配方——它们能被 matchRecipeInput 判过，但合并进 raw 配方后 recipeType
        //   变成 dummy ⇒ modifyRecipe 返回 null ⇒ 合并模式不出活（日志实锤）。
        if (raw.getType() != type) {
            diag.noteScanReject(type, raw, "合并：非本表配方（假人/跨表）", null);
            return false;
        }
        // 同配方关：合并里同一种配方只收一份。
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
        // ★ 0.3.534：合并会把每条配方的输入累加。若「所有已收 + 这条」的合并体
        //   超出机器实际可用料，就必须停止再收——否则合并配方要 N 份料、机器只有 1 份，
        //   最终 matchRecipeInput(selected) 失败 ⇒ 明明料够 1 条却报「合并后输入不足」不出活。
        //   （独立线程开走 findForType 用原配方匹配，所以同一批料它能做、合并模式不能。）
        accepted.add(raw);
        // 只有一条时它的输入就是原配方输入（上面已验证匹配），不必再探测。
        if (accepted.size() == 1) {
            return true;
        }
        GTRecipe probe = RecipeMerger.merge(accepted);
        if (probe != null && !RecipeRunnerHelper.matchRecipeInput(machine, probe)) {
            accepted.remove(accepted.size() - 1);   // 回滚：这批料只够已收的那些
            diag.noteScanReject(type, raw, "合并：累积输入已超出可用料（本条不并入）", null);
            return false;
        }
        return true;
    }

    /** GTO {@code lookupRecipe(@Nullable RecipeCharge)} 的入口。 */
    @Nullable
    public GTRecipe lookupRecipe(@Nullable RecipeCharge charge) {
        if (startsThisTick >= MAX_STARTS_PER_TICK) {
            return null;
        }
        GTRecipeType current = machine.getRecipeType();
        if (current == null) {
            return null;
        }

        // 本轮只读快照：trait 已经按 tick 缓存了部件读数，这里只取一次标量。
        trait.refreshParallelStats();   // ★ 0.3.514：刷新 GTO 三个并行读数
        boolean repeated = trait.isRepeatedRecipes();

        // ★ 0.3.561 配方锁定适配（对齐 gtlcore MultipleRecipesLogic.lookupRecipeIterator）：
        //   锁定开启且已记住配方时，若这条配方已做不了（缺料/条件不满足）⇒ 整机停机等待，
        //   不转去跑别的配方——这正是玩家点「锁定配方」按钮的语义。
        if (com.gtlmodular.common.config.GTLModularConfig.isThreadingRecipeLock()) {
            GTRecipe locked = LockRecipeSupport.lockedRecipe(owner.asRecipeLogic());
            if (locked != null) {
                // 锁定配方已有线程在跑 ⇒ 不因瞬时缺料停机（见 LockRecipeSupport.stillValid 注释）。
                boolean runningNow = locked.getId() != null && trait.runningRecipeIds().contains(locked.getId());
                if (!LockRecipeSupport.stillValid(machine, owner.asRecipeLogic(), locked, runningNow)) {
                    diag.reject("配方锁定：锁定的配方当前做不了，停机等待（不改跑其它配方）", locked, null);
                    return null;
                }
            }
        }

        // ★ 0.3.524：独立线程关 ⇒ 合并模式——扫出所有能跑的配方，合成一条、单进度条。
        //   判定等级 → 合并配方 → 算超频（对用户截图口径的实现）。
        if (!trait.isIndependentThread()) {
            return lookupMerged(charge, repeated);
        }

        // ★ GTO 口径：单条线程的并行额度由 trait 一次给出（独立线程开 = 每线程并行）。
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

    /**
     * ★ 0.3.524：独立线程关的合并模式。
     *
     * <p>判定等级 → 合并配方 → 算超频：
     * 扫出所有表的可跑配方（逐条输入匹配 + 机器准入门槛），
     * 用 {@link RecipeMerger} 合成一条（输入/产物/每 tick 输入全汇总），
     * 再对合并结果走一次机器配方修改器（超频/等级折算），最后按 charge 提交。
     */
    private GTRecipe lookupMerged(@Nullable RecipeCharge charge, boolean repeated) {
        List<GTRecipe> accepted = new ArrayList<>();
        GTRecipeType[] types = machine.getRecipeTypes();
        List<GTRecipeType> scanTypes = (owner.crossTableScan() && types != null && types.length > 1)
                ? List.of(types) : List.of(machine.getRecipeType());
        ObjectSet<ResourceLocation> seenIds = repeated ? null
                : new it.unimi.dsi.fastutil.objects.ObjectOpenHashSet<>();

        for (GTRecipeType type : scanTypes) {
            if (type == null) {
                continue;
            }
            diag.startTableScan(type);

            // ★ 0.3.533 修复：合并模式必须与独立线程开路径用同一套候选能力——
            //   ① ME 样板缓存候选（料就在样板里的快路径）；
            //   ② 整表候选（缓存为空、或缓存里的配方都缺料时的兜底）；
            //   ③ 整表扫描带 cursor 轮转，避免只扫前 24 条导致后面的配方永远看不到。
            //   旧实现「缓存非空就不再看整表 + 固定扫前 24 条」是"有料也不工作"的根因。
            List<GTRecipe> meCandidates = owner.meCachedCandidates(type);
            int start = 0;
            int meLimit = Math.min(SCAN_BUDGET, meCandidates.size());
            boolean hasRealInput = owner.hasRealItemOrFluidInput()
                    || BatchSupport.hasWaitingMePattern(machine);

            // 先扫 ME 缓存里的配方（从头，量小）。
            for (int i = 0; i < meLimit; i++) {
                GTRecipe raw = meCandidates.get(i);
                if (raw == null) {
                    continue;
                }
                diag.addCandidate();
                if (tryAcceptMerged(type, raw, repeated, seenIds, accepted)) {
                    // 收下后继续，尽量把多种配方都合进来
                }
            }

            // 再扫整表：缓存为空时必须扫；缓存有料不够时也要兜底扫。
            // 没有任何实际输入也没有待推样板 ⇒ 整表扫描无意义，跳过（与独立线程路径一致）。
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
            // 推进游标：多 tick 轮转覆盖整张表（即使本轮只扫了 SCAN_BUDGET*2 条）。
            state.cursor = (start + limit) % total;
        }

        GTRecipe merged = RecipeMerger.merge(accepted);
        if (merged == null) {
            // ★ 0.3.539：把「最后一条候选被拒的原因 + 缺什么」带出来，否则日志只有一句
            //   「没有可合并的配方」，分不清是料没到、门槛拒绝还是类型不匹配。
            String why = diag.detail();
            diag.reject("合并模式：没有可合并的配方｜" + why, null, null);
            return null;
        }
        // 算超频：对合并后的整条配方走一次机器修改器。
        GTRecipe selected = owner.modifyRecipe(merged);
        // ★ 0.3.538：机器的 recipeModifier 是按「单条原始配方」写的（我们自己的超级大冰箱
        //   也是：OverclockProfiles → 免费配方时间超频 → 热容 EU → 并行仓）。合并体把多条
        //   配方的输入/时长累加后，并行仓/等级闸可能按「并行=0」返回 null ⇒ 整批不出活。
        //   口径：从后往前退掉配方，直到机器修饰器接受最大的可行子集；仍全拒才真失败。
        //   这样「能合几条合几条」，不会退回独立线程的多进度条行为。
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
            if (selected != null) {
                GTLModular.LOGGER.warn("[gtlmodular] 合并模式：机器配方修饰器拒绝 {} 条合并体，"
                                + "回退到 {} 条 @{}", tried, accepted.size(), machine.self().getPos());
            }
        }
        if (selected == null) {
            diag.reject("合并模式：合并配方修改器返回 null（含逐条回退）", null, null);
            return null;
        }
        // ★ 0.3.540：合并模式漏了引擎自己的「精确并行」这一步！
        //   独立线程开走 findForType：modifyRecipe → accurateParallel(parallelBudget)；
        //   合并模式此前只走 modifyRecipe，于是单条合并批次的 recipe.parallels 只带机器
        //   修改器给的并行，Jade 的「批处理/超频补偿 = 当前并行/并行仓原始值」直接少一半，
        //   实际产出也少一半。补上同一口 accurateParallel；独立线程关时 parallelBudget()
        //   本来就是 getParallel()×线程数，产能与开线程时守恒。
        if (owner.usesStandardParallel()) {
            Pair<GTRecipe, Integer> par = GTRecipeModifiers.accurateParallel(
                    machine.self(), selected, trait.parallelBudget(), false);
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
            diag.reject("合并模式：每tick输入不足(EU等)", null,
                    BatchSupport.reasonText(tickResult));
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
            GTLModular.LOGGER.info("[gtlmodular] 合并模式：合并 {} 条配方 → 单批次 @{}｜{}",
                    accepted.size(), machine.self().getPos(), selected.getId());
        }
        diag.reject("合并配方已就绪（" + accepted.size() + " 条）", null, null);
        trait.noteThreadOpened(merged, selected);
        return selected;
    }

    private GTRecipe findForType(GTRecipeType type, @Nullable RecipeCharge charge,
                                 boolean repeated, int parallelBudget,
                                 @Nullable ObjectSet<ResourceLocation> runningIds) {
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
        // ★ 0.3.528：优先消费虚拟线程预取的候选（只含本表的）。它们来自全局静态配方表，
        //   主线程拿到后仍走下面完整的「匹配→折算→预留→commit」链，安全边界不变。
        //   不属本表的放进 prefetchPending，等轮到那张表时用，不白丢。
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
                } else {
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
                diag.reject("无实际物品/流体输入（ME 样板缓存为空、样板仓里也没有样板，跳过整表扫描）｜"
                        + BatchSupport.describeInputCaps(machine), null, null);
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
            // ★ 0.3.561 配方锁定：锁定开启且已记住配方时，只放行那一条（跨表轮转时其它表全被过滤）。
            if (com.gtlmodular.common.config.GTLModularConfig.isThreadingRecipeLock()
                    && !LockRecipeSupport.isAllowed(owner.asRecipeLogic(), raw)) {
                diag.noteScanReject(type, raw, "配方锁定：非锁定配方，跳过", null);
                continue;
            }
            if (!repeated && raw != null && raw.getId() != null
                    && runningIds != null && runningIds.contains(raw.getId())) {
                diag.noteScanReject(type, raw, "并行重复配方关闭：该配方已在别的线程", null);
                continue;
            }
            // ★ 0.3.560 料池账本预判（借鉴 ADD，只否决不判行，零误伤）：
            //   在昂贵的 modifyRecipe/精确并行之前，先用 gtlcore 官方料池口径判断这条候选
            //   在当前料池里是否连 1 份都做不了。是则直接跳过——这类候选本来也过不了下面的
            //   matchRecipeInput，跳过不改变开批结果，只减少整表空扫开销。判不准一律放行。
            if (com.gtlmodular.common.config.GTLModularConfig.isThreadingLedgerAlloc()
                    && BatchLedger.canSkip(machine, raw)) {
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
                        machine.self(), modified, parallelBudget, false);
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
                    diag.noteScanReject(type, selected, "每tick输入不足(EU等)", BatchSupport.reasonText(tickResult));
                    continue;
                }
                GTRecipe.ActionResult conditionResult = selected.checkConditions(owner.asRecipeLogic());
                if (!conditionResult.isSuccess()) {
                    diag.noteScanReject(type, selected, "配方条件不满足", BatchSupport.reasonText(conditionResult));
                    continue;
                }
            }
            // ★ 内核清单 #1（唯一会持续吞料的生产事故）：开批链此前只查输入，
            //   输出空间从没检查——输出仓满时照样扣输入、跑完、出料失败，产物不放入 ⇒ 无限吞料。
            //   放在两条折算路径汇合后、charge 提交前：selected 才是真正要跑的配方（含 accurateParallel 结果）。
            //   gtlcore 的 matchRecipeOutput 对 ME 输出仓/覆写 isRecipeOutputAlwaysMatch 的机器短路放行，
            //   不会误判现有 ME 机器。
            if (!RecipeRunnerHelper.matchRecipeOutput(machine, selected)) {
                diag.noteScanReject(type, selected, "输出空间不足（产物放不下，拒绝开批以免吞料）", null);
                continue;
            }

            // ★ GTO RecipeCharge：只读判定全部通过后预留，提交失败立即回滚。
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

    /** 收下这条配方：清冷却、推进游标、限速计数，并记进 trait 的 lastRecipes。 */
    private GTRecipe acceptThread(GTRecipe raw, GTRecipe selected, boolean fromMeCache,
                                  TableScanState state, List<GTRecipe> candidates, int idx) {
        diag.reject("有配方可跑", raw, null);
        state.cooldownUntil = 0;
        state.idlePasses = 0;
        if (!fromMeCache && candidates != null && !candidates.isEmpty()) {
            state.cursor = (idx + 1) % candidates.size();
        }
        startsThisTick++;
        trait.noteThreadOpened(raw, selected);
        // ★ 0.3.561 配方锁定：锁定开启但还没记住配方时，把这条成功开批的原始配方记下来，
        //   后续开批只跑它（对齐 core「第一次通过的配方成为锁定配方」）。
        if (com.gtlmodular.common.config.GTLModularConfig.isThreadingRecipeLock()) {
            LockRecipeSupport.remember(owner.asRecipeLogic(), raw);
        }
        return selected;
    }
}
