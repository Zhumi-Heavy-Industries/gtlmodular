package com.gtlmodular.common.machine.tentacle;

import com.gregtechceu.gtceu.api.block.ICoilType;
import com.gregtechceu.gtceu.api.machine.IMachineBlockEntity;
import com.gregtechceu.gtceu.api.machine.multiblock.CoilWorkableElectricMultiblockMachine;
import com.gregtechceu.gtceu.api.machine.trait.RecipeLogic;
import com.gtlmodular.common.machine.engine.IThreadedRecipeMachine;
import com.gtlmodular.common.machine.engine.AddThreadedRecipeLogic;
import org.gtlcore.gtlcore.api.machine.trait.IRecipeCapabilityMachine;

/**
 * 奈亚拉托提普之触（{@code gtlmodular:nyarlathoteps_tentacle}）。
 *
 * <h2>机器构成</h2>
 * <p>一台能跑「超时空组装线 / 组装线 / 电路组装线」三张表的线圈多方块：
 * 全向旋转，并行按线圈温度翻倍，能上激光仓，同时推进多条配方。
 *
 * <h2>本机口径</h2>
 * <ul>
 *   <li><b>三张表</b>：注册时按 id 现取 {@code gtceu:suprachronal_assembly_line}、
 *       {@code gtceu:assembly_line}、{@code gtceu:circuit_assembly_line}（本整合包三张都在；
 *       取不到的自动跳过并告警，见 {@link com.gtlmodular.common.data.tentacle.NyarlathotepsTentacleMachines}）。
 *       表间切换走 GTCEu 原生的 {@code getActiveRecipeType()/setActiveRecipeType(int)}。</li>
 *   <li><b>并行由并行仓决定，线圈温度再放大</b>（2026-11-27 队长口径）：
 *       没有并行仓时并行恒为 1（不再因为高温线圈显示 10.7 亿）；
 *       装了并行仓后 {@code 并行 = 并行仓数 × 2^((线圈温度-1800)/900)}，
 *       乘积钳到 int 上限 21 亿（{@link #MAX_PARALLEL}）。
 *       Jade 的「同时处理至多 N 个配方」与引擎的并行额度共用这一套口径。</li>
 *   <li><b>多条配方并发</b>：走本模组跨配方线程引擎 {@link AddThreadedRecipeLogic}；
 *       <b>2026-11-01（0.3.281）起线程数 = 结构里线程仓的线程数之和</b>，
 *       没有线程仓时 = 1，见 {@link #baseThreads()}。</li>
 *   <li><b>激光 / 光学</b>：结构里开放 {@code INPUT_LASER}（激光仓）与
 *       {@code OPTICAL_DATA_RECEPTION}（光口，恰好 1 个）。</li>
 * </ul>
 *
 * <p>线程仓接入方式：结构里的 {@code gtlmodular:thread_hatch_<tier>} 都实现
 * {@link com.gtlmodular.common.machine.thread.IThreadHatchPart}，线程数由
 * {@link IThreadedRecipeMachine#effectiveThreads()} 统一现读（装了仓以仓为准，没仓 = 1），
 * 本机不再自己扫部件。本机只允许装 1 个线程仓（结构谓词 {@code setMaxGlobalLimited(1)}）。
 */
public class NyarlathotepsTentacleMachine extends CoilWorkableElectricMultiblockMachine
        implements IThreadedRecipeMachine, org.gtlcore.gtlcore.api.machine.multiblock.ParallelMachine,
        com.gregtechceu.gtceu.api.machine.feature.IMachineLife {


    /**
     * 本机并行上限：<b>结构里并行仓的并行数 × 线圈温度倍率</b>（long 乘再钳到 int）。
     *
     * <p>★ 2026-11-27 修正（队长口径）：并行数随并行仓而变；<b>没装并行仓就是 1</b>，
     * 不再因为线圈温度高而显示 1,073,741,824（2^30 饱和值）。线圈只在真的装了并行仓时
     * 才进一步放大（见 {@link #parallelMultiplier()}）。
     * 实际并行应用仍只在 {@link AddThreadedRecipeLogic} 里乘一次，本方法只如实报同一口径
     * （与 gtlcore {@code WorkableElectricParallelHatchMultipleRecipesMachine} 同构）。
     */
    @Override
    public int getMaxParallel() {
        return effectiveParallel();
    }

    /**
     * 结构里是否真的装了标准并行仓（不是「仓的设定值 > 1」）。
     * gtlcore 的 mixin 在没有并行仓 / 未成型时返回 null。
     */
    private boolean hasParallelHatch() {
        return this instanceof IRecipeCapabilityMachine capabilityMachine
                && capabilityMachine.getParallelHatch() != null;
    }


    /**
     * 没有线程仓时的并发线程数。
     *
     * <p>2026-11-01（0.3.281）队长口径：线程数改由结构里的<b>线程仓</b>
     * （{@code gtlmodular:thread_hatch_<tier>}，UV=4 … MAX=256）给出；
     * 一颗线程仓都不装时只有这 1 条。
     */
    public static final int BASE_THREADS = 1;

    /** 并行基准温度 = 第一档线圈（白铜 1800K）。 */
    public static final int BASE_COIL_TEMPERATURE = 1800;

    /** 每高出 900K，并行 ×2（文案：「线圈温度每高出 900K，并行 x2」）。 */
    public static final int TEMPERATURE_STEP = 900;

    /** 并行封顶：int 上限 2,147,483,647（21 亿）。线圈倍率与并行仓的乘积累加后由引擎钳到 int 上限。 */
    public static final int MAX_PARALLEL = Integer.MAX_VALUE;

    /**
     * GTCEu 1.4.4 的 {@code CoilWorkableElectricMultiblockMachine} 只有
     * {@code (IMachineBlockEntity)} 一个构造器（没有 varargs 版本），
     * 所以这里必须只透传 holder，不能写 {@code super(holder, args)}。
     */
    public NyarlathotepsTentacleMachine(IMachineBlockEntity holder, Object... args) {
        super(holder);
    }

    @Override
    protected RecipeLogic createRecipeLogic(Object... args) {
        return new AddThreadedRecipeLogic(this);
    }

    /** ★ 2026-11-10：记录放置者 UUID —— 能源缓冲「从无线电网抽电」的身份。 */

    // ------------------------------------------------------------------ 线程仓

    /**
     * 没装线程仓时的固定线程数（默认 1）。装了线程仓时由引擎统一读仓
     * （{@link IThreadedRecipeMachine#effectiveThreads()}），本方法不再自己扫部件。
     */
    @Override
    public int baseThreads() {
        return BASE_THREADS;
    }

    /** 本机跨配方线程总数（界面上用）：有效线程数 = 线程仓当前值，没仓 = 1。 */
    public int totalThreads() {
        return effectiveThreads();
    }

    /**
     * 线圈并行 <b>× 结构里并行仓的并行数</b>（2026-10-31 队长口径：「让它会 × 结构内的并行仓」）。
     *
     * <p><b>本方法保持不变</b>（2026-11-01 队长口径：线程仓只改线程数，并行口径不动）。
     * 乘积由 {@code AddThreadedRecipeLogic} 用 long 乘完再钳到 {@link Integer#MAX_VALUE}（21 亿），
     * 不会乘爆成负数；实际并行数仍由 {@code accurateParallel} 按原料量算，这里只是上限。
     */
    @Override
    public boolean usesParallelHatch() {
        return true;
    }

    /**
     * 线圈温度 → 并行倍率：{@code 2^((温度-1800)/900)}，向下取整、封顶 {@link #MAX_PARALLEL}。
     *
     * <p>★ 2026-11-27：线圈倍率<b>只在装了并行仓时生效</b>。没有并行仓 ⇒ 恒返回 1，
     * 引擎（{@code ADD 引擎} / {@code ADD 引擎}）和 Jade 显示都跟着回到 1，
     * 高温线圈不再凭空给出 10 亿并行。未成形（线圈为 null）时也返回 1，不会 NPE。
     */
    @Override
    public int parallelMultiplier() {
        if (!hasParallelHatch()) {
            return 1;
        }
        ICoilType coil = getCoilType();
        int temperature = coil == null ? BASE_COIL_TEMPERATURE : coil.getCoilTemperature();
        int steps = Math.max(0, (temperature - BASE_COIL_TEMPERATURE) / TEMPERATURE_STEP);
        long parallel = 1L << Math.min(steps, 30);
        return (int) Math.min(MAX_PARALLEL, parallel);
    }

    /** 温度口径（Jade/工具提示用；未成形返回基准温度）。 */
    public int getCoilTemperature() {
        ICoilType coil = getCoilType();
        return coil == null ? BASE_COIL_TEMPERATURE : coil.getCoilTemperature();
    }
}
