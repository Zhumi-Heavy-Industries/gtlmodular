package com.gtlmodular.client.gui.terminal.print;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import com.gtlmodular.GTLModular;

@Mod.EventBusSubscriber(
    modid = GTLModular.MOD_ID,
    value = Dist.CLIENT,
    bus = Mod.EventBusSubscriber.Bus.FORGE
)
public final class TerminalPreviewHook {

    private static int ticks;
    private static boolean opened;

    private TerminalPreviewHook() {}

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        if (!Boolean.getBoolean("gtlmodular.terminal.preview")) return;
        Minecraft mc = Minecraft.getInstance();
        boolean ready = mc.player != null && mc.level != null;
        boolean title = mc.screen instanceof TitleScreen;
        if (!ready && !title) {
            ticks = 0;
            opened = false;
            return;
        }
        if (opened) return;
        if (++ticks < 60) return;
        opened = true;
        String page = System.getProperty("gtlmodular.terminal.page", "specimen");
        if ("specimen".equals(page)) {
            mc.setScreen(new TerminalSpecimenScreen());
        } else {
            mc.setScreen(new TerminalScreen(null, true));
        }
    }
}
