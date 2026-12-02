package com.gtlmodular.common.item.terminal;

import net.minecraft.core.GlobalPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.GenericStack;
import com.gtlmodular.common.data.GTLModularItems;

public final class TerminalOrderMarker {

    private static final String MARKER = "gtlmodular_order_marker";
    private static final String TARGET = "gtlmodular_order_target";
    private static final String FINGERPRINT = "gtlmodular_order_fp";
    private static final String DIMENSION = "gtlmodular_order_dim";
    private static final String GRAPH_DISPLAY = "§b哦鲸鲸终端 · 临时结构订单";

    private TerminalOrderMarker() {}

    public static ItemStack create(GlobalPos target, String fingerprint) {
        return create(target, fingerprint, false);
    }

    public static ItemStack create(GlobalPos target, String fingerprint, boolean graphToken) {
        ItemStack stack = graphToken ? new ItemStack(Items.BARRIER) :
            new ItemStack(GTLModularItems.WHALE_TERMINAL.get());
        if (graphToken) {
            String suffix = fingerprint.length() > 8 ? fingerprint.substring(0, 8) : fingerprint;
            stack.setHoverName(Component.literal(GRAPH_DISPLAY + " §7#" + suffix));
        }
        CompoundTag tag = stack.getOrCreateTag();
        tag.putBoolean(MARKER, true);
        tag.putLong(TARGET, target.pos().asLong());
        tag.putString(FINGERPRINT, fingerprint);
        tag.putString(DIMENSION, target.dimension().location().toString());
        return stack;
    }

    public static boolean isMarker(AEKey key) {
        if (!(key instanceof AEItemKey itemKey)) return false;
        CompoundTag tag = itemKey.toStack().getTag();
        return tag != null && tag.getBoolean(MARKER);
    }

    public static boolean isMarker(GenericStack stack) {
        return stack != null && isMarker(stack.what());
    }

    public static long targetPos(GenericStack stack) {
        if (!isMarker(stack)) return Long.MIN_VALUE;
        return ((AEItemKey) stack.what()).toStack().getOrCreateTag().getLong(TARGET);
    }

    public static String fingerprint(GenericStack stack) {
        if (!isMarker(stack)) return "";
        return ((AEItemKey) stack.what()).toStack().getOrCreateTag().getString(FINGERPRINT);
    }

    public static String dimension(GenericStack stack) {
        if (!isMarker(stack)) return "";
        return ((AEItemKey) stack.what()).toStack().getOrCreateTag().getString(DIMENSION);
    }
}
