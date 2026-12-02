package com.gtlmodular.common.machine.fuel;

import com.gregtechceu.gtceu.api.recipe.OverclockingLogic;
import com.gregtechceu.gtceu.api.recipe.logic.OCParams;
import com.gregtechceu.gtceu.api.recipe.logic.OCResult;

import org.jetbrains.annotations.NotNull;

/**
 * @author 小爱与大肥鱼
 */
public final class SpeedEnergyOverclock {

    private SpeedEnergyOverclock() {}

    public static OverclockingLogic of(int speed, double energyFactor) {
        if (speed < 1) {
            throw new IllegalArgumentException("speed 必须 >= 1，收到 " + speed);
        }
        if (!(energyFactor > 0.0) || Double.isNaN(energyFactor) || Double.isInfinite(energyFactor)) {
            throw new IllegalArgumentException("energyFactor 必须是正有限数，收到 " + energyFactor);
        }
        final double durationFactor = 1.0 / speed;
        final double eutFactor = energyFactor * speed;
        return new OverclockingLogic(
            (params, result, maxVoltage) -> runOverclock(params, result, maxVoltage, durationFactor, eutFactor)
        );
    }

    public static void runOverclock(
        @NotNull OCParams params,
        @NotNull OCResult result,
        long maxVoltage,
        double durationFactor,
        double eutFactor
    ) {
        double eut = params.getEut();
        double duration = params.getDuration();
        int remaining = params.getOcAmount();
        int ocLevel = 0;

        while (remaining-- > 0) {
            double nextEut = eut * eutFactor;
            if (nextEut > (double) maxVoltage) {
                break;
            }
            double nextDuration = duration * durationFactor;
            if (nextDuration < 1.0) {
                break;
            }
            eut = nextEut;
            duration = nextDuration;
            ocLevel++;
        }

        result.init((long) eut, (int) duration, ocLevel);
    }
}
