package com.gtlmodular.common.command;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.RegisterCommandsEvent;

import com.gtlmodular.common.data.nanochip.NanochipSelfCheck;
import com.mojang.brigadier.CommandDispatcher;

import java.util.List;

public final class GTLModularCommands {

    private GTLModularCommands() {}

    public static void register() {
        MinecraftForge.EVENT_BUS.addListener(GTLModularCommands::onRegisterCommands);
    }

    private static void onRegisterCommands(RegisterCommandsEvent event) {
        CommandDispatcher<CommandSourceStack> dispatcher = event.getDispatcher();
        dispatcher.register(
            Commands.literal("gtlmodular_nac")
                .executes(
                    ctx -> {
                        try {
                            List<String> lines = NanochipSelfCheck.collect(
                                ctx.getSource().getServer()
                            );
                            long failed = lines.stream()
                                .filter(l -> l.startsWith("✗"))
                                .count();
                            ctx.getSource()
                                .sendSuccess(
                                    () -> Component.literal(
                                        "=== NAC 自检（" + lines.size() + " 项，失败 " + failed + " 项）==="
                                    ),
                                    false
                                );
                            for (String line : lines) {
                                ctx.getSource()
                                    .sendSuccess(
                                        () -> Component.literal(line), false
                                    );
                            }
                        } catch (Throwable t) {

                            ctx.getSource()
                                .sendFailure(Component.literal("NAC 自检执行失败: " + t));
                        }
                        return 1;
                    }
                )
        );
    }
}
