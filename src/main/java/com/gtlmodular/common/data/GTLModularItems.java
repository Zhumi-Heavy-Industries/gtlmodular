package com.gtlmodular.common.data;

import com.gtlmodular.common.item.WhaleTerminalItem;
import com.tterrag.registrate.util.entry.ItemEntry;
import com.tterrag.registrate.util.nullness.NonNullBiConsumer;

public final class GTLModularItems {

    public static ItemEntry<WhaleTerminalItem> WHALE_TERMINAL;

    private GTLModularItems() {}

    public static void init() {
        WHALE_TERMINAL = GTLModularMachines.REGISTRATE
            .item("whale_terminal", WhaleTerminalItem::new)
            .properties(properties -> properties.stacksTo(1))
            .model(NonNullBiConsumer.noop())
            .register();
    }
}
