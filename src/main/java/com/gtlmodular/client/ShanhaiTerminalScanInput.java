package com.gtlmodular.client;

import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.machine.feature.multiblock.IMultiController;

import net.minecraft.client.Minecraft;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import com.gtlmodular.GTLModular;
import com.gtlmodular.common.data.GTLModularItems;
import com.gtlmodular.common.item.ShanhaiUltimateTerminalConfig;
import com.gtlmodular.network.GTLModularNetwork;
import com.gtlmodular.network.OpenEcoSubsystemPacket;
import org.lwjgl.glfw.GLFW;

@Mod.EventBusSubscriber(
    modid = GTLModular.MOD_ID,
    value = Dist.CLIENT,
    bus = Mod.EventBusSubscriber.Bus.FORGE
)
public final class ShanhaiTerminalScanInput {

    private static final PressState PRESS = new PressState();

    private ShanhaiTerminalScanInput() {}

    @SubscribeEvent
    public static void onAttack(InputEvent.InteractionKeyMappingTriggered event) {
        if (!event.isAttack()) return;
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.level == null || minecraft.screen != null) return;
        if (!minecraft.player.getMainHandItem().is(GTLModularItems.WHALE_TERMINAL.get())) return;

        boolean onController = minecraft.hitResult instanceof BlockHitResult hit &&
            hit.getType() == HitResult.Type.BLOCK &&
            MetaMachine.getMachine(minecraft.level, hit.getBlockPos()) instanceof IMultiController;

        if (!onController && ShanhaiUltimateTerminalConfig.getBoundEco(minecraft.player.getMainHandItem()) != null) {
            if (!PRESS.begin()) {
                event.setCanceled(true);
                event.setSwingHand(false);
                return;
            }
            GTLModularNetwork.CHANNEL.sendToServer(
                new OpenEcoSubsystemPacket(InteractionHand.MAIN_HAND)
            );
            event.setCanceled(true);
            event.setSwingHand(false);
            return;
        }

        if (
            !(minecraft.hitResult instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK ||
                !(MetaMachine.getMachine(minecraft.level, hit.getBlockPos()) instanceof IMultiController)
        ) return;

        if (!PRESS.begin()) {
            event.setCanceled(true);
            event.setSwingHand(false);
        }
    }

    @SubscribeEvent
    public static void onMouseButton(InputEvent.MouseButton.Post event) {
        if (
            event.getAction() == GLFW.GLFW_RELEASE &&
                Minecraft.getInstance().options.keyAttack.matchesMouse(event.getButton())
        )
            PRESS.release();
    }

    @SubscribeEvent
    public static void onKey(InputEvent.Key event) {
        if (
            event.getAction() == GLFW.GLFW_RELEASE && Minecraft.getInstance().options.keyAttack
                .matches(event.getKey(), event.getScanCode())
        ) PRESS.release();
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft minecraft = Minecraft.getInstance();
        if (
            minecraft.player == null || minecraft.screen != null || !minecraft.isWindowActive() ||
                !minecraft.options.keyAttack.isDown()
        ) PRESS.release();
    }

    static final class PressState {

        private boolean held;

        boolean begin() {
            if (held) return false;
            held = true;
            return true;
        }

        void release() {
            held = false;
        }
    }
}
