package com.gtlmodular.client;

import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.machine.feature.multiblock.IMultiController;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import com.gtlmodular.GTLModular;
import com.gtlmodular.common.data.GTLModularItems;
import com.gtlmodular.network.GTLModularNetwork;
import com.gtlmodular.network.TerminalStructureDetectPacket;

@Mod.EventBusSubscriber(
    modid = GTLModular.MOD_ID,
    value = Dist.CLIENT,
    bus = Mod.EventBusSubscriber.Bus.FORGE
)
public final class WhaleTerminalDetectInput {

    private WhaleTerminalDetectInput() {}

    @SubscribeEvent
    public static void onUseItem(InputEvent.InteractionKeyMappingTriggered event) {
        if (!event.isUseItem() || event.getHand() != InteractionHand.MAIN_HAND) return;
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.level == null || minecraft.screen != null) return;
        if (!minecraft.player.getMainHandItem().is(GTLModularItems.WHALE_TERMINAL.get())) return;
        if (!Screen.hasControlDown() || minecraft.player.isShiftKeyDown()) return;
        if (
            !(minecraft.hitResult instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK ||
                !(MetaMachine.getMachine(minecraft.level, hit.getBlockPos()) instanceof IMultiController)
        ) return;

        event.setCanceled(true);
        event.setSwingHand(false);
        GTLModularNetwork.CHANNEL.sendToServer(
            new TerminalStructureDetectPacket(hit.getBlockPos())
        );
    }
}
