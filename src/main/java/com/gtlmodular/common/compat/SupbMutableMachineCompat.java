package com.gtlmodular.common.compat;

import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.machine.feature.IRecipeLogicMachine;
import com.gregtechceu.gtceu.api.machine.trait.RecipeLogic;

import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

import java.util.Map;
import java.util.WeakHashMap;

public final class SupbMutableMachineCompat {

    private static final String SUPB_PACKAGE = "com.gtlsupb.gtlsupb.";

    /** 同一条提示对同一台机器的冷却（毫秒）——避免每 tick 刷屏。 */
    private static final long NOTIFY_COOLDOWN_MS = 300_000L;

    private static final Map<Object, Long> LAST_NOTIFY = new WeakHashMap<>();

    private SupbMutableMachineCompat() {}

    /** 控制器的配方逻辑是否属于 SUPB 的可变配方引擎（= 必须从 IPatternAssemblyHatch 取配方）。 */
    public static boolean suppressesModeSwitch(IRecipeLogicMachine controller) {
        if (controller == null) {
            return false;
        }
        RecipeLogic logic;
        try {
            logic = controller.getRecipeLogic();
        } catch (RuntimeException failed) {
            return false;
        }
        if (logic == null) {
            return false;
        }
        try {
            return logic.getClass().getName().startsWith(SUPB_PACKAGE);
        } catch (Throwable failed) {
            return false;
        }
    }

    public static void notifyUnsupported(MetaMachine part, IRecipeLogicMachine controller) {
        if (part == null || part.getLevel() == null) {
            return;
        }
        long now = System.currentTimeMillis();
        Object key = part;
        Long last = LAST_NOTIFY.get(key);
        if (last != null && now - last < NOTIFY_COOLDOWN_MS) {
            return;
        }
        LAST_NOTIFY.put(key, now);
        Level level = part.getLevel();
        Component message = Component.translatable("gtlmodular.pattern_assembly.supb_no_hatch");
        try {
            for (Player player : level.players()) {
                if (
                    player.distanceToSqr(
                        part.getPos().getX() + 0.5,
                        part.getPos().getY() + 0.5,
                        part.getPos().getZ() + 0.5
                    ) <= 256.0
                ) {
                    player.displayClientMessage(message, false);
                }
            }
        } catch (RuntimeException ignored) {}
    }
}
