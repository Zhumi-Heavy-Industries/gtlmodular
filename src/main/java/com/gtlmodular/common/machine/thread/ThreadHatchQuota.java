package com.gtlmodular.common.machine.thread;

import com.gregtechceu.gtceu.api.machine.feature.IRecipeLogicMachine;
import com.gregtechceu.gtceu.api.machine.feature.multiblock.IMultiController;
import com.gregtechceu.gtceu.api.machine.feature.multiblock.IMultiPart;
import org.gtlcore.gtlcore.common.machine.trait.MultipleRecipesLogic;

/**
 * 「机器自身线程数」与「线程仓线程数」的统一口径。
 *
 * <ul>
 *   <li>没装线程仓 ⇒ <b>0</b>：没有本模组这套线程机制，机器按原生逻辑跑；</li>
 *   <li>装了线程仓 ⇒ {@code max(机器自身线程数, 线程仓当前值之和)}。</li>
 * </ul>
 *
 * <p>机器自身线程数：本模组 {@code IThreadedRecipeMachine} 直接取 {@code effectiveThreads()}
 * （装了仓以仓为准）；ADD 的 {@code MultipleRecipesMachine} 取它折算后的 {@code getThreads()}
 * （默认 128；并发档已按上游 {@code /2} 折算，机器侧的反向补偿在 {@code AddThreadHatchMixin}）；
 * gtlcore 的原生多配方机器取 64；其它机器没有自有基准，直接取仓值。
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
    public static int ownThreads(Object machine) {
        if (machine instanceof com.gtlmodular.common.machine.engine.IThreadedRecipeMachine threaded) {
            // 本模组的机器：界面口径就是 effectiveThreads（装了仓以仓为准、含天花板）。
            return Math.max(0, threaded.effectiveThreads());
        }
        if (machine instanceof com.gtladd.gtladditions.api.machine.MultipleRecipesMachine multiple) {
            // 并发档下 getThread() 已被 AddThreadHatchMixin 反向补偿成 2 × 实际线程，
            // 这里必须读折算后的 getThreads()，否则界面会二次翻倍。
            return Math.max(0, multiple.getThreads());
        }
        if (machine instanceof IRecipeLogicMachine logicMachine
                && logicMachine.getRecipeLogic() instanceof MultipleRecipesLogic) {
            return 64;
        }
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
