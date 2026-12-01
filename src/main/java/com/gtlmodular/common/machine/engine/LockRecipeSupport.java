package com.gtlmodular.common.machine.engine;

import com.gregtechceu.gtceu.api.machine.trait.RecipeLogic;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import org.gtlcore.gtlcore.api.machine.trait.ILockRecipe;
import org.gtlcore.gtlcore.api.recipe.RecipeRunnerHelper;
import org.jetbrains.annotations.Nullable;

/**
 * ★ 2026-11-28：<b>配方锁定适配</b>（把 gtlcore {@link ILockRecipe} 接进线程引擎）。
 *
 * <h2>为什么需要</h2>
 * gtlcore 通过 Mixin 让 GTCEu 的 {@link RecipeLogic} 实现了 {@link ILockRecipe}
 * （字段 + NBT 持久化都在 Mixin 里），我们的 {@code ThreadedRecipeLogic extends RecipeLogic}
 * 因此<b>自动继承了锁定按钮和存档</b>。但引擎的开批路径 {@code BatchFinder.findForType}
 * 是独立实现的候选扫描，<b>从不读 lock</b>——玩家点「锁定配方」后引擎照常扫所有配方，锁定失效。
 *
 * <h2>对齐的语义</h2>
 * core {@code MultipleRecipesLogic.lookupRecipeIterator()}：
 * <pre>
 *   if (isLock()) {
 *     if (getLockRecipe() == null) setLockRecipe(第一条通过的配方);
 *     else if (!checkRecipe(getLockRecipe())) return emptyIterator();   // 锁定配方做不了 ⇒ 停机等
 *     return singleton(getLockRecipe());                                // 只跑这一条
 *   }
 * </pre>
 * 本类把这段语义映射成两个操作：
 * <ul>
 *   <li>{@link #lockedRecipe(RecipeLogic)}：当前引擎是否应被锁定约束，返回锁定配方（null=没锁/还没记）；</li>
 *   <li>{@link #isAllowed(RecipeLogic, GTRecipe)}：这条候选是否允许开批。</li>
 * </ul>
 *
 * <h2>零误伤</h2>
 * 未开启锁定 / 无 ILockRecipe / 任何异常 ⇒ 一律「不约束」（返回 null / true），走原逻辑。
 */
public final class LockRecipeSupport {

    private LockRecipeSupport() {
    }

    /** 把 RecipeLogic 安全转成 ILockRecipe（Mixin 注入，正常一定成功）。 */
    @Nullable
    private static ILockRecipe lockOf(@Nullable RecipeLogic logic) {
        return logic instanceof ILockRecipe l ? l : null;
    }

    /**
     * 当前是否处于「锁定且已记住配方」状态。
     *
     * @return 锁定配方（只跑这条）；null = 未锁定 / 没记住 / 判不准（不约束）
     */
    @Nullable
    public static GTRecipe lockedRecipe(@Nullable RecipeLogic logic) {
        ILockRecipe l = lockOf(logic);
        if (l == null || !l.isLock()) {
            return null;
        }
        try {
            return l.getLockRecipe();
        } catch (Throwable ignored) {
            return null;
        }
    }

    /**
     * 这条候选是否允许在锁定状态下开批。
     *
     * @param logic    引擎的 RecipeLogic（Mixin 后有 ILockRecipe）
     * @param candidate 候选<b>原配方</b>（raw，未经 modifyRecipe/accurateParallel）
     * @return true = 允许（含未锁定 / 还没记住锁定配方的情况）
     */
    public static boolean isAllowed(@Nullable RecipeLogic logic, @Nullable GTRecipe candidate) {
        ILockRecipe l = lockOf(logic);
        if (l == null || !l.isLock() || candidate == null) {
            return true;
        }
        GTRecipe locked = null;
        try {
            locked = l.getLockRecipe();
        } catch (Throwable ignored) {
            return true;
        }
        if (locked == null) {
            return true;   // 还没记住 ⇒ 这一轮先让它开，开批成功后由 remember() 记下
        }
        // 只放行锁定配方本身（按 id 判定；id 缺失时退回对象同一性）。
        return sameRecipe(locked, candidate);
    }

    /**
     * 开批成功后把这条原始配方记为锁定配方。
     * 只在「锁定开启但还没记住」时写，避免覆盖玩家/其它逻辑已设的值。
     */
    public static void remember(@Nullable RecipeLogic logic, @Nullable GTRecipe raw) {
        if (raw == null) {
            return;
        }
        ILockRecipe l = lockOf(logic);
        if (l == null || !l.isLock()) {
            return;
        }
        try {
            if (l.getLockRecipe() == null) {
                l.setLockRecipe(raw);
            }
        } catch (Throwable ignored) {
            // 记不住就算了，不影响开批
        }
    }

    /**
     * 锁定配方是否还"能做"（对齐 core 的 checkRecipe：输入匹配 + 每 tick 输入 + 条件）。
     * 用于锁定配方失效时让整机停机等待，而不是转去跑别的配方。
     */
    public static boolean stillValid(com.gregtechceu.gtceu.api.machine.feature.IRecipeLogicMachine machine,
                                     @Nullable RecipeLogic logic, @Nullable GTRecipe locked,
                                     boolean runningNow) {
        if (locked == null || machine == null) {
            return true;
        }
        // ★ 该锁定配方已有线程在跑 ⇒ 视为有效：料正被那些线程消耗，瞬时 matchRecipeInput
        //   必然判不足；此时停机等待反而会卡断正常连续生产（core 单线程无此问题，我们多线程有）。
        if (runningNow) {
            return true;
        }
        try {
            if (!RecipeRunnerHelper.matchRecipeInput(machine, locked)) {
                return false;
            }
            if (!locked.matchTickRecipe(machine).isSuccess()) {
                return false;
            }
            return locked.checkConditions(logic).isSuccess();
        } catch (Throwable ignored) {
            return true;   // 判不准 ⇒ 不否决，交回原逻辑
        }
    }

    private static boolean sameRecipe(GTRecipe a, GTRecipe b) {
        if (a == b) {
            return true;
        }
        if (a == null || b == null) {
            return false;
        }
        var idA = a.getId();
        var idB = b.getId();
        return idA != null && idA.equals(idB);
    }
}
