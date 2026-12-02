package com.gtlmodular.network;

import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;

import com.gtlmodular.GTLModular;

public final class GTLModularNetwork {

    private static final String PROTOCOL_VERSION = "2";
    private static final ResourceLocation CHANNEL_NAME = new ResourceLocation(GTLModular.MOD_ID, "terminal");

    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
        CHANNEL_NAME,
        () -> PROTOCOL_VERSION,
        PROTOCOL_VERSION::equals,
        PROTOCOL_VERSION::equals
    );

    private static int packetId;

    private GTLModularNetwork() {}

    public static void init() {
        CHANNEL.registerMessage(
            packetId++,
            UltimateTerminalConfigPacket.class,
            UltimateTerminalConfigPacket::encode,
            UltimateTerminalConfigPacket::new,
            UltimateTerminalConfigPacket::handle
        );
        CHANNEL.registerMessage(
            packetId++,
            ShanhaiTerminalReportPacket.class,
            ShanhaiTerminalReportPacket::encode,
            ShanhaiTerminalReportPacket::new,
            ShanhaiTerminalReportPacket::handle
        );
        CHANNEL.registerMessage(
            packetId++,
            ShanhaiStructureHighlightPacket.class,
            ShanhaiStructureHighlightPacket::encode,
            ShanhaiStructureHighlightPacket::new,
            ShanhaiStructureHighlightPacket::handle
        );
        CHANNEL.registerMessage(
            packetId++,
            OpenEcoSubsystemPacket.class,
            OpenEcoSubsystemPacket::encode,
            OpenEcoSubsystemPacket::new,
            OpenEcoSubsystemPacket::handle
        );
        CHANNEL.registerMessage(
            packetId++,
            OpenTerminalReportPacket.class,
            OpenTerminalReportPacket::encode,
            OpenTerminalReportPacket::new,
            OpenTerminalReportPacket::handle
        );
        CHANNEL.registerMessage(
            packetId++,
            TerminalStructureDetectPacket.class,
            TerminalStructureDetectPacket::encode,
            TerminalStructureDetectPacket::new,
            TerminalStructureDetectPacket::handle
        );
    }
}
