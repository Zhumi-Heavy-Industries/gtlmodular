package com.gtlmodular.common.machine.engine;

import java.util.List;

public interface IThreadBatchLogic {

    int threadLimit();

    int runningBatches();

    List<ThreadedRecipeLogic.BatchView> snapshotBatches();

    default long maxParallel() {
        return 0L;
    }

    default long availableParallel() {
        return 0L;
    }

    default long lastParallel() {
        return 0L;
    }

    default long currentRecipeParallel() {
        return 0L;
    }

    default long originParallel() {
        return 0L;
    }
}
