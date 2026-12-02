package com.gtlmodular.common.data.stellar;

import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.server.ServerStartedEvent;

public final class StellarForgeRecipes {

    private StellarForgeRecipes() {}

    public static void register() {
        MinecraftForge.EVENT_BUS.addListener(StellarForgeRecipes::onServerStarted);
    }

    private static void onServerStarted(ServerStartedEvent event) {}
}
