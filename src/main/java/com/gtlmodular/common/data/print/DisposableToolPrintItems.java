package com.gtlmodular.common.data.print;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import com.gtlmodular.common.data.GTLModularMachines;
import com.tterrag.registrate.util.entry.ItemEntry;

import java.util.EnumMap;
import java.util.Map;

public final class DisposableToolPrintItems {

    public static final Map<DisposableTools, ItemEntry<Item>> MOLDS = new EnumMap<>(DisposableTools.class);

    private static boolean initialized;

    private DisposableToolPrintItems() {}

    public static void init() {
        if (initialized) {
            return;
        }
        initialized = true;
        for (DisposableTools tool : DisposableTools.values()) {
            MOLDS.put(
                tool, GTLModularMachines.REGISTRATE.item(tool.moldId(), Item::new).register()
            );
        }
    }

    public static ItemStack mold(DisposableTools tool) {
        ItemEntry<Item> entry = MOLDS.get(tool);
        return entry == null ? ItemStack.EMPTY : new ItemStack(entry.get());
    }

    public static ItemStack iconStack() {
        return mold(DisposableTools.CROWBAR);
    }
}
