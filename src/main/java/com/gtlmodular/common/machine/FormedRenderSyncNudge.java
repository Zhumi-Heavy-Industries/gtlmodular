package com.gtlmodular.common.machine;

import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.machine.feature.multiblock.IMultiPart;

final class FormedRenderSyncNudge {

    static final int WINDOW_TICKS = 160;

    static final int INTERVAL = 20;

    private FormedRenderSyncNudge() {}

    static int tick(MetaMachine machine, int ticksLeft, String who) {
        if (ticksLeft <= 0 || machine.isRemote()) {
            return 0;
        }
        if (!(machine instanceof IMultiPart part)) {
            return 0;
        }
        if (part.getControllers().isEmpty()) {
            return ticksLeft - 1;
        }
        int left = ticksLeft - 1;
        if (left % INTERVAL == 0) {
            machine.getSyncStorage().markAllDirty();
            machine.scheduleRenderUpdate();
        }
        return left;
    }
}
