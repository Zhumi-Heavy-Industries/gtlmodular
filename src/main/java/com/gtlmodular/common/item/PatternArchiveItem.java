package com.gtlmodular.common.item;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

import com.gtlmodular.common.data.GTLModularMachines;
import com.gtlmodular.common.machine.LazyPatternArchiveApi;
import com.tterrag.registrate.util.entry.ItemEntry;

import java.util.List;

public final class PatternArchiveItem extends Item {

    public static final String ITEM_ID = "pattern_archive";

    public static final String CUT_ITEM_ID = "pattern_archive_cut";

    public static void register() {}

    public static final ItemEntry<PatternArchiveItem> ITEM = GTLModularMachines.REGISTRATE
        .item(
            ITEM_ID,
            properties -> new PatternArchiveItem(properties.stacksTo(1), false)
        )
        .lang("Pattern Buffer Copy Tool")
        .register();

    public static final ItemEntry<PatternArchiveItem> CUT_ITEM = GTLModularMachines.REGISTRATE
        .item(
            CUT_ITEM_ID,
            properties -> new PatternArchiveItem(properties.stacksTo(1), true)
        )
        .lang("Pattern Buffer Cut Tool")
        .register();

    private final boolean cutMode;

    public PatternArchiveItem(Properties properties, boolean cutMode) {
        super(properties);
        this.cutMode = cutMode;
    }

    /** 兼容旧签名（默认 = 复制工具）。 */
    public PatternArchiveItem(Properties properties) {
        this(properties, false);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Player player = context.getPlayer();
        Level level = context.getLevel();
        if (player == null || level == null) {
            return InteractionResult.PASS;
        }
        Object machine = LazyPatternArchiveApi.machineAt(level, context.getClickedPos());
        if (!LazyPatternArchiveApi.supports(machine)) {
            return InteractionResult.PASS;
        }
        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }
        ItemStack stack = context.getItemInHand();
        try {
            boolean sneaking = player.isShiftKeyDown();
            LazyPatternArchiveApi.StampResult result;
            String action;
            // （否则"潜行右键 = 剪切"会在你取完档之后又把档案覆盖掉）
            if (LazyPatternArchiveApi.hasArchive(stack)) {
                action = "粘贴";
                result = LazyPatternArchiveApi.pasteInto(machine, stack, player);
            } else if (cutMode) {
                action = "剪切(剪切工具)";
                result = LazyPatternArchiveApi.cutFrom(machine, stack, player);
            } else {
                action = "复制";
                result = LazyPatternArchiveApi.copyFrom(machine, stack, player);
            }
            try {

            } catch (Throwable ignored) {}
            if (result != null) {
                result.tell(player);
            }
        } catch (Throwable failure) {

        }
        return InteractionResult.sidedSuccess(false);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(
        Level level, Player player, InteractionHand hand
    ) {
        ItemStack stack = player == null ? ItemStack.EMPTY : player.getItemInHand(hand);
        if (level == null || player == null) {
            return InteractionResultHolder.pass(stack);
        }
        if (level.isClientSide) {
            return InteractionResultHolder.pass(stack);
        }
        try {
            if (player.isShiftKeyDown()) {
                int before = LazyPatternArchiveApi.archivePatternCount(stack);
                LazyPatternArchiveApi.clearArchive(stack);
                LazyPatternArchiveApi.tellKey(
                    player, "gtlmodular.pattern_assembly.archive.cleared", before
                );
                return InteractionResultHolder.success(stack);
            }
            if (LazyPatternArchiveApi.hasArchive(stack)) {
                LazyPatternArchiveApi.tellKey(
                    player,
                    "gtlmodular.pattern_assembly.archive.held",
                    LazyPatternArchiveApi.archivePatternCount(stack)
                );
            }
        } catch (Throwable failure) {

        }
        return InteractionResultHolder.pass(stack);
    }

    @Override
    public void appendHoverText(
        ItemStack stack, Level level, List<Component> tooltip, TooltipFlag flag
    ) {
        super.appendHoverText(stack, level, tooltip, flag);
        int count = LazyPatternArchiveApi.archivePatternCount(stack);
        if (count > 0) {
            tooltip.add(
                Component.translatable("tooltip.gtlcore.pattern_buffer_cut_patterns", count)
                    .withStyle(ChatFormatting.AQUA)
            );
            String source = LazyPatternArchiveApi.archiveSource(stack);
            if (!source.isEmpty()) {
                tooltip.add(
                    Component.translatable("tooltip.gtlcore.pattern_buffer_cut_source", source)
                        .withStyle(ChatFormatting.DARK_GRAY)
                );
            }
        }
        tooltip.add(
            Component.translatable("gtlmodular.pattern_assembly.archive.item.tip")
                .withStyle(ChatFormatting.GRAY)
        );
        if (flag.isAdvanced()) {
            tooltip.add(
                Component.literal(
                    "\u00a78" + LazyPatternArchiveApi.MOD_ARCHIVE_KEY + " v" + LazyPatternArchiveApi.ARCHIVE_VERSION
                )
                    .withStyle(ChatFormatting.DARK_GRAY)
            );
        }
    }
}
