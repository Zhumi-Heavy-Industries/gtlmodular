package com.gtlmodular.common.machine.fuel;

/**
 * @author 小爱与大肥鱼
 */
public interface IOverclockHatchPart {

    double getOverclockDurationFactor();

    default boolean isOverclockActive() {
        return true;
    }
}
