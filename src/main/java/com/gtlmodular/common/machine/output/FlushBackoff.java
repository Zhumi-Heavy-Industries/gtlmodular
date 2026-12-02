package com.gtlmodular.common.machine.output;

public final class FlushBackoff {

    private static final int MAX_SHIFT = 6;

    private int attempt;
    private long readyAt;

    public boolean shouldAttempt(long gameTime) {
        return gameTime >= readyAt;
    }

    public void onSuccess() {
        attempt = 0;
        readyAt = 0;
    }

    public void onFailure(long gameTime) {
        long delay = 1L << Math.min(attempt, MAX_SHIFT);
        readyAt = gameTime + delay;
        if (attempt <= MAX_SHIFT) {
            attempt++;
        }
    }

    public int attempt() {
        return attempt;
    }
}
