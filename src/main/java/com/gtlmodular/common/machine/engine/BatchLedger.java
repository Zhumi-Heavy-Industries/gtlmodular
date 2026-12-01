package com.gtlmodular.common.machine.engine;

import com.gregtechceu.gtceu.api.capability.recipe.FluidRecipeCapability;
import com.gregtechceu.gtceu.api.capability.recipe.IRecipeCapabilityHolder;
import com.gregtechceu.gtceu.api.capability.recipe.ItemRecipeCapability;
import com.gregtechceu.gtceu.api.machine.feature.IRecipeLogicMachine;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import org.gtlcore.gtlcore.api.recipe.IParallelLogic;

/**
 * ★ 2026-11-28：<b>轻量料池账本</b>（借鉴 ADD 3.3-fix14 {@code RecipeSearchContext} 的核心思想）。
 *
 * <h2>它解决什么</h2>
 * ADD 的料池账簿让「多条配方抢同一批料」时先到者不吃光后到者。我们引擎的 commit 是
 * <b>原子即时扣料</b>——下一条 openThread 天然看到扣减后的料，已等价于 ADD 的
 * {@code deduct() 原地更新账本}，所以<b>不重复实现扣减追踪</b>。
 *
 * <p>我们真正缺、且本类提供的是 ADD 账本的<b>料池视角预判</b>：在昂贵的
 * {@code modifyRecipe → accurateParallel → matchRecipeInput} 之前，先用 gtlcore 官方
 * {@link IParallelLogic} 的料池口径（读 ME 样板仓 content）判断这条配方在当前料池里
 * 连 1 份都做不了，就直接跳过——避免日志里那种「扫 251 条候选、每条都走到
 * matchRecipeInput 才因原料不足被拒」的空扫。
 *
 * <h2>零误伤保证</h2>
 * 本类<b>只做否决、不做放行</b>：
 * <ul>
 *   <li>{@link #canSkip(IRecipeLogicMachine, GTRecipe)} 返回 true 仅在料池原语
 *       {@link IParallelLogic#getMaxParallel} 判 0 份时；这类候选本来也过不了
 *       {@code matchRecipeInput}，跳过不改变开批结果；</li>
 *   <li>任何异常 / 判不准一律返回 false（走原逻辑），绝不多跳过一条；</li>
 *   <li>只对<b>真正吃输入的配方</b>预判：无 item/fluid 输入的（纯电、催化剂型）
 *       返回 false，交给原逻辑，避免「催化剂不算料」的误判。</li>
 * </ul>
 *
 * <h2>与非 ME 仓的兼容</h2>
 * gtlcore {@code getMaxParallel} 同时覆盖 ME handle part 与本地 RecipeHandlePart
 * （见其源码 getInputItemParallel / getInputFluidParallel）。所以本预判对
 * 「输入仓放料」和「ME 样板推料」两种供料方式都成立，不会误伤普通本地仓机器。
 *
 * <h2>作用域</h2>
 * 无状态工具类，一次调用即一次料池快照（由 gtlcore 内部读 handle part）；
 * 生命周期与单次候选判定一致，天然无 ADD 那种跨 tick 缓存陈旧问题。
 */
public final class BatchLedger {

    private BatchLedger() {
    }

    /**
     * 料池预判上限：向 {@link IParallelLogic} 请求这个份数，让它返回「料池最多能做几份」。
     * 只关心是否为 0，用足够大的上限即可；用 Integer.MAX_VALUE 避免误把大并行配方判成可做。
     */
    private static final long PROBE_LIMIT = Integer.MAX_VALUE;

    /**
     * 这条配方在当前料池里是否连 1 份都做不了（可否安全跳过）。
     *
     * @return true = 料池明确做不了 1 份，可跳过；false = 判不准或可做，走原逻辑
     */
    public static boolean canSkip(IRecipeLogicMachine machine, GTRecipe recipe) {
        if (machine == null || recipe == null || recipe.inputs == null || recipe.inputs.isEmpty()) {
            return false;
        }
        IRecipeCapabilityHolder holder = machine.self() instanceof IRecipeCapabilityHolder h ? h : machine;
        try {
            // 只看 item/fluid 输入：其它能力（EU、温度等）由原逻辑的 matchTickRecipe/条件检查负责。
            boolean hasConsumableInput = recipe.inputs.keySet().stream().anyMatch(cap ->
                    cap == ItemRecipeCapability.CAP || cap == FluidRecipeCapability.CAP);
            if (!hasConsumableInput) {
                return false;
            }
            // gtlcore 官方料池口径：从 ME/本地 handle part 读 content，算最大可行份数。
            long pool = IParallelLogic.getMaxParallel(holder, recipe, PROBE_LIMIT);
            return pool <= 0L;
        } catch (Throwable ignored) {
            // 判不准就放行，绝不误伤。
            return false;
        }
    }
}
