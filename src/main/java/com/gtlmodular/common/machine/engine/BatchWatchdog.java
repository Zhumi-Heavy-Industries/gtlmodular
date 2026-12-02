package com.gtlmodular.common.machine.engine;

import com.gregtechceu.gtceu.api.machine.feature.IRecipeLogicMachine;

final class BatchWatchdog {

    static final int STUCK_WARN_TICKS = 200;

    private int watchedThreadId = -1;
    private int watchedProgress = -1;
    private long watchedSinceTick = Long.MIN_VALUE;
    private long lastStuckWarnTick = Long.MIN_VALUE;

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
            watchedThreadId = primary.id;
            watchedProgress = primary.progress;
            watchedSinceTick = nowTick;
            return;
        }
        long stalled = nowTick - watchedSinceTick;
        if (
            stalled >= STUCK_WARN_TICKS &&
                (lastStuckWarnTick == Long.MIN_VALUE || nowTick - lastStuckWarnTick >= STUCK_WARN_TICKS)
        ) {
            lastStuckWarnTick = nowTick;
            boolean tickInputOk;
            try {
                tickInputOk = primary.recipe.matchTickRecipe(machine).isSuccess();
            } catch (Throwable t) {
                tickInputOk = false;
            }
        }
    }
}
