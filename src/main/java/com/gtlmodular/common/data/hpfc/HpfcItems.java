package com.gtlmodular.common.data.hpfc;

import net.minecraft.world.item.Item;

import com.gtlmodular.common.data.GTLModularMachines;
import com.tterrag.registrate.util.entry.ItemEntry;
import com.tterrag.registrate.util.nullness.NonNullBiConsumer;

public final class HpfcItems {

    private HpfcItems() {}

    /** 10 件物品的 id（不带命名空间；供配方生成脚本 / 自检引用，避免手写拼错）。 */
    public static final String[] ITEM_IDS = {
        "catalyst_base",
        "hafnium_catalyst",
        "strontium_carbonate_ceramic_rough_blank",
        "strontium_carbonate_ceramic_block",
        "strontium_carbonate_ceramic_brick",
        "strontium_carbonate_ceramic_flake",
        "cobalt_oxide_ceramic_rough_blank",
        "cobalt_oxide_ceramic_block",
        "cobalt_oxide_ceramic_brick",
        "cobalt_oxide_ceramic_flake",
    };

    public static final ItemEntry<Item> CATALYST_BASE = item("catalyst_base");
    public static final ItemEntry<Item> HAFNIUM_CATALYST = item("hafnium_catalyst");

    public static final ItemEntry<Item> STRONTIUM_CARBONATE_CERAMIC_ROUGH_BLANK = item(
        "strontium_carbonate_ceramic_rough_blank"
    );
    public static final ItemEntry<Item> STRONTIUM_CARBONATE_CERAMIC_BLOCK = item("strontium_carbonate_ceramic_block");
    public static final ItemEntry<Item> STRONTIUM_CARBONATE_CERAMIC_BRICK = item("strontium_carbonate_ceramic_brick");
    public static final ItemEntry<Item> STRONTIUM_CARBONATE_CERAMIC_FLAKE = item("strontium_carbonate_ceramic_flake");

    public static final ItemEntry<Item> COBALT_OXIDE_CERAMIC_ROUGH_BLANK = item("cobalt_oxide_ceramic_rough_blank");
    public static final ItemEntry<Item> COBALT_OXIDE_CERAMIC_BLOCK = item("cobalt_oxide_ceramic_block");
    public static final ItemEntry<Item> COBALT_OXIDE_CERAMIC_BRICK = item("cobalt_oxide_ceramic_brick");
    public static final ItemEntry<Item> COBALT_OXIDE_CERAMIC_FLAKE = item("cobalt_oxide_ceramic_flake");

    private static ItemEntry<Item> item(String id) {
        return GTLModularMachines.REGISTRATE
            .item(id, Item::new)
            .model(NonNullBiConsumer.noop())
            .register();
    }

    /** 强制类加载（必须在 Forge 的 {@code RegisterEvent<Item>} 之前调用）。 */
    public static void init() {}
}
