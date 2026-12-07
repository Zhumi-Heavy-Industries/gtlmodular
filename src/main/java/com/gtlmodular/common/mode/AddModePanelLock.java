package com.gtlmodular.common.mode;

import com.gregtechceu.gtceu.api.machine.feature.multiblock.IMultiController;
import com.gtlmodular.common.machine.thread.ThreadHatchQuota;

/**
 * 「ADD 模式页锁没锁」的唯一判定。
 *
 * <p>只有<b>本身没有 ADD 模式</b>的机器（{@link AddModeOwnership#gated(Object)}）才可能被锁：
 * 没装线程仓、或结构未成形时锁定；装仓并成形后自动解锁。页签始终占位，不摘除。
 */
public final class AddModePanelLock {

    private AddModePanelLock() {
    }

    public static boolean locked(Object machine) {
        if (!AddModeOwnership.gated(machine)) {
            return false;
        }
        boolean formed = machine instanceof IMultiController controller && controller.isFormed();
        return !(formed && ThreadHatchQuota.total(machine) > 0);
    }
}
