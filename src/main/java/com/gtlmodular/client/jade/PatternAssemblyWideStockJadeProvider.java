package com.gtlmodular.client.jade;

import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import com.gregtechceu.gtceu.api.blockentity.MetaMachineBlockEntity;
import com.gregtechceu.gtceu.integration.jade.GTElementHelper;
import com.gtlmodular.GTLModular;
import com.gtlmodular.common.machine.MoltenPatternAssemblyPartMachine;
import com.gtlmodular.common.machine.pattern.wide.WideAmounts;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluid;
import org.gtlcore.gtlcore.integration.ae2.MEFluidUnits;
import org.gtlcore.gtlcore.utils.NumberUtils;
import org.gtlcore.gtlcore.utils.datastructure.Int128;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.IServerDataProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.config.IPluginConfig;
import snownee.jade.api.fluid.JadeFluidObject;

import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;

import java.util.Map;

/**
 * 猪咪样板总成的<b>宽表库存</b> Jade 显示（对齐 gtladditions「超级样板总成」）。
 *
 * <p>2026-11-28 队长实测：AE 把料推到超级样板总成后，Jade 能列出「[图标] 86.4B 液态时空」；
 * 同样往猪咪总成推料，那一栏是空的。原因是两边库存结构不同：
 * <ul>
 *   <li>上游超级总成实现 {@code IWidePatternBuffer}，它的 mixin 让 gtlcore 的
 *       {@code MEPatternBufferProvider} 改用 {@code WideBufferDisplay} 读宽表；</li>
 *   <li>我们的总成为了实现宽量（{@link Int128}）自造了
 *       {@link MoltenPatternAssemblyPartMachine.WidePatternBufferInternalSlot}，料落在
 *       {@code wideInputs} 里，父类 gtlcore 的 Jade 只 {@code getMergedInternalSlot()} 读旧的 long 表
 *       ⇒ 永远读到空 ⇒ 推来的料在准星提示里「不显示」。</li>
 * </ul>
 *
 * <p>修法：本 provider 自己走 serverData 把宽表库存（按 AEKey 合并所有槽）写出去，
 * 客户端用与上游 WideBufferDisplay <b>同一套图标/数字/颜色</b>拼行。不依赖 gtladditions
 * （它是可选依赖，硬链接会 NoClassDefFoundError），也不用 mixin 改上游 provider。
 *
 * <p>只补「宽表里的料」这一块；镜像数、共享催化剂、电路等仍由 gtlcore 原有 provider 显示，
 * 两边键不同，不会重复。
 */
public enum PatternAssemblyWideStockJadeProvider implements IBlockComponentProvider, IServerDataProvider<BlockAccessor> {
    INSTANCE;

    private static final ResourceLocation UID =
            new ResourceLocation(GTLModular.MOD_ID, "pattern_assembly_wide_stock");
    private static final String KEY_STOCK = "gtlmodularWideStock";
    /** Jade 提示里最多列几条，防止 640 槽全有料时刷屏。 */
    private static final int MAX_LINES = 16;

    @Override
    public ResourceLocation getUid() {
        return UID;
    }

    // ---------------------------------------------------------------- 服务端

    @Override
    public void appendServerData(CompoundTag data, BlockAccessor accessor) {
        try {
            if (data == null || accessor == null
                    || !(accessor.getBlockEntity() instanceof MetaMachineBlockEntity blockEntity)
                    || !(blockEntity.getMetaMachine() instanceof MoltenPatternAssemblyPartMachine machine)) {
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
            // Jade 查询绝不能把服务端主线程掀翻；这次不显示，下一 tick 重试即可。
            GTLModular.LOGGER.debug("[gtlmodular] 样板总成宽表库存 Jade 写入失败：{}", t.toString());
        }
    }

    // ---------------------------------------------------------------- 客户端

    @Override
    public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
        try {
            if (accessor == null || !accessor.getServerData().contains(KEY_STOCK)) {
                return;
            }
            ListTag list = accessor.getServerData().getList(KEY_STOCK, net.minecraft.nbt.Tag.TAG_COMPOUND);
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
                    tooltip.add(Component.literal("… 还有 " + (stock.size() - MAX_LINES) + " 项未列出")
                            .withStyle(ChatFormatting.GRAY));
                    break;
                }
                if (key instanceof AEItemKey itemKey) {
                    addItem(tooltip, itemKey, amount);
                } else if (key instanceof AEFluidKey fluidKey) {
                    addFluid(tooltip, fluidKey, amount);
                }
            }
        } catch (Throwable ignored) {
            // 准星提示渲染期不抛异常：坏数据只表现为少一行。
        }
    }

    /** 与上游 WideBufferDisplay.item 同样的图标与配色。 */
    private static void addItem(ITooltip tooltip, AEItemKey key, Int128 amount) {
        ItemStack stack = key.toStack(1);
        tooltip.add(tooltip.getElementHelper().smallItem(stack));
        tooltip.append(Component.literal(" ")
                .append(Component.literal(NumberUtils.formatDouble(amount.doubleValue()))
                        .withStyle(ChatFormatting.DARK_PURPLE))
                .append(Component.literal(" × ").withStyle(ChatFormatting.WHITE))
                .append(stack.getHoverName().copy().withStyle(ChatFormatting.GOLD)));
    }

    /** 与上游 WideBufferDisplay.fluid 同样的图标与配色（86.4B 液态时空 那一行）。 */
    private static void addFluid(ITooltip tooltip, AEFluidKey key, Int128 amount) {
        Fluid fluid = key.getFluid();
        tooltip.add(GTElementHelper.smallFluid(JadeFluidObject.of(fluid)));
        tooltip.append(Component.literal(" " + MEFluidUnits.formatDisplayAmount(amount.doubleValue()) + " ")
                .withStyle(ChatFormatting.DARK_PURPLE)
                .append(fluid.getFluidType().getDescription().copy().withStyle(ChatFormatting.DARK_AQUA)));
    }
}
