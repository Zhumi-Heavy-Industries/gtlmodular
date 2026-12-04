package com.gtlmodular.common.machine.upstream_engine;

import com.gregtechceu.gtceu.api.machine.feature.IRecipeLogicMachine;
import net.minecraft.nbt.CompoundTag;
import org.gtlcore.gtlcore.api.machine.multiblock.ParallelMachine;
import org.jetbrains.annotations.NotNull;

/**
 * 上游 GTLAdditions 3.3-fix15 并发引擎的 GTLModular 接入薄壳。
 *
 * <p>逻辑本体 100% 来自上游 {@link MultiModeRecipeLogic}（MIT，见
 * {@code NOTICE_跨配方线程引擎_MIT.md}），本类只做两件事：
 * <ol>
 *   <li>构造器断言：上游会把 machine 强转为 {@link ParallelMachine} 与本包的
 *       {@link IThreadedRecipeMachine}，提前给出清晰报错；</li>
 *   <li>三态落地：并发档 = 上游原生多进度条（slots=线程数/2）；
 *       均分/极限档 = 单进度条（slots=1）但并行额度放大到 线程数×并行倍率，产能守恒。</li>
 * </ol>
 *
 * <p>★ 三态都走上游引擎（用户 2026-12-04 定稿），不改回旧引擎；引擎是否接管由
 * {@link IThreadedRecipeMachine#engineEngaged()}（装了线程仓才接管）决定。
 */
public final class UpstreamThreadedRecipeLogic extends MultiModeRecipeLogic {

    private final IThreadedRecipeMachine threadedMachine;

    /** 电网取电身份（放置者 UUID）——从旧引擎搬来，供能源缓冲从无线电网扣电。 */
    private java.util.UUID gridUser;
    private static final String TAG_GRID_USER = "gtlmodular_grid_user";

    public void setGridUser(java.util.UUID user) {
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

    public java.util.UUID getGridUser() {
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
                gridUser = java.util.UUID.fromString(raw);
            }
        } catch (Throwable ignored) {
            // 坏 UUID 只丢电网身份，不影响机器
        }
    }

    public UpstreamThreadedRecipeLogic(IRecipeLogicMachine machine) {
        super(machine);
        if (!(machine instanceof ParallelMachine)) {
            throw new IllegalArgumentException(
                    "[gtlmodular] 上游并发引擎要求机器实现 ParallelMachine: " + machine.getClass().getName());
        }
        if (!(machine instanceof IThreadedRecipeMachine threaded)) {
            throw new IllegalArgumentException(
                    "[gtlmodular] 上游并发引擎要求机器实现 IThreadedRecipeMachine: " + machine.getClass().getName());
        }
        this.threadedMachine = threaded;
    }

    /** 并发档 = 原生多进度条；均分/极限档 = 单进度条。 */
    @Override
    public int slotCount() {
        return concurrent() ? super.slotCount() : 1;
    }

    /**
     * 并行额度：并发档沿用上游；均分/极限档放大到 线程数×并行倍率，
     * 保持「关独立线程 = 产能守恒」的口径（GTO Wiki：「最大并行数乘以线程数」）。
     */
    @Override
    public int parallelBudget() {
        if (concurrent()) {
            return super.parallelBudget();
        }
        int threads = Math.max(1, threadedMachine.baseThreads() / IThreadedRecipeMachine.SLOT_DIVISOR);
        return Math.max(1, threads * threadedMachine.parallelMultiplier());
    }

    /** 并发档 = 线程仓「独立线程」开（对齐三态的 CONCURRENT）。 */
    private boolean concurrent() {
        return threadedMachine.threadHatchIndependent();
    }

    // ============ 旧引擎兼容读数（Jade / 面板 / NAC 状态同步调用，语义照搬旧引擎） ============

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

    /** 立刻清掉扫描冷却（AE 推样板/换电路后当 tick 重扫）。上游引擎的 scheduler 每 tick 都开批，无需额外叫醒。 */
    public void pokeScan() {
        resetRecipeLogic();
    }

    /** 诊断文本（面板用）。 */
    public String diagnosticDetail() {
        return super.diagnosticDetail();
    }
}
