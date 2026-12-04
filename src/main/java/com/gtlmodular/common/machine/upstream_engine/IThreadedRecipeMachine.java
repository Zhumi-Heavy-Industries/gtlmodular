package com.gtlmodular.common.machine.upstream_engine;

/**
 * 上游 ADD 3.3-fix15 的机器侧引擎契约，GTLModular 适配版。
 *
 * <p>让本接口继承我们自己的 {@link com.gtlmodular.common.machine.engine.IThreadedRecipeMachine}，
 * 这样我们的机器类<b>无需改 implements</b>，就能被上游 {@code MultiModeRecipeLogic}
 * 通过 {@code (IThreadedRecipeMachine) machine} 强转接住。
 *
 * <p>三态语义：上游的 {@link #engineEngaged()}（并发模式）由我们的线程仓
 * 「独立线程」开关驱动 —— 开 = 并发档（上游引擎接管）；关 = 均分/极限档
 * （交回 gtlcore 的 {@code MultipleRecipesLogic} 或我们的 fallback）。
 */
public interface IThreadedRecipeMachine
        extends com.gtlmodular.common.machine.engine.IThreadedRecipeMachine {

    // 引擎实际并发条数 = baseThreads() / SLOT_DIVISOR，小于 1 按 1 算
    int SLOT_DIVISOR = 2;

    // baseThreads() / parallelMultiplier() 来自父接口（我们机器已实现）

    /**
     * 引擎门控：★ 2026-12-04 用户定稿 —— <b>没装线程仓就不该有引擎</b>。
     * 所有机器统一按「结构里有线程仓」判定，不再区分「按引擎设计」与「GTO 移植机」。
     *
     * <p>装了线程仓 ⇒ 上游 {@link MultiModeRecipeLogic} 接管；没装 ⇒ 交回
     * {@link #createEngineFallbackLogic()}（默认 null = gtlcore 的 MultipleRecipesLogic）。
     */
    default boolean engineEngaged() {
        return threadHatchThreads() > 0;
    }

    // createEngineFallbackLogic() 直接继承父接口的默认实现（返回 null = 交回 gtlcore
    // 的 MultipleRecipesLogic），无需重写。
}
