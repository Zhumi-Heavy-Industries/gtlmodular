package com.gtlmodular.common.machine.engine;

import com.gregtechceu.gtceu.api.machine.feature.IRecipeLogicMachine;
import com.gtlmodular.GTLModular;

/**
 * 通用独立线程引擎 · <b>停滞看门狗</b>。
 *
 * <p>玩家报「部件组装机第一次下单会卡、调一个电路就不卡」：换模式/换电路会
 * {@code resetRecipeLogic()} 把批次清掉，于是机器恢复；但旧日志里看不出批次是卡在
 * 「每 tick 输入不足」还是「输出/别的」。本类只做一件事：引擎里还有批次、却连续
 * {@link #STUCK_WARN_TICKS} tick 一点进度都没有 ⇒ 打一行 WARN，把第 0 条批次的
 * 配方/进度/每 tick 输入是否够都写出来，下一次复现直接定位。
 *
 * <p><b>只读</b>：不改批次、不碰库存、不参与调度；日志限频（同一条机器每
 * {@link #STUCK_WARN_TICKS} tick 最多一行）。
 */
final class BatchWatchdog {

    /** 批次停滞多久（tick）打一次 WARN；同一条机器最多每 200 tick 一行。 */
    static final int STUCK_WARN_TICKS = 200;

    /**
     * ★ 0.3.542：按「线程唯一 id + 该线程进度」计时，不再看全局进度总和。
     *
     * <p>旧实现的 lastProgressSum 在批次完成/换新批后回到 0，但 lastProgressSumTick
     * 只在「总和变化」时刷新。短批次（1t/31t）连续完成时，日志里的第 0 条已经是
     * 新批次的 progress 0，却仍然拿着几十上百 tick 前的旧时间戳 ⇒ 打出
     * 「已 N tick 没进度、进度 0/31、每tick输入=够」的误报；实测这些批次都在
     * ~1.5 秒内正常完成（11:23:08 WARN → 11:23:09 完成）。
     *
     * <p>{@link Thread#id} 是进程内唯一槽位号：换批/换配方必然变化；同批推进
     * progress 也会变化。两者任一变化都重置计时，只有同一批次进度纹丝不动
     * 超过 {@link #STUCK_WARN_TICKS} 才是真停滞。
     */
    private int watchedThreadId = -1;
    private int watchedProgress = -1;
    private long watchedSinceTick = Long.MIN_VALUE;
    private long lastStuckWarnTick = Long.MIN_VALUE;

    /**
     * 每个 server tick（引擎推进之后）调一次。
     *
     * <p>调用点必须与旧实现一致：在 {@link ConcurrentRecipeEngine#tick} 之后、展示回写之前。
     */
    void tick(ConcurrentRecipeEngine engine, IRecipeLogicMachine machine) {
        long nowTick = machine.self().getOffsetTimer();
        if (engine.size() == 0) {
            watchedThreadId = -1;
            watchedProgress = -1;
            watchedSinceTick = Long.MIN_VALUE;
            return;
        }
        Thread primary = engine.get(0);
        if (primary.id != watchedThreadId || primary.progress != watchedProgress) {
            // 换批次 / 批次推进：重新计时，绝不把上一批的等待时间算到这一批头上
            watchedThreadId = primary.id;
            watchedProgress = primary.progress;
            watchedSinceTick = nowTick;
            return;
        }
        long stalled = nowTick - watchedSinceTick;
        if (stalled >= STUCK_WARN_TICKS
                && (lastStuckWarnTick == Long.MIN_VALUE || nowTick - lastStuckWarnTick >= STUCK_WARN_TICKS)) {
            lastStuckWarnTick = nowTick;
            boolean tickInputOk;
            try {
                tickInputOk = primary.recipe.matchTickRecipe(machine).isSuccess();
            } catch (Throwable t) {
                tickInputOk = false;
            }
            GTLModular.LOGGER.warn("[gtlmodular] 线程引擎批次停滞 @{}：{} 条批次；"
                            + "第0条 {} 进度 {}/{} 已 {} tick 未推进，每tick输入={}。"
                            + "（换模式/换电路会 resetRecipeLogic 清空批次，已扣料不退）",
                    machine.self().getPos(), engine.size(),
                    primary.recipe.getId(), primary.progress, primary.duration, stalled,
                    tickInputOk ? "够" : "不足");
        }
    }
}
