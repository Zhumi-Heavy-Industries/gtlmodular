package com.gtlmodular.common.machine.thread;

import com.gregtechceu.gtceu.api.machine.feature.multiblock.IMultiController;
import com.gregtechceu.gtceu.api.machine.feature.multiblock.IMultiPart;

/**
 * 「机器自身线程数」与「线程仓线程数」的统一口径。
 *
 * <ul>
 *   <li>没装线程仓 ⇒ <b>0</b>：没有本模组这套线程机制，机器按原生逻辑跑；</li>
 *   <li>装了线程仓 ⇒ {@code max(机器自身线程数, 线程仓当前值之和)}。</li>
 * </ul>
 *
 * <p>★ 0.3.660【铁律】<b>不修改 ADD 的任何东西</b>。
 * ADD 机器自己的线程数（含并发档 {@code getThread() / 2} 的折半）、Jade 上的线程读数，
 * 一律<b>原样保留</b>：我们不介入、不重算、不反向补偿。旧版本用
 * {@code AddThreadHatchMixin} 把 ADD 的 {@code getThread()} 抬成 {@code 2×} 来抵消折半，
 * 那是在改 ADD，已整条删除。
 *
 * <p>因此本类只服务<b>本模组自己的机器</b>（{@code IThreadedRecipeMachine}）；
 * 其它机器 {@link #ownThreads(Object)} 一律返回 0，也就是只看线程仓、不猜机器自身值。
 */
public final class ThreadHatchQuota {

    private ThreadHatchQuota() {
    }

    /** 结构里所有线程仓的当前设定值之和；没装 / 未成形 ⇒ 0。 */
    public static int total(Object machine) {
        if (!(machine instanceof IMultiController controller) || !controller.isFormed()) {
            return 0;
        }
        long sum = 0L;
        for (IMultiPart part : controller.getParts()) {
            if (part instanceof IThreadHatchPart hatch) {
                sum += Math.max(0, hatch.getThreads());
                if (sum >= Integer.MAX_VALUE) {
                    return Integer.MAX_VALUE;
                }
            }
        }
        return (int) sum;
    }

    /** 机器自身的线程数（不含线程仓）；没有自有基准时返回 0。 */
    /** 机器自身的线程数（不含线程仓）；本模组机器才有自有基准，其余返回 0。 */
    public static int ownThreads(Object machine) {
        if (machine instanceof com.gtlmodular.common.machine.engine.IThreadedRecipeMachine threaded) {
            // 本模组的机器：界面口径就是 effectiveThreads（装了仓以仓为准、含天花板）。
            return Math.max(0, threaded.effectiveThreads());
        }
        // ★ 0.3.660：不再读 ADD 的 MultipleRecipesMachine，也不再给 gtlcore 多配方机器猜 64。
        //   用户铁律：不修改 ADD 的任何东西。ADD 机器自己的线程数（含并发档 /2 折半）
        //   一律原样保留，我们不介入、不重算、不在界面上改数。
        return 0;
    }

    /**
     * 界面 / 引擎使用的线程数。
     *
     * @return 没装线程仓 ⇒ 0；否则 {@code max(机器自身, 线程仓)}
     */
    public static int effective(Object machine) {
        // 先看仓：没仓直接返回，避免触发 ownThreads → getThread 的链路。
        if (total(machine) <= 0) {
            return 0;
        }
        return effective(machine, ownThreads(machine));
    }

    /**
     * 已知机器自身线程数时的线程口径。
     *
     * <p>ADD 的 {@code getThread()} 被 {@code AddThreadHatchMixin} 注入后，禁止在这里再回调
     * {@link #ownThreads(Object)} —— 那会绕回 {@code getThread()} 形成无限递归。
     * 注入点必须把原始返回值传进来。
     */
    public static int effective(Object machine, int ownThreads) {
        int hatch = total(machine);
        if (hatch <= 0) {
            return 0;
        }
        long value = Math.max((long) hatch, Math.max(0, ownThreads));
        if (machine instanceof com.gtlmodular.common.machine.engine.IThreadedRecipeMachine threaded) {
            value = Math.min(value, Math.max(1L, threaded.threadCap()));
        }
        return (int) Math.min(Integer.MAX_VALUE, Math.max(1L, value));
    }
}
