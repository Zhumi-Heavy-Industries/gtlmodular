package com.gtlmodular.common.machine.hpfc;

import com.gregtechceu.gtceu.api.block.ICoilType;
import com.gregtechceu.gtceu.api.machine.IMachineBlockEntity;
import com.gregtechceu.gtceu.api.machine.multiblock.CoilWorkableElectricMultiblockMachine;
import com.gregtechceu.gtceu.api.machine.trait.RecipeLogic;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gtlmodular.common.machine.engine.IThreadedRecipeMachine;
import com.gtlmodular.common.machine.engine.AddThreadedRecipeLogic;

/**
 * 高维等离子聚变核心（{@code gtlmodular:hyperdimensional_plasma_fusion_core}）的机器类。
 *
 * <h2>本类只补两件 0.3.309 首版没有的能力</h2>
 * <ol>
 *   <li><b>线程仓（多线程配方并行）</b>：结构 B 位接受本模组的
 *       {@code gtlmodular:thread_hatch_<tier>}（UV=4 … MAX=256 线程，界面里 1~上限可调）。
 *       线程数由 {@link #effectiveThreads()} 统一从部件现读（没有线程仓时 = 1），交给
 *       {@link AddThreadedRecipeLogic} ⇒ <b>一台机器同时推进 N 条配方</b>，
 *       每条配方各有各的 progress / duration。线程仓与激光仓的自动能力、线圈跨配方
 *       多方块是同一语义（本包没有现成的 {@code THREAD_HATCH} 枚举，故用同名自定义
 *       PartAbility，见 {@code ThreadHatchMachines}）。</li>
 *   <li><b>线圈温度闸门口径调整（2026-11-02 队长口径）</b>：<b>不再</b>要求恒星热能熔炼必须
 *       用超级热熔线圈（32000K）—— 超维度熔炼 / 恒星热能熔炼<b>两张表统一按</b>
 *       {@code ebf_temp ≤ 线圈温度} 判定，<b>任何加热线圈都能跑两张表</b>
 *       （恒星表配方若不带 {@code ebf_temp}，即任何线圈都可执行）。结构 P 位的线圈判定
 *       （{@code Predicates.heatingCoils()}）<b>保持不变</b>。</li>
 * </ol>
 *
 * <h2>线程数从哪来</h2>
 * <p>结构里最多 1 个线程仓（{@code setMaxGlobalLimited(1)}），单仓线程数 =
 * 玩家在仓界面里设的当前值（{@code 1 << (tier - LuV)} 上限）。
 * 这里仍按「求和」写，结构谓词以后即使放开数量也自然成立；未成形时 {@code getParts()} 为空
 * ⇒ 返回 1，不会 NPE。
 *
 * <h2>并行怎么算</h2>
 * <p>本机<b>不</b>注册 {@code GTRecipeModifiers.PARALLEL_HATCH} 配方修改器（会与引擎重复相乘）：
 * 并行由 {@link AddThreadedRecipeLogic} 统一算 —— 每条批次并行数 =
 * {@code max(1, parallelMultiplier()) × max(1, 并行仓并行数)}。本类
 * {@link #parallelMultiplier()} 返回 1（本机并行只看并行仓），{@link #usesParallelHatch()} 返回 true。
 */
public class HyperdimensionalPlasmaFusionCoreMachine extends CoilWorkableElectricMultiblockMachine
        implements IThreadedRecipeMachine, org.gtlcore.gtlcore.api.machine.multiblock.ParallelMachine,
        com.gregtechceu.gtceu.api.machine.feature.IMachineLife {


    /**
     * 本机并行上限：<b>{@link #parallelMultiplier()} × 结构里并行仓的并行数</b>。
     *
     * <p>★ 2026-11-08 修正：原来这里恒返回 1，导致
     * <ul>
     *   <li>gtladditions 的「同时处理至多 N 个配方」Jade 行读到 1（实际引擎按并行仓在跑几千并行）；</li>
     *   <li>gtlcore {@code BatchProcessing} 的「常规并行上限」被压成 1 ⇒ 开批处理时
     *       {@code realParallels > 1} 恒成立，被误判成「自定义亚 tick 并行」。</li>
     * </ul>
     * 并行的<b>实际应用</b>仍在 {@link AddThreadedRecipeLogic}（{@code ADD 引擎} 里乘一次），
     * 本方法只是把同一个口径如实报出去（与 gtlcore 的
     * {@code WorkableElectricParallelHatchMultipleRecipesMachine#getMaxParallel()} =
     * {@code getHatchParallel(this)} 完全同构）。
     */
    @Override
    public int getMaxParallel() {
        return effectiveParallel();
    }


    /** 没有线程仓时的并发线程数（单线程）。 */
    public static final int BASE_THREADS = 1;

    /** 超级热熔线圈（uruium）在本机里的等效炉温 —— 与上版口径一致。 */
    public static final int URUIUM_TEMPERATURE = 32000;

    /** kubejs 超级热熔线圈的原始炉温（GTCEu CoilType 上写的 273K）。 */
    private static final int URUIUM_RAW_TEMPERATURE = 273;

    /**
     * GTCEu 1.4.4 的 {@code CoilWorkableElectricMultiblockMachine} 只有
     * {@code (IMachineBlockEntity)} 一个构造器，所以这里必须只透传 holder。
     */
    public HyperdimensionalPlasmaFusionCoreMachine(IMachineBlockEntity holder, Object... args) {
        super(holder);
    }

    /** 换成跨配方线程引擎（多配方并发）。 */
    @Override
    protected RecipeLogic createRecipeLogic(Object... args) {
        return new AddThreadedRecipeLogic(this);
    }

    /** ★ 2026-11-10：记录放置者 UUID —— 能源缓冲「从无线电网抽电」的身份。 */

    // ------------------------------------------------------------------ 线程仓

    /**
     * 没装线程仓时的固定线程数（1）。装了线程仓时由引擎统一读仓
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

    /** 并行倍率：本机只看并行仓，故恒 1。 */
    @Override
    public int parallelMultiplier() {
        return 1;
    }

    /**
     * 并行数再乘结构里的标准并行仓。
     *
     * <p>注意：本机注册时<b>没有</b>挂 {@code GTRecipeModifiers.PARALLEL_HATCH}，
     * 并行只由引擎在这里乘一次，避免「修改器 × 引擎」重复放大。
     */
    @Override
    public boolean usesParallelHatch() {
        return true;
    }

    // ------------------------------------------------------------------ 线圈温度 / 两张表闸门

    /**
     * 线圈温度：超级热熔线圈 273K → 32000K（与既有口径同值），其余线圈取原值。
     * 未成形（线圈为 null）返回 0。
     */
    public int coilTemperature() {
        ICoilType coil = getCoilType();
        if (coil == null) {
            return 0;
        }
        int temperature = coil.getCoilTemperature();
        return temperature == URUIUM_RAW_TEMPERATURE ? URUIUM_TEMPERATURE : temperature;
    }

    /**
     * ★ 2026-11-02 队长口径：<b>两张配方表统一按 {@code ebf_temp ≤ 线圈温度} 判定</b>，
     * 恒星热能熔炼不再限定 32000K 的超级热熔线圈。
     *
     * <p>不在这里调 {@code interruptRecipe()}：本机走线程引擎，可能有别的批次正在跑，
     * {@code interruptRecipe()} 会对 {@code lastRecipe} 触发 {@code postWorking}，
     * 把别人的批次误收尾。返回 {@code false} 即让引擎跳过这条候选（并记诊断行）。
     */
    @Override
    public boolean beforeWorking(GTRecipe recipe) {
        if (recipe.data.getInt("ebf_temp") > coilTemperature()) {
            return false;
        }
        return super.beforeWorking(recipe);
    }
}
