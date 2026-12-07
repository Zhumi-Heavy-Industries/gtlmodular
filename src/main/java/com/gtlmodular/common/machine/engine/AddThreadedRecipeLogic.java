package com.gtlmodular.common.machine.engine;

import com.gregtechceu.gtceu.api.machine.feature.IRecipeLogicMachine;
import com.gtladd.gtladditions.config.GTLAddMachineMode;
import com.gtladd.gtladditions.engine.MultiModeRecipeLogic;
import net.minecraft.nbt.CompoundTag;
import org.gtlcore.gtlcore.api.machine.multiblock.ParallelMachine;
import org.jetbrains.annotations.NotNull;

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

    public GTLAddMachineMode getAddMode() {
        return addMode;
    }

    public void setAddMode(GTLAddMachineMode mode) {
        if (mode != null && mode != addMode) {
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
     * 空操作 —— 仅为兼容旧引擎的调用点（AE 推样板后「当 tick 重扫」）而保留。
     *
     * <p>ADD 引擎没有扫描冷却（每 tick 都开批，只受每 tick 开批上限限速），
     * 而 {@code resetRecipeLogic()} 会清空在跑批次，所以这里什么都不做。
     */
    public void pokeScan() {
        // 故意留空
    }

    /** 诊断文本（面板用）。 */
    public String diagnosticDetail() {
        return super.diagnosticDetail();
    }
}
