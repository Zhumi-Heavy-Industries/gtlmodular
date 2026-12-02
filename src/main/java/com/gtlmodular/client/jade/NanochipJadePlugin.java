package com.gtlmodular.client.jade;

import com.gregtechceu.gtceu.api.blockentity.MetaMachineBlockEntity;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;

import com.gtlmodular.GTLModular;
import com.gtlmodular.common.machine.nanochip.NanochipColor;
import com.gtlmodular.common.machine.nanochip.NanochipPortPartMachine;
import com.gtlmodular.common.machine.nanochip.NanochipVacuumHatchMachine;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaCommonRegistration;
import snownee.jade.api.IWailaPlugin;
import snownee.jade.api.WailaPlugin;
import snownee.jade.api.config.IPluginConfig;

@WailaPlugin(GTLModular.MOD_ID)
public class NanochipJadePlugin implements IWailaPlugin {

    @Override
    public void register(IWailaCommonRegistration registration) {
        registration.registerBlockDataProvider(
            NanochipThreadedJadeProvider.INSTANCE, BlockEntity.class
        );
        // 本模组自己的 provider 停用，否则同一份库存会显示两遍；保留注册行便于回退。
    }

    @Override
    public void registerClient(IWailaClientRegistration registration) {
        registration.registerBlockComponent(VacuumColorProvider.INSTANCE, Block.class);
        registration.registerBlockComponent(PortChannelProvider.INSTANCE, Block.class);
        registration.registerBlockComponent(NanochipThreadedJadeProvider.INSTANCE, Block.class);
        // 见 register()：宽表库存已交给上游 IWidePatternBuffer mixin，本 provider 停用避免重复。
    }

    public enum PortChannelProvider implements IBlockComponentProvider {

        INSTANCE;

        private static final ResourceLocation UID = new ResourceLocation(GTLModular.MOD_ID, "nac_port_channel");

        @Override
        public ResourceLocation getUid() {
            return UID;
        }

        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
            try {
                if (!(accessor.getBlockEntity() instanceof MetaMachineBlockEntity blockEntity)) {
                    return;
                }
                if (!(blockEntity.getMetaMachine() instanceof NanochipPortPartMachine port)) {
                    return;
                }
                // 只 add，不 clear/重建列表 —— 否则会把其它 provider 的行并成一行（B21 事故）。
                tooltip.add(
                    Component.translatable(
                        "gtlmodular.nanochip.port.frequency.line", port.frequency()
                    )
                );
                NanochipColor color = port.color();
                if (color == null) {
                    tooltip.add(
                        Component.translatable("gtlmodular.nanochip.vacuum.color.unpainted")
                    );
                } else {
                    tooltip.add(
                        Component.translatable(
                            "gtlmodular.nanochip.vacuum.color.line",
                            Component.literal(color.nameZh())
                                .withStyle(
                                    style -> style.withColor(color.textColor())
                                )
                        )
                    );
                }
                if (!port.hasPatterns()) {
                    tooltip.add(Component.translatable("gtlmodular.nanochip.port.pattern.empty"));
                }
                tooltip.add(
                    Component.translatable(
                        "gtlmodular.nanochip.port.account.line",
                        port.totalPushed(),
                        port.totalReceived(),
                        port.pendingItems()
                    )
                );
                if (port.lineConflict()) {
                    tooltip.add(
                        Component.translatable(
                            "gtlmodular.nanochip.port.conflict.line",
                            port.lineSenderCount()
                        )
                    );
                }
            } catch (Throwable ignored) {}
        }
    }

    public enum VacuumColorProvider implements IBlockComponentProvider {

        INSTANCE;

        private static final ResourceLocation UID = new ResourceLocation(GTLModular.MOD_ID, "vacuum_conveyor_color");

        @Override
        public ResourceLocation getUid() {
            return UID;
        }

        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
            if (!(accessor.getBlockEntity() instanceof MetaMachineBlockEntity blockEntity)) {
                return;
            }
            if (!(blockEntity.getMetaMachine() instanceof NanochipVacuumHatchMachine hatch)) {
                return;
            }
            NanochipColor color = hatch.color();
            if (color == null) {
                tooltip.add(Component.translatable("gtlmodular.nanochip.vacuum.color.unpainted"));
                return;
            }
            tooltip.add(
                Component.translatable(
                    "gtlmodular.nanochip.vacuum.color.line",
                    Component.literal(color.nameZh())
                        .withStyle(style -> style.withColor(color.textColor()))
                )
            );
        }
    }
}
