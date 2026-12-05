package com.gtlmodular.common.machine.engine;

import com.gregtechceu.gtceu.api.machine.feature.IRecipeLogicMachine;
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
 *   <li>三态落地：并发档 = ADD 原生多进度条（slots = 线程数/2）；
 *       均分/极限档 = 单进度条（slots = 1）但并行额度放大到 线程数×并行倍率，产能守恒；</li>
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
    }

    /** 并发档 = 原生多进度条；均分/极限档 = 单进度条。 */
    @Override
    public int slotCount() {
        return concurrent() ? super.slotCount() : 1;
    }

    /**
     * 并行额度：并发档沿用 ADD；均分/极限档放大到 线程数×并行倍率，
     * 保持「关独立线程 = 产能守恒」的口径（GTO Wiki：「最大并行数乘以线程数」）。
     *
     * <p>int 乘法改成 long 乘再钳到 int —— 高线程数 × 线圈倍率 2^n 会溢出成负数。
     */
    @Override
    public int parallelBudget() {
        if (concurrent()) {
            return super.parallelBudget();
        }
        int threads = Math.max(1, threadedMachine.baseThreads() / IThreadedRecipeMachine.SLOT_DIVISOR);
        long merged = (long) threads * Math.max(1, threadedMachine.parallelMultiplier());
        return (int) Math.min(Integer.MAX_VALUE, Math.max(1L, merged));
    }

    /** 并发档 = 线程仓「独立线程」开。 */
    private boolean concurrent() {
        return threadedMachine.threadHatchIndependent();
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
