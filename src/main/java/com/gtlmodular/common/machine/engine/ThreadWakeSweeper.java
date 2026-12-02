package com.gtlmodular.common.machine.engine;

import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;

import com.gtlmodular.common.config.GTLModularConfig;

import java.util.Collections;
import java.util.Set;
import java.util.WeakHashMap;

public final class ThreadWakeSweeper {

    /** 所有线程引擎逻辑（弱引用；机器被回收后自动消失）。 */
    private static final Set<ThreadedRecipeLogic> REGISTERED = Collections.newSetFromMap(new WeakHashMap<>());

    private static int tickCounter;

    private ThreadWakeSweeper() {}

    /** 逻辑构造时登记（幂等）。 */
    public static void register(ThreadedRecipeLogic logic) {
        if (logic != null) {
            REGISTERED.add(logic);
        }
    }

    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        int interval = Math.max(1, GTLModularConfig.getThreadingWakeSweepTicks());
        if (++tickCounter < interval) {
            return;
        }
        tickCounter = 0;
        for (ThreadedRecipeLogic logic : REGISTERED) {
            if (logic == null) {
                continue;
            }
            try {
                if (logic.needsWake()) {
                    logic.updateTickSubscription();
                }
            } catch (Throwable t) {

            }
        }
    }

    public static void onServerStopped(ServerStoppedEvent event) {
        REGISTERED.clear();
        tickCounter = 0;
    }
}
