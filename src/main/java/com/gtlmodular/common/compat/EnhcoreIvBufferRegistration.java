package com.gtlmodular.common.compat;

import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;

import com.gtlmodular.GTLModular;

public final class EnhcoreIvBufferRegistration {

    private static final ResourceLocation OUR_BUFFER = new ResourceLocation("gtlmodular", "super_me_pattern_assembly");

    private static final String REGISTRY_CLASS = "com.gtl.enhancedcore.common.recipe.iv.IvBufferRegistry";

    private EnhcoreIvBufferRegistration() {}

    public static void onCommonSetup(FMLCommonSetupEvent event) {
        event.enqueueWork(EnhcoreIvBufferRegistration::tryRegister);
    }

    private static void tryRegister() {
        try {
            Class<?> registry = Class.forName(REGISTRY_CLASS);
            Object result = registry.getMethod("register", ResourceLocation.class).invoke(null, OUR_BUFFER);

            try {
                Object ids = registry.getMethod("registeredIds").invoke(null);

            } catch (Throwable ignored) {}
        } catch (ClassNotFoundException e) {

        } catch (Throwable t) {
            GTLModular.LOGGER.warn("[gtlmodular] IV 样板仓登记失败（已忽略，不影响启动）: {}", t.toString());
        }
    }
}
