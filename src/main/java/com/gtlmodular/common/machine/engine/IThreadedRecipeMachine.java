package com.gtlmodular.common.machine.engine;

import com.gregtechceu.gtceu.api.machine.feature.IRecipeLogicMachine;
import com.gregtechceu.gtceu.api.machine.feature.multiblock.IMultiController;
import com.gregtechceu.gtceu.api.machine.feature.multiblock.IMultiPart;
import com.gtladd.gtladditions.config.GTLAddMachineMode;
import com.gtlmodular.common.machine.thread.IThreadHatchPart;

/**
 * 跨配方机器的<b>机器侧契约</b>：直接继承 ADD 3.3-fix15 的
 * {@link com.gtladd.gtladditions.api.machine.IThreadedRecipeMachine}（引擎只认那一个接口），
 * 本接口只补「线程仓怎么读」这一层。
 *
 * <p>同时继承 {@link com.gtladd.gtladditions.api.machine.IGTLAddMachine}：
 * 本模组的机器<b>本身没有</b> ADD 机器模式，ADD 模式页与配置页由线程仓门控提供
 * （见 {@code AddModePanelGate}）；模式数据存在配方逻辑里，随机器存档持久化。
 *
 * <p>调度全部由 ADD 自带的 {@code com.gtladd.gtladditions.engine.MultiModeRecipeLogic} 负责
 * （见 {@link AddThreadedRecipeLogic}），本模组不再自带第二套引擎。
 *
 * <p>实现方约定：实现本接口的类必须同时实现
 * {@link com.gregtechceu.gtceu.api.machine.feature.IRecipeLogicMachine} ——
 * ADD 的引擎在构造时会把 machine 强转成本接口。
 */
public interface IThreadedRecipeMachine extends com.gtladd.gtladditions.api.machine.IThreadedRecipeMachine,
        com.gtladd.gtladditions.api.machine.IGTLAddMachine {

    /** 引擎实际并发条数 = {@code effectiveThreads()}；ADD 的 /2 折半已在本层取消。 */
    @Override
    int baseThreads();

    /** 并行倍率；普通多方块 1，巨构按线圈温度 2^n。 */
    @Override
    int parallelMultiplier();

    // ============ 由本模组补上的 ADD 机器模式 ============

    /** 本机没有自带 ADD 模式：只有装了线程仓（且成形）才需要这页。 */
    @Override
    default boolean useModes() {
        return threadHatchThreads() > 0;
    }

    /** ADD 模式落在配方逻辑里（随机器存档持久化），见 {@link AddThreadedRecipeLogic#getAddMode()}。 */
    @Override
    default GTLAddMachineMode getAddMode() {
        // ★ 防递归：ownsAddMode()=true 的机器自己持有模式字段，必须自己覆写本方法；
        //   若还走下面的转发，就会「逻辑 → 机器 → 逻辑」无限递归（StackOverflowError）。
        if (ownsAddMode()) {
            return GTLAddMachineMode.EQUALLY_DIVIDED_MODE;
        }
        return this instanceof IRecipeLogicMachine logicMachine
                && logicMachine.getRecipeLogic() instanceof AddThreadedRecipeLogic logic
                ? logic.getAddMode()
                : GTLAddMachineMode.EQUALLY_DIVIDED_MODE;
    }

    @Override
    default void setAddMode(GTLAddMachineMode mode) {
        // 同上：自有模式的机器必须自己覆写，不能转发回去。
        if (ownsAddMode()) {
            return;
        }
        if (this instanceof IRecipeLogicMachine logicMachine
                && logicMachine.getRecipeLogic() instanceof AddThreadedRecipeLogic logic) {
            logic.setAddMode(mode);
        }
    }

    /** Kotlin 的 {@code var isMultipleMode} 在字节码里是抽象方法，这里补上默认实现。 */
    @Override
    default boolean isMultipleMode() {
        return getAddMode() == GTLAddMachineMode.EQUALLY_DIVIDED_MODE;
    }

    @Override
    default void setMultipleMode(boolean multiple) {
        setAddMode(multiple ? GTLAddMachineMode.EQUALLY_DIVIDED_MODE : GTLAddMachineMode.EXTREME_MODE);
    }

    @Override
    default int getLimitedDuration() {
        return this instanceof IRecipeLogicMachine logicMachine
                && logicMachine.getRecipeLogic() instanceof AddThreadedRecipeLogic logic
                ? logic.getLimitedDuration()
                : 5;
    }

    @Override
    default void setLimitedDuration(int duration) {
        if (this instanceof IRecipeLogicMachine logicMachine
                && logicMachine.getRecipeLogic() instanceof AddThreadedRecipeLogic logic) {
            logic.setLimitedDuration(duration);
        }
    }

    /** 并行数是否再乘结构里的标准并行仓（巨构按队长口径覆写成 {@code false}）。 */
    default boolean usesParallelHatch() {
        return true;
    }

    /**
     * 引擎与 Jade 共用的并行上限唯一口径：
     * {@code max(1, parallelMultiplier()) × (usesParallelHatch() ? 并行仓数 : 1)}，long 乘后钳到 int。
     */
    default int effectiveParallel() {
        long parallel = Math.max(1L, parallelMultiplier());
        if (usesParallelHatch()
                && this instanceof org.gtlcore.gtlcore.api.machine.trait.IRecipeCapabilityMachine capabilityMachine) {
            var hatch = capabilityMachine.getParallelHatch();
            if (hatch != null) {
                parallel *= Math.max(1L, hatch.getCurrentParallel());
            }
        }
        return (int) Math.min(Integer.MAX_VALUE, parallel);
    }

    /** 结构里线程仓的当前设定值之和（没装 / 未成形 ⇒ 0）。 */
    default int threadHatchThreads() {
        if (!(this instanceof IMultiController controller)) {
            return 0;
        }
        long total = 0L;
        for (IMultiPart part : controller.getParts()) {
            if (part instanceof IThreadHatchPart hatch) {
                total += Math.max(0, hatch.getThreads());
                if (total >= Integer.MAX_VALUE) {
                    return Integer.MAX_VALUE;
                }
            }
        }
        return (int) total;
    }

    /**
     * 线程数上限（天花板）。默认无上限；炼矿模块按动力模块等级覆写为 4/16/32/64/256。
     */
    default int threadCap() {
        return Integer.MAX_VALUE;
    }

    /**
     * 引擎实际使用的线程数：没装线程仓时沿用机器自身固定值；装了线程仓时<b>以仓为准</b>
     * （{@code min(threadCap(), 仓)}，不再与机器自身取 max）。
     *
     * <p>折半已在机器侧反向补偿：返回多少线程，ADD 引擎的并发槽位就是多少
     * （{@code AddThreadHatchMixin} 在并发档把上游 {@code getThread()} 抬到 2 倍，
     * 上游的 {@code / SLOT_DIVISOR} 后正好回到本值）。
     */
    default int effectiveThreads() {
        int hatch = threadHatchThreads();
        long value = hatch > 0 ? hatch : Math.max(1L, baseThreads());
        value = Math.min(value, Math.max(1L, threadCap()));
        return (int) Math.max(1L, Math.min(Integer.MAX_VALUE, value));
    }

    /** 线程仓「并行重复配方」：全部仓都允许才算允许；没装仓 ⇒ 允许（默认行为）。 */
    default boolean threadHatchRepeatedRecipes() {
        if (!(this instanceof IMultiController controller)) {
            return true;
        }
        for (IMultiPart part : controller.getParts()) {
            // 未激活的自适应线程仓（终端未绑定/未满额）不参与开关裁决，
            // 否则一个还没配置好的仓就能把整机「并行重复配方」关掉。
            if (part instanceof IThreadHatchPart hatch && hatch.isThreadHatchActive() &&
                !hatch.isRepeatedRecipes()) {
                return false;
            }
        }
        return true;
    }

    /**
     * 线程仓「独立线程」的语义：全部仓都打开才算独立；没装仓 ⇒ 独立。
     *
     * <p>开 = N 条线程各自一份完整额度；关 = 1 条线程但额度 = 每线程并行 × N（产能守恒）。
     */
    default boolean threadHatchIndependent() {
        if (!(this instanceof IMultiController controller)) {
            return true;
        }
        for (IMultiPart part : controller.getParts()) {
            // 同上：未激活的仓不参与「独立线程」裁决（否则会把整机独立线程误关）。
            if (part instanceof IThreadHatchPart hatch && hatch.isThreadHatchActive() &&
                !hatch.isIndependentThread()) {
                return false;
            }
        }
        return true;
    }

    /**
     * 引擎门控：<b>没装线程仓就不该有引擎</b>（2026-12-04 定稿）。
     *
     * <p>装了线程仓 ⇒ ADD 的引擎接管；没装 ⇒ 交回 {@link #createEngineFallbackLogic()}
     * （默认 {@code null} = gtlcore 的 {@code MultipleRecipesLogic}）。
     */
    @Override
    default boolean engineEngaged() {
        return threadHatchThreads() > 0;
    }

    /** 没装线程仓时由谁代跑；{@code null} = 交回 gtlcore 的 {@code MultipleRecipesLogic}。 */
    @Override
    default com.gregtechceu.gtceu.api.machine.trait.RecipeLogic createEngineFallbackLogic() {
        return null;
    }

    /**
     * 本模组这台机器<b>自己是否持有</b> ADD 模式字段（默认 {@code false}）。
     *
     * <p>为什么要有这个开关：ADD 的三档模式（均分 / 极限 / 并发）在本模组里落在两个位置——
     * <ul>
     *   <li><b>机器类自己存</b>（{@code @Persisted} 字段，例：熔岩模块的 {@code addModeOrdinal}）：
     *       此时机器被 {@code AddModeOwnership} 归入「本身没有 ADD 模式」一类，
     *       配置页由本模组补上，读写都该走机器的 {@code getAddMode()/setAddMode()}；</li>
     *   <li><b>配方逻辑里存</b>（{@link AddThreadedRecipeLogic} 的 {@code addMode}，
     *       随 {@code saveCustomPersistedData} 落盘）：这是 {@link #getAddMode()} 的默认口径。</li>
     * </ul>
     *
     * <p><b>为什么必须分开</b>：引擎读并发档走的是 {@code getAddMode()}。若机器自己存模式
     * 却仍走本接口的默认转发，读到的永远是逻辑里那份「默认均分」——玩家在配置页按了多少次
     * 「并发」都不会开多进度条槽位，而界面显示的模式名却是对的（两者读的不是同一份）。
     * 实现方覆写成 {@code true} 后，必须同时覆写 {@link #getAddMode()} 与 {@link #setAddMode(GTLAddMachineMode)}。
     */
    default boolean ownsAddMode() {
        return false;
    }
}
