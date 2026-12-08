package com.gtlmodular.common.machine.engine;

import com.gregtechceu.gtceu.api.machine.feature.IRecipeLogicMachine;
import com.gregtechceu.gtceu.api.machine.feature.multiblock.IMultiController;
import com.gregtechceu.gtceu.api.machine.feature.multiblock.IMultiPart;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.GTRecipeType;
import com.gtladd.gtladditions.config.GTLAddMachineMode;
import com.gtladd.gtladditions.engine.MultiModeRecipeLogic;
import net.minecraft.nbt.CompoundTag;
import org.gtlcore.gtlcore.api.machine.multiblock.ParallelMachine;
import org.gtlcore.gtlcore.api.machine.trait.IRecipeCapabilityMachine;
import org.gtlcore.gtlcore.api.machine.trait.MEPatternRecipeHandlePart;
import org.gtlcore.gtlcore.api.machine.trait.MEPart.IMEPatternPartMachine;
import org.jetbrains.annotations.NotNull;

import it.unimi.dsi.fastutil.objects.ObjectOpenHashSet;
import it.unimi.dsi.fastutil.objects.ObjectSet;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * ADD 3.3-fix15 自带并发引擎（{@code com.gtladd.gtladditions.engine.MultiModeRecipeLogic}）的接入薄壳。
 *
 * <p>调度本体 100% 是 ADD 的，本类只做三件事：
 * <ol>
 *   <li>构造器断言：ADD 的引擎会把 machine 强转为 {@link ParallelMachine} 与
 *       {@link com.gtladd.gtladditions.api.machine.IThreadedRecipeMachine}，提前给出清晰报错；</li>
 *   <li>三态落地：并发档 = ADD 原生多进度条（slots = 线程仓线程数，已取消 /2）；
 *       均分档 = 单进度条、并行额度 = 线程数×并行倍率（产能守恒）；
 *       极限档 = 单进度条、并行额度 = 并行倍率（不乘线程）；</li>
 *   <li>电网取电身份（放置者 UUID）的持久化 —— 供能源缓冲从无线电网扣电。</li>
 * </ol>
 *
 * <p>引擎是否接管由 {@link IThreadedRecipeMachine#engineEngaged()}（装了线程仓才接管）决定。
 */
public class AddThreadedRecipeLogic extends MultiModeRecipeLogic {

    private final IThreadedRecipeMachine threadedMachine;

    /** 电网取电身份（放置者 UUID）。 */
    private UUID gridUser;
    private static final String TAG_GRID_USER = "gtlmodular_grid_user";

    /** 本模组为「本身没有 ADD 模式」的机器补上的机器模式（默认均分）。 */
    private GTLAddMachineMode addMode = GTLAddMachineMode.EQUALLY_DIVIDED_MODE;
    private int limitedDuration = 5;
    private static final String TAG_ADD_MODE = "gtlmodular_add_mode";
    private static final String TAG_LIMITED_DURATION = "gtlmodular_limited_duration";

    public AddThreadedRecipeLogic(IRecipeLogicMachine machine) {
        super(machine);
        if (!(machine instanceof ParallelMachine)) {
            throw new IllegalArgumentException(
                    "[gtlmodular] ADD 并发引擎要求机器实现 ParallelMachine: " + machine.getClass().getName());
        }
        if (!(machine instanceof IThreadedRecipeMachine threaded)) {
            throw new IllegalArgumentException(
                    "[gtlmodular] ADD 并发引擎要求机器实现 IThreadedRecipeMachine: " + machine.getClass().getName());
        }
        this.threadedMachine = threaded;
    }

    public void setGridUser(UUID user) {
        if (user == null) {
            return;
        }
        this.gridUser = user;
        try {
            machine.self().markDirty();
        } catch (Throwable ignored) {
            // 落盘失败只影响重启后是否保留电网身份
        }
    }

    public UUID getGridUser() {
        return gridUser;
    }

    @Override
    public void saveCustomPersistedData(@NotNull CompoundTag tag, boolean forDrop) {
        super.saveCustomPersistedData(tag, forDrop);
        if (gridUser != null) {
            tag.putString(TAG_GRID_USER, gridUser.toString());
        }
        tag.putString(TAG_ADD_MODE, addMode.name());
        tag.putInt(TAG_LIMITED_DURATION, limitedDuration);
    }

    @Override
    public void loadCustomPersistedData(@NotNull CompoundTag tag) {
        super.loadCustomPersistedData(tag);
        try {
            String raw = tag.getString(TAG_GRID_USER);
            if (!raw.isEmpty()) {
                gridUser = UUID.fromString(raw);
            }
        } catch (Throwable ignored) {
            // 坏 UUID 只丢电网身份，不影响机器
        }
        try {
            String mode = tag.getString(TAG_ADD_MODE);
            if (!mode.isEmpty()) {
                addMode = GTLAddMachineMode.valueOf(mode);
            }
            if (tag.contains(TAG_LIMITED_DURATION)) {
                limitedDuration = Math.max(1, tag.getInt(TAG_LIMITED_DURATION));
            }
        } catch (Throwable ignored) {
            // 坏模式只回落到默认均分，不影响机器
        }
    }

    // ============ 由 IThreadedRecipeMachine 默认实现转发的 ADD 模式 ============

    /**
     * 当前模式 —— <b>以「谁持有模式字段」为准</b>。
     *
     * <p>机器自己持有模式（{@link IThreadedRecipeMachine#ownsAddMode()}，例：熔岩模块的
     * {@code @Persisted addModeOrdinal}）时必须读<b>机器</b>那份，否则引擎永远看到这里的默认值，
     * 并发档永远不生效；否则读本逻辑自己那份（本模组补的模式页就是写这里）。
     *
     * <p>读取过程绝不能让引擎心跳抛异常（机器字段初始化期可能短暂不可读）⇒ 兜底回默认均分。
     */
    public GTLAddMachineMode getAddMode() {
        if (threadedMachine.ownsAddMode()) {
            try {
                GTLAddMachineMode hosted = threadedMachine.getAddMode();
                if (hosted != null) {
                    return hosted;
                }
            } catch (Throwable ignored) {
                // 读不到就回落到本逻辑自己那份
            }
        }
        return addMode;
    }

    public void setAddMode(GTLAddMachineMode mode) {
        if (mode == null) {
            return;
        }
        if (threadedMachine.ownsAddMode()) {
            threadedMachine.setAddMode(mode);
            try {
                machine.self().markDirty();
            } catch (Throwable ignored) {
                // 标记失败只影响下次立即落盘
            }
            return;
        }
        if (mode != addMode) {
            addMode = mode;
            try {
                machine.self().markDirty();
            } catch (Throwable ignored) {
                // 标记失败只影响下次立即落盘
            }
        }
    }

    public int getLimitedDuration() {
        return limitedDuration;
    }

    public void setLimitedDuration(int duration) {
        int value = Math.max(1, duration);
        if (value != limitedDuration) {
            limitedDuration = value;
            try {
                machine.self().markDirty();
            } catch (Throwable ignored) {
                // 同上
            }
        }
    }

    /**
     * 并发槽位 = 线程仓实际线程数。
     *
     * <p>上游 {@code MultiModeRecipeLogic.slotCount()} 固定按
     * {@code getThread() / SLOT_DIVISOR} 折算；本模组不改写上游常量，而是在这里直接返回
     * 「已折算好的实际线程数」。机器侧的 {@code getThreads()} 由
     * {@code AddThreadHatchMixin} 反向补偿为 {@code 2 × 实际线程}，
     * 因此上游 {@code getThreads() / 2} 与这里的槽位数严格一致（Jade 不再显示折半值）。
     */
    @Override
    public int slotCount() {
        return concurrent() ? Math.max(1, getThread()) : 1;
    }

    /** ADD 引擎实际读取的线程数：与界面同一口径（min(上限, max(机器自身, 仓))）。 */
    @Override
    public int getThread() {
        return Math.max(1, threadedMachine.effectiveThreads());
    }

    /**
     * 并行额度：
     * <ul>
     *   <li>并发：沿用 ADD；</li>
     *   <li>均分（EQUALLY_DIVIDED）：线程数 × 并行倍率（产能守恒）；</li>
     *   <li>极限（EXTREME）：只用并行倍率，不乘线程；</li>
     *   <li>无 ADD 模式的旧机器：非并发档沿用「线程数 × 并行倍率」。</li>
     * </ul>
     */
    @Override
    public int parallelBudget() {
        if (concurrent()) {
            return super.parallelBudget();
        }
        int threads = getThread();
        if (getAddMode() == GTLAddMachineMode.EXTREME_MODE) {
            return (int) Math.min(Integer.MAX_VALUE, Math.max(1, threadedMachine.parallelMultiplier()));
        }
        long merged = (long) threads * Math.max(1, threadedMachine.parallelMultiplier());
        return (int) Math.min(Integer.MAX_VALUE, Math.max(1L, merged));
    }

    /** 并发档：读 ADD 机器模式（本接口已继承 {@code IGTLAddMachine}，模式落在本逻辑里）。 */
    private boolean concurrent() {
        return getAddMode().isConcurrent();
    }

    // ============ 候选来源：补上 ADD 引擎没有覆盖的那两类样板总成 ============

    /**
     * 从<b>常规样板总成</b>的配方缓存里取候选。
     *
     * <h3>为什么必须自己补</h3>
     * <p>ADD 3.3 的候选只来自两条路（{@code BatchScheduler#findForType}）：
     * <ol>
     *   <li>{@code domainCandidates(type)}—— 要求机器实现 {@code IRecipeSearchProvider}
     *       且有配方搜索上下文（ADD 自家 {@code MultipleRecipesMachine} 才有）；</li>
     *   <li>{@code meCachedCandidates(type)}—— 上游只扫<b>统合样板总成</b>
     *       （{@code MERecipePatternBufferPartMachine}，即「超级猪咪样板总成」）。</li>
     * </ol>
     *
     * <p>而本模组的主体（NAC 主机 + 11 台模块 + 另外 9 台线程机）都不是 ADD 的
     * {@code MultipleRecipesMachine}，结构里放的也是<b>普通样板总成</b>
     * （{@code me_pattern_buffer} / 本模组的「猪咪样板总成」）—— 两条路都不命中
     * ⇒ 装配了线程仓反而<b>一条配方都开不出来</b>。
     *
     * <p>旧引擎（0.3.587 及之前）的 {@code ThreadedRecipeLogic#meCachedCandidates} 正是扫这两类总成；
     * 0.3.600 换引擎时这段随文件一起被删，漏了补齐。本方法把它按同一口径搬回来。
     *
     * <p><b>三条来源</b>（与旧引擎逐条对应，都是只读）：
     * <ol>
     *   <li>控制器汇总的 {@code getMEPatternRecipeHandleParts()} 里各总成的 {@code getCachedGTRecipe()}；</li>
     *   <li>结构里每个 {@code IMEPatternPartMachine} 的 {@code getMETrait().getSlot2RecipesCache()}
     *       （逐槽缓存；猪咪总成的宽表也走这条）；</li>
     *   <li>统合样板总成按控制器配方类型展开的配方（上游已实现，由 {@code super} 提供）。</li>
     * </ol>
     *
     * <p><b>纪律</b>：只读缓存、不扫全表（那是 {@code domainCandidates} 的活），
     * 不写任何存档；任何一步抛异常都只丢该来源，不让引擎心跳挂掉。
     */
    @Override
    public List<GTRecipe> meCachedCandidates(GTRecipeType type) {
        // 同一 tick 内会为每个空槽调一次；按 tick 缓存，避免批量开线程时反复拿几千个样板槽。
        long tick = machine.self() == null ? Long.MIN_VALUE : machine.self().getOffsetTimer();
        if (tick != Long.MIN_VALUE && tick == meCandidateTick && type == meCandidateType) {
            return meCandidateCache;
        }
        List<GTRecipe> built = collectMeCandidates(type);
        if (tick != Long.MIN_VALUE) {
            meCandidateTick = tick;
            meCandidateType = type;
            meCandidateCache = built;
        }
        return built;
    }

    /** {@link #meCachedCandidates} 的每 tick 缓存（与上游 {@code TickCache} 同一口径）。 */
    private long meCandidateTick = Long.MIN_VALUE;
    private GTRecipeType meCandidateType;
    private List<GTRecipe> meCandidateCache = List.of();

    private List<GTRecipe> collectMeCandidates(GTRecipeType type) {
        ObjectSet<GTRecipe> set = new ObjectOpenHashSet<>();
        try {
            if (machine.self() instanceof IRecipeCapabilityMachine recipeMachine) {
                for (MEPatternRecipeHandlePart part : recipeMachine.getMEPatternRecipeHandleParts()) {
                    if (part == null) {
                        continue;
                    }
                    collect(set, part.getCachedGTRecipe(), type);
                }
            }
        } catch (Throwable ignored) {
            // 汇总通道读不到：保留其它来源
        }
        try {
            if (machine.self() instanceof IMultiController controller && controller.isFormed()) {
                for (IMultiPart part : controller.getParts()) {
                    if (!(part instanceof IMEPatternPartMachine me)) {
                        continue;
                    }
                    var slotCache = me.getMETrait().getSlot2RecipesCache();
                    if (slotCache == null) {
                        continue;
                    }
                    for (ObjectSet<GTRecipe> recipes : slotCache.values()) {
                        collect(set, recipes, type);
                    }
                }
            }
        } catch (Throwable ignored) {
            // 逐槽缓存读不到：保留其它来源
        }
        try {
            collect(set, super.meCachedCandidates(type), type);
        } catch (Throwable ignored) {
            // 上游展开失败不影响我们自己的两条来源
        }
        return new ArrayList<>(set);
    }

    private void collect(ObjectSet<GTRecipe> set, Iterable<GTRecipe> recipes, GTRecipeType type) {
        if (recipes == null) {
            return;
        }
        for (GTRecipe recipe : recipes) {
            if (recipe != null && !recipe.isFuel() && acceptsType(recipe, type)) {
                set.add(recipe);
            }
        }
    }

    // ============ 面板 / Jade / 状态同步的兼容读数 ============

    /** 当前在跑的批次数（显示用）。 */
    public int runningThreadCount() {
        return runningBatches();
    }

    /** 当前所有在跑批次的并行之和（显示用）。 */
    public long totalRunsAtOnce() {
        long sum = 0L;
        for (BatchView view : snapshotBatches()) {
            sum += view.parallels();
            if (sum < 0) {
                return Long.MAX_VALUE;
            }
        }
        return sum;
    }

    /** 线程上限（Jade/面板读取用）。 */
    public int threadLimit() {
        return Math.max(1, slotCount());
    }

    /**
     * 清空在跑批次，并<b>同时作废候选缓存</b>。
     *
     * <p>为什么要一起清：{@link #meCachedCandidates} 的按 tick 缓存只在不换 tick 时有效，
     * 而结构失效 / 换模式 / 重载存档都会调到这里 —— 此时样板槽集合可能已完全变了，
     * 不清就会把旧集合当成新的（表现为“推了新样板但机器还拿着老配方”）。
     */
    @Override
    public void resetRecipeLogic() {
        super.resetRecipeLogic();
        invalidateCandidateCache();
    }

    private void invalidateCandidateCache() {
        meCandidateTick = Long.MIN_VALUE;
        meCandidateType = null;
        meCandidateCache = List.of();
    }

    /**
     * 样板被推出 / 重新上传后的「当 tick 重扫」入口（AE 推样板、自动总成变更时调）。
     *
     * <p>ADD 引擎确实没有扫描冷却（每 tick 都会尝试开批），所以<b>不需要</b>像旧引擎那样
     * 去动扫指；但本类给 {@link #meCachedCandidates} 加了按 tick 缓存，
     * 而推样板往往发生在<b>同一 tick 内</b>的后续逻辑里 ⇒ 必须在这里把缓存作废，
     * 否则新推的样板要等下一 tick 才被看见（表现为“推了样板但机器发呆一秒”）。
     */
    public void pokeScan() {
        invalidateCandidateCache();
    }

    /** 诊断文本（面板用）。 */
    public String diagnosticDetail() {
        return super.diagnosticDetail();
    }
}
