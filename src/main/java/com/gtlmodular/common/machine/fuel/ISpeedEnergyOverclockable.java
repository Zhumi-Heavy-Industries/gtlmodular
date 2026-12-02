package com.gtlmodular.common.machine.fuel;

import com.gregtechceu.gtceu.api.recipe.OverclockingLogic;

import org.jetbrains.annotations.NotNull;

/**
 * @author 小爱与大肥鱼
 */
public interface ISpeedEnergyOverclockable {

    @NotNull
    default OverclockingLogic overclockLogic() {
        return OverclockProfiles.DEFAULT_LOGIC;
    }
}
