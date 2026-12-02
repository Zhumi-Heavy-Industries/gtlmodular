package com.gtlmodular.common.item;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import com.gtlmodular.common.data.GTLModularItems;

public final class RemoteTerminalGuard {

    private RemoteTerminalGuard() {}

    public static boolean hasTerminal(Player player) {
        if (player == null) return false;
        if (GTLModularItems.WHALE_TERMINAL == null) return false;
        if (player.getMainHandItem().is(GTLModularItems.WHALE_TERMINAL.get())) return true;
        if (player.getOffhandItem().is(GTLModularItems.WHALE_TERMINAL.get())) return true;
        for (ItemStack stack : player.getInventory().items) {
            if (stack.is(GTLModularItems.WHALE_TERMINAL.get())) return true;
        }
        return false;
    }
}
