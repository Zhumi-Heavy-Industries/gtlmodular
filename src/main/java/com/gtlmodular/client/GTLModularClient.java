package com.gtlmodular.client;

import net.minecraftforge.client.ConfigScreenHandler;
import net.minecraftforge.fml.ModLoadingContext;

import com.gtlmodular.client.config.GTLModularConfigScreen;
import com.gtlmodular.client.renderer.nyarlathotep.BlackSunClient;
import com.gtlmodular.client.renderer.stellar.StellarForgeFxClient;

public final class GTLModularClient {

    private GTLModularClient() {}

    public static void register() {
        ModLoadingContext.get()
            .registerExtensionPoint(
                ConfigScreenHandler.ConfigScreenFactory.class,
                () -> new ConfigScreenHandler.ConfigScreenFactory(
                    GTLModularConfigScreen::create
                )
            );
        StellarForgeFxClient.init();
        BlackSunClient.init();
    }
}
