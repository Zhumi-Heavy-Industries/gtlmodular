package com.gtlmodular.client.jade;

import com.gregtechceu.gtceu.api.blockentity.MetaMachineBlockEntity;
import com.gregtechceu.gtceu.integration.jade.GTElementHelper;

import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluid;

import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import com.gtlmodular.GTLModular;
import com.gtlmodular.common.machine.MoltenPatternAssemblyPartMachine;
import com.gtlmodular.common.machine.pattern.wide.WideAmounts;
import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;
import org.gtlcore.gtlcore.integration.ae2.MEFluidUnits;
import org.gtlcore.gtlcore.utils.NumberUtils;
import org.gtlcore.gtlcore.utils.datastructure.Int128;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.IServerDataProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.config.IPluginConfig;
import snownee.jade.api.fluid.JadeFluidObject;

import java.util.Map;

public enum PatternAssemblyWideStockJadeProvider
    implements IBlockComponentProvider, IServerDataProvider<BlockAccessor> {

    INSTANCE;

    private static final ResourceLocation UID = new ResourceLocation(GTLModular.MOD_ID, "pattern_assembly_wide_stock");
    private static final String KEY_STOCK = "gtlmodularWideStock";

    /** Jade 提示里最多列几条，防止 640 槽全有料时刷屏。 */
    private static final int MAX_LINES = 16;

    @Override
    public ResourceLocation getUid() {
        return UID;
    }

    @Override
    public void appendServerData(CompoundTag data, BlockAccessor accessor) {
        try {
            if (
                data == null || accessor == null ||
                    !(accessor.getBlockEntity() instanceof MetaMachineBlockEntity blockEntity) ||
                    !(blockEntity.getMetaMachine() instanceof MoltenPatternAssemblyPartMachine machine)
            ) {
                return;
            }
            Object2ObjectOpenHashMap<AEKey, Int128> stock = machine.gtlmodular$wideStockSnapshot();
            if (stock == null || stock.isEmpty()) {
                return;
            }
            ListTag list = WideAmounts.write(stock);
            if (!list.isEmpty()) {
                data.put(KEY_STOCK, list);
            }
        } catch (Throwable t) {

        }
    }

    @Override
    public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
        try {
            if (accessor == null || !accessor.getServerData().contains(KEY_STOCK)) {
                return;
            }
            ListTag list = accessor.getServerData().getList(KEY_STOCK, Tag.TAG_COMPOUND);
            Map<AEKey, Int128> stock = WideAmounts.read(list);
            if (stock.isEmpty()) {
                return;
            }
            int shown = 0;
            for (Map.Entry<AEKey, Int128> entry : stock.entrySet()) {
                AEKey key = entry.getKey();
                Int128 amount = entry.getValue();
                if (key == null || amount == null || amount.compareTo(Int128.ZERO()) <= 0) {
                    continue;
                }
                if (shown++ >= MAX_LINES) {
                    tooltip.add(
                        Component.literal("… 还有 " + (stock.size() - MAX_LINES) + " 项未列出")
                            .withStyle(ChatFormatting.GRAY)
                    );
                    break;
                }
                if (key instanceof AEItemKey itemKey) {
                    addItem(tooltip, itemKey, amount);
                } else if (key instanceof AEFluidKey fluidKey) {
                    addFluid(tooltip, fluidKey, amount);
                }
            }
        } catch (Throwable ignored) {}
    }

    private static void addItem(ITooltip tooltip, AEItemKey key, Int128 amount) {
        ItemStack stack = key.toStack(1);
        tooltip.add(tooltip.getElementHelper().smallItem(stack));
        tooltip.append(
            Component.literal(" ")
                .append(
                    Component.literal(NumberUtils.formatDouble(amount.doubleValue()))
                        .withStyle(ChatFormatting.DARK_PURPLE)
                )
                .append(Component.literal(" × ").withStyle(ChatFormatting.WHITE))
                .append(stack.getHoverName().copy().withStyle(ChatFormatting.GOLD))
        );
    }

    private static void addFluid(ITooltip tooltip, AEFluidKey key, Int128 amount) {
        Fluid fluid = key.getFluid();
        tooltip.add(GTElementHelper.smallFluid(JadeFluidObject.of(fluid)));
        tooltip.append(
            Component.literal(
                " " + MEFluidUnits.formatDisplayAmount(amount.doubleValue()) + " "
            )
                .withStyle(ChatFormatting.DARK_PURPLE)
                .append(
                    fluid.getFluidType()
                        .getDescription()
                        .copy()
                        .withStyle(ChatFormatting.DARK_AQUA)
                )
        );
    }
}
