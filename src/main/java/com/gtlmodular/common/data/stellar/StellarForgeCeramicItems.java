package com.gtlmodular.common.data.stellar;

import net.minecraft.world.item.Item;

import com.gtlmodular.common.data.GTLModularMachines;
import com.tterrag.registrate.util.entry.ItemEntry;
import com.tterrag.registrate.util.nullness.NonNullBiConsumer;

public final class StellarForgeCeramicItems {

    private StellarForgeCeramicItems() {}

    /** 8 件陶瓷物品的 id（不带命名空间；供配方层 / 自检引用，避免手写拼错）。 */
    public static final String[] ITEM_IDS = {
        "boron_carbide_ceramics_rough_blank",
        "boron_carbide_ceramics_block",
        "boron_carbide_ceramics_brick",
        "boron_carbide_ceramics_flake",
        "magnesium_oxide_ceramic_rough_blank",
        "magnesium_oxide_ceramic_block",
        "magnesium_oxide_ceramic_brick",
        "magnesium_oxide_ceramic_flake",
    };

    public static final ItemEntry<Item> BORON_CARBIDE_CERAMICS_ROUGH_BLANK = item("boron_carbide_ceramics_rough_blank");

    public static final ItemEntry<Item> BORON_CARBIDE_CERAMICS_BLOCK = item("boron_carbide_ceramics_block");

    public static final ItemEntry<Item> BORON_CARBIDE_CERAMICS_BRICK = item("boron_carbide_ceramics_brick");

    public static final ItemEntry<Item> BORON_CARBIDE_CERAMICS_FLAKE = item("boron_carbide_ceramics_flake");

    public static final ItemEntry<Item> MAGNESIUM_OXIDE_CERAMIC_ROUGH_BLANK = item(
        "magnesium_oxide_ceramic_rough_blank"
    );

    public static final ItemEntry<Item> MAGNESIUM_OXIDE_CERAMIC_BLOCK = item("magnesium_oxide_ceramic_block");

    public static final ItemEntry<Item> MAGNESIUM_OXIDE_CERAMIC_BRICK = item("magnesium_oxide_ceramic_brick");

    public static final ItemEntry<Item> MAGNESIUM_OXIDE_CERAMIC_FLAKE = item("magnesium_oxide_ceramic_flake");

    private static ItemEntry<Item> item(String id) {
        return GTLModularMachines.REGISTRATE
            .item(id, Item::new)
            .model(NonNullBiConsumer.noop())
            .register();
    }

    public static void init() {}
}
