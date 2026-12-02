package com.gtlmodular.common.event;

import com.gregtechceu.gtceu.api.blockentity.MetaMachineBlockEntity;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.common.data.GTItems;

import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import com.gtlmodular.GTLModular;
import com.gtlmodular.common.machine.nanochip.NanochipPortPartMachine;

@Mod.EventBusSubscriber(modid = GTLModular.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class NanochipPortFlashHandler {

    private NanochipPortFlashHandler() {}

    @SubscribeEvent
    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        Level level = event.getLevel();
        if (level.isClientSide) {
            return;
        }
        Player player = event.getEntity();
        if (player == null || !player.isShiftKeyDown()) {
            return;
        }
        ItemStack stack = event.getItemStack();
        if (!stack.is(GTItems.TOOL_DATA_STICK.get())) {
            return;
        }
        if (!(level.getBlockEntity(event.getPos()) instanceof MetaMachineBlockEntity be)) {
            return;
        }
        MetaMachine machine = be.getMetaMachine();
        if (!(machine instanceof NanochipPortPartMachine port)) {
            return;
        }
        stack.getOrCreateTag().putInt(NanochipPortPartMachine.STICK_FREQUENCY, port.frequency());
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        player.displayClientMessage(
            Component.literal("[NAC 总成] 已复制频道 → " + port.frequency()), true
        );
    }
}
