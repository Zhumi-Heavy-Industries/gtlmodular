package com.gtlmodular.client.keybind;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;

import com.gtlmodular.GTLModular;
import com.gtlmodular.common.config.GTLModularConfig;
import com.mojang.blaze3d.platform.InputConstants;
import org.lwjgl.glfw.GLFW;

@OnlyIn(Dist.CLIENT)
public final class InstabilityToggleKeybind {

    public static final String KEY_NAME = "key.gtlmodular.toggle_instability";
    public static final String KEY_CATEGORY = "key.categories.gtlmodular";

    public static final int DEFAULT_KEY = GLFW.GLFW_KEY_F10;

    private static final String MSG_TOGGLE = "message.gtlmodular.instability.toggle";
    private static final String MSG_ENABLED = "message.gtlmodular.instability.enabled";
    private static final String MSG_DISABLED = "message.gtlmodular.instability.disabled";
    private static final String MSG_SAVE_FAILED = "message.gtlmodular.instability.save_failed";

    private static KeyMapping toggleKey;
    private static boolean initialized;
    private static boolean loggedFailure;

    private InstabilityToggleKeybind() {}

    public static void init() {
        if (initialized) {
            return;
        }
        initialized = true;
        try {
            KeyMapping mapping = new KeyMapping(KEY_NAME, InputConstants.Type.KEYSYM, DEFAULT_KEY, KEY_CATEGORY);
            toggleKey = mapping;
            FMLJavaModLoadingContext.get()
                .getModEventBus()
                .addListener((RegisterKeyMappingsEvent event) -> event.register(mapping));
            MinecraftForge.EVENT_BUS.addListener(
                (TickEvent.ClientTickEvent event) -> {
                    if (event.phase == TickEvent.Phase.END) {
                        onClientTick();
                    }
                }
            );

        } catch (Throwable throwable) {
            toggleKey = null;
            if (!loggedFailure) {
                loggedFailure = true;
                GTLModular.LOGGER.warn("[gtlmodular] 奈亚中央黑日：游戏内开关注册失败（改用配置文件控制）", throwable);
            }
        }
    }

    private static void onClientTick() {
        KeyMapping key = toggleKey;
        if (key == null) {
            return;
        }
        boolean pressed = false;
        while (key.consumeClick()) {
            pressed = true;
        }
        if (!pressed) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.screen != null || minecraft.player == null) {
            return;
        }
        try {
            toggleAndReport(minecraft);
        } catch (Throwable throwable) {

        }
    }

    private static void toggleAndReport(Minecraft minecraft) {
        boolean enabled = !GTLModularConfig.isNyarlathotepFxEnabled();
        boolean persisted = GTLModularConfig.setNyarlathotepFxEnabled(enabled);

        MutableComponent line = Component.translatable(
            MSG_TOGGLE, Component.translatable(enabled ? MSG_ENABLED : MSG_DISABLED)
        );
        if (!persisted) {
            line.append(Component.translatable(MSG_SAVE_FAILED));
        }
        minecraft.player.displayClientMessage(line, false);
    }

    public static boolean registered() {
        return toggleKey != null;
    }
}
