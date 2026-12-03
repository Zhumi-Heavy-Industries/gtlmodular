package com.gtlmodular.common.machine.thread;

public interface IThreadHatchPart {

    int getThreads();

    default boolean isThreadHatchActive() {
        return true;
    }

    default int getMaxThreads() {
        return getThreads();
    }

    default boolean isRepeatedRecipes() {
        return true;
    }

    default boolean isIndependentThread() {
        return false;
    }
}
