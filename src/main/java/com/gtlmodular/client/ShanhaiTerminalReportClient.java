package com.gtlmodular.client;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

import com.gtlmodular.client.gui.terminal.print.TerminalScreen;
import com.gtlmodular.common.item.terminal.ShanhaiTerminalReport;

import java.util.LinkedHashMap;
import java.util.Map;

public final class ShanhaiTerminalReportClient {

    public static final String COMMAND = ShanhaiTerminalReport.CHAT_COMMAND;
    private static final int KEEP = 8;
    private static final Map<Long, ShanhaiTerminalReport> REPORTS = new LinkedHashMap<>();

    private ShanhaiTerminalReportClient() {}

    public static void open(long id) {
        Minecraft minecraft = Minecraft.getInstance();
        ShanhaiTerminalReport report = REPORTS.get(id);
        if (report == null) {
            if (minecraft.player != null) {
                minecraft.player.displayClientMessage(
                    Component.translatable("message.gtlmodular.whale_terminal.report_expired")
                        .withStyle(ChatFormatting.RED),
                    true
                );
            }
            return;
        }
        minecraft.setScreen(new TerminalScreen(report));
    }

    public static ShanhaiTerminalReport latestScan() {
        ShanhaiTerminalReport found = null;
        for (ShanhaiTerminalReport report : REPORTS.values()) {
            if (report.type() == ShanhaiTerminalReport.Type.SCAN) found = report;
        }
        return found;
    }

    public static void store(ShanhaiTerminalReport report) {
        REPORTS.remove(report.id());
        REPORTS.put(report.id(), report);
        while (REPORTS.size() > KEEP) REPORTS.remove(REPORTS.keySet().iterator().next());
    }

    public static boolean run(String command) {
        if (command == null || !command.startsWith(COMMAND)) return false;
        Minecraft minecraft = Minecraft.getInstance();
        ShanhaiTerminalReport report = null;
        try {
            report = REPORTS.get(Long.parseLong(command.substring(COMMAND.length()).trim()));
        } catch (NumberFormatException ignored) {}
        if (report == null) {
            if (minecraft.player != null) {
                minecraft.player.displayClientMessage(
                    Component.translatable("message.gtlmodular.whale_terminal.report_expired")
                        .withStyle(ChatFormatting.RED),
                    true
                );
            }
            return true;
        }
        minecraft.setScreen(new TerminalScreen(report));
        return true;
    }

    public static void clear() {
        REPORTS.clear();
    }
}
