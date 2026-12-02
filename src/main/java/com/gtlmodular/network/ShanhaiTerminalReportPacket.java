package com.gtlmodular.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.PacketDistributor;

import com.gtlmodular.client.ShanhaiTerminalReportClient;
import com.gtlmodular.common.item.terminal.ShanhaiTerminalReport;

import java.util.function.Supplier;

public final class ShanhaiTerminalReportPacket {

    private final ShanhaiTerminalReport report;

    public ShanhaiTerminalReportPacket(ShanhaiTerminalReport report) {
        this.report = report;
    }

    public ShanhaiTerminalReportPacket(FriendlyByteBuf buf) {
        this.report = ShanhaiTerminalReport.decode(buf);
    }

    public void encode(FriendlyByteBuf buf) {
        report.encode(buf);
    }

    public static void handle(
        ShanhaiTerminalReportPacket packet, Supplier<NetworkEvent.Context> contextSupplier
    ) {
        NetworkEvent.Context context = contextSupplier.get();
        if (context.getDirection().getReceptionSide().isClient()) {
            context.enqueueWork(() -> applyClient(packet.report));
        }
        context.setPacketHandled(true);
    }

    @OnlyIn(Dist.CLIENT)
    private static void applyClient(ShanhaiTerminalReport report) {
        ShanhaiTerminalReportClient.store(report);
    }

    public static void sendTo(ServerPlayer player, ShanhaiTerminalReport report) {
        GTLModularNetwork.CHANNEL.send(
            PacketDistributor.PLAYER.with(() -> player),
            new ShanhaiTerminalReportPacket(report)
        );
    }
}
