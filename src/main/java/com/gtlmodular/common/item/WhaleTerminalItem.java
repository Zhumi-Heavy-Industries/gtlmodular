package com.gtlmodular.common.item;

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

import org.jetbrains.annotations.Nullable;

import java.util.List;

public final class WhaleTerminalItem extends Item {

    public WhaleTerminalItem(Properties properties) {
        super(properties);
    }

    private static ShanhaiUltimateTerminalBehavior behavior() {
        return ShanhaiUltimateTerminalBehavior.INSTANCE;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(
        Level level, Player player, InteractionHand hand
    ) {
        return behavior().use(this, level, player, hand);
    }

    @Override
    public InteractionResult onItemUseFirst(ItemStack stack, UseOnContext context) {
        return behavior().onItemUseFirst(stack, context);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        return behavior().useOn(context);
    }

    @Override
    public void appendHoverText(
        ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag
    ) {
        behavior().appendHoverText(stack, level, tooltip, flag);
    }
}
