package com.gtlmodular.common.machine.engine;

import com.gregtechceu.gtceu.api.capability.recipe.EURecipeCapability;
import com.gregtechceu.gtceu.api.capability.recipe.IRecipeCapabilityHolder;
import com.gregtechceu.gtceu.api.machine.feature.IRecipeLogicMachine;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.GTRecipeType;
import com.gregtechceu.gtceu.api.recipe.content.Content;
import com.gregtechceu.gtceu.api.recipe.content.ContentModifier;
import com.gregtechceu.gtceu.api.recipe.modifier.ParallelLogic;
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

    /** 开批诊断节流：同一台机器每 40 tick 最多一行，避免刷屏。 */
    private long lastOpenDiagAt;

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
     * 造一份「每 tick EUt ÷ divisor」的探针配方，仅供合并模式问 GTCEu「按料/按输出能
     * 做几份」用。EU 能力 {@code getMaxParallelRatio = maxVoltage / recipeEUt} 是单条
     * 配方电压上限；合并批的电由电网按 tick 供给（等价 N 条线程各自拉满），不该套它。
     * 把 EUt 缩 N 倍就让这道钳制相应放宽 N 倍，而料/流体/输出能力仍按原样收缩。
     *
     * <p>只深拷贝并改写 tickInputs 的 EU 项；原配方（含 EUt）绝不动，并行算完后由
     * 调用方对原配方套 {@code multiplier(p)} 还原正确的总 EUt。
     */
    private static GTRecipe euDivided(GTRecipe src, int divisor) {
        GTRecipe probe = src.copy();
        java.util.List<Content> eu = probe.tickInputs.get(EURecipeCapability.CAP);
        if (eu == null || eu.isEmpty()) {
            return probe;
        }
        java.util.List<Content> scaled = new ArrayList<>(eu.size());
        for (Content c : eu) {
            Object inner = c.content;
            if (inner instanceof Number number) {
                long divided = Math.max(1L, number.longValue() / (long) divisor);
                scaled.add(new Content(divided, c.chance, c.maxChance,
                        c.tierChanceBoost, c.slotName, c.uiName));
            } else {
                scaled.add(c);
            }
        }
        probe.tickInputs.put(EURecipeCapability.CAP, scaled);
        return probe;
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

    // ★ 0.3.545：独立线程关 ⇒ GTO「单进度条」路径（详见 lookupMerged）。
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
            return findForType(current, charge, repeated, parallelBudget, runningIds, false);
        }
        int n = types.length;
        int startIdx = lastSuccessfulTypeIdx % n;
        int candidatesSum = 0;
        List<String> perTable = new ArrayList<>(n);
        for (int i = 0; i < n; i++) {
            int idx = (startIdx + i) % n;
            diag.forgetScannedThisCall();
            GTRecipe recipe = findForType(types[idx], charge, repeated, parallelBudget, runningIds, false);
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
     * ★ 0.3.545：GTO「关独立线程」路径 —— <b>找一条配方、单进度条</b>，不再是合并派。
     *
     * <p>GTO 两开关真值表（用户 2026-11-27 截图逐字）：
     * <ul>
     *   <li>关独立线程 + <b>关同配方</b> ⇒「跟没装线程仓前一样」⇒ 一条原生配方，
     *       并行 = 并行仓（per），<b>不乘线程数</b>；</li>
     *   <li>关独立线程 + <b>开同配方</b> ⇒「所有线程都会来制作同一配方」⇒ 仍是
     *       <b>一条</b>配方、单进度条，但并行 = per × 线程数 N（N 条线程的额度全喂这一条）。</li>
     * </ul>
     * 两条都回到{@link #findForType}的「选一条配方」内核（ME 缓存 / 预取 / 整表扫描 +
     * 五关校验 + charge），差别只在并行额度与是否放宽 EU 单条电压钳制。
     *
     * <p>0.3.524~0.3.544 这里用 {@link RecipeMerger} 把<b>不同</b>配方合成一条
     * （时长 Σ、EU 摊平）——那是 gtlcore 合并派口径，不是 GTO，已撤销。
     *
     * @param repeated 同配方开关；开⇒per×N 喂一条配方，关⇒per（等同没装线程仓）
     */
    private GTRecipe lookupMerged(@Nullable RecipeCharge charge, boolean repeated) {
        int threads = Math.max(1, trait.getThread());
        // GTO：关同配方 = 原生单配方（per）；开同配方 = 所有线程做同一配方（per×N）。
        int budget = repeated ? trait.parallelBudget() : trait.getParallel();
        // 只有「per×N 喂一条配方」时才放宽 EU 单条电压钳制：N 条线程各自拉满功率，
        // 等价把 maxVoltage/recipeEUt 这道上限放大 N 倍（见 findForType 的 relaxEuClamp）。
        boolean relaxEu = repeated && threads > 1;
        GTRecipeType[] types = machine.getRecipeTypes();
        List<GTRecipeType> scanTypes = (owner.crossTableScan() && types != null && types.length > 1)
                ? List.of(types) : List.of(machine.getRecipeType());
        for (GTRecipeType type : scanTypes) {
            if (type == null) {
                continue;
            }
            // runningIds 传 null：关独立线程只有一条工作流，没有「别的线程已占用」这回事。
            GTRecipe found = findForType(type, charge, repeated, budget, null, relaxEu);
            if (found != null) {
                long now = machine.self().getOffsetTimer();
                if (now - lastMergeLogAt >= 100L) {
                    lastMergeLogAt = now;
                    GTLModular.LOGGER.info("[gtlmodular] 单进度条模式：{} → 单批次 @{}｜{}（并行上限 {}）",
                            repeated ? "全线程做同一配方" : "原生单配方",
                            machine.self().getPos(), found.getId(), budget);
                }
                diag.reject("单进度条配方已就绪（" + (repeated ? "per×N" : "per") + "）",
                        null, null);
                return found;
            }
        }
        return null;
    }

    private GTRecipe findForType(GTRecipeType type, @Nullable RecipeCharge charge,
                                 boolean repeated, int parallelBudget,
                                 @Nullable ObjectSet<ResourceLocation> runningIds,
                                 boolean relaxEuClamp) {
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
            if (!repeated && raw != null && raw.getId() != null
                    && runningIds != null && runningIds.contains(raw.getId())) {
                diag.noteScanReject(type, raw, "并行重复配方关闭：该配方已在别的线程", null);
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
                if (relaxEuClamp) {
                    // ★ 0.3.545：GTO「所有线程做同一配方」——budget=per×N 喂一条配方。
                    //   GTCEu 的 accurateParallel 用「单条配方电压上限」钳并行
                    //   (maxVoltage/recipeEUt)，会把 per×N 压回一条线程的量；而这里 N 条
                    //   线程各自拉满功率（GTO 文案「每个线程都能独立拉取机器最大功率」），
                    //   该上限应放大 N 倍。用 EUt÷N 探针问按料/按输出能做的份数，
                    //   再对原配方套 multiplier(p)，时长不变。
                    IRecipeCapabilityHolder holder = machine.self() instanceof IRecipeCapabilityHolder h
                            ? h : machine;
                    GTRecipe probe = euDivided(modified, Math.max(1, parallelBudget / Math.max(1, trait.getParallel())));
                    int byInputs = ParallelLogic.getMaxRecipeMultiplier(probe, holder, parallelBudget);
                    if (byInputs <= 0) {
                        diag.noteScanReject(type, raw, "全线程同配方：按料算并行返回 0", null);
                        continue;
                    }
                    int byOutput = ParallelLogic.limitByOutputMerging(
                            probe, holder, byInputs, machine::canVoidRecipeOutputs);
                    int p = Math.max(1, Math.min(parallelBudget, byOutput));
                    selected = modified.copy(ContentModifier.multiplier(p), false);
                    selected.parallels = p;
                } else {
                    Pair<GTRecipe, Integer> par = GTRecipeModifiers.accurateParallel(
                            machine.self(), modified, parallelBudget, false);
                    selected = par.getFirst();
                    if (selected == null) {
                        diag.noteScanReject(type, raw, "并行计算返回 null", null);
                        continue;
                    }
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
        // ★ 0.3.547：开批诊断——限流打印本次开批时引擎在用的条数 / 槽位上限 / 并行 / 模式。
        //   同一 tick 若真能连开，会看到「第1条、第2条…」连续几行；若始终第1条，
        //   说明后续 openThread 查配方时料已被前一条扣走（供料速率限制，不是开源 bug）。
        long now = machine.self().getOffsetTimer();
        if (now - lastOpenDiagAt >= 40L) {
            lastOpenDiagAt = now;
            GTLModular.LOGGER.info("[gtlmodular] 开批诊断 @{}：第{}条/上限{}｜{}｜并行={}｜{}",
                    machine.self().getPos(), engine.size() + 1, trait.slotCount(),
                    selected.getId(), selected.parallels,
                    trait.isIndependentThread() ? "独立线程" : "单进度条");
        }
        return selected;
    }
}
