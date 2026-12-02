package com.gtlmodular.common.data.tentacle;

import net.minecraft.world.item.Item;

import com.gtlmodular.common.data.GTLModularMachines;
import com.tterrag.registrate.util.entry.ItemEntry;
import com.tterrag.registrate.util.nullness.NonNullBiConsumer;

public final class TentacleItems {

    private TentacleItems() {}

    public static final ItemEntry<Item> CEREBRUM = GTLModularMachines.REGISTRATE.item("cerebrum", Item::new).register();

    public static final ItemEntry<Item> SUPER_CEREBRUM = GTLModularMachines.REGISTRATE.item("super_cerebrum", Item::new)
        .register();

    public static final ItemEntry<Item> NEURAL_MATRIX = GTLModularMachines.REGISTRATE.item("neural_matrix", Item::new)
        .register();

    public static final ItemEntry<Item> NICH_EMPTY_COMPONENT = item("nich_empty_component");

    public static final ItemEntry<Item> NICH_COMPUTING_COMPONENT = item("nich_computing_component");

    public static final ItemEntry<Item> GWCA_EMPTY_COMPONENT = item("gwca_empty_component");

    public static final ItemEntry<Item> GWCA_COMPUTING_COMPONENT = item("gwca_computing_component");

    public static final ItemEntry<Item> OBSIDIAN_MATRIX = item("obsidian_matrix");

    public static final ItemEntry<Item> RELATIVISTIC_SPINORIAL_MEMORY_SYSTEM = item(
        "relativistic_spinorial_memory_system"
    );

    public static final ItemEntry<Item> RYDBERG_SPINORIAL_ASSEMBLY = item("rydberg_spinorial_assembly");

    public static final ItemEntry<Item> INTEGRATED_CONTROL_CORE_UV = item("integrated_control_core_uv");

    public static final ItemEntry<Item> INTEGRATED_CONTROL_CORE_UHV = item("integrated_control_core_uhv");

    public static final ItemEntry<Item> INTEGRATED_CONTROL_CORE_UEV = item("integrated_control_core_uev");

    public static final ItemEntry<Item> INTEGRATED_CONTROL_CORE_UIV = item("integrated_control_core_uiv");

    public static final ItemEntry<Item> INTEGRATED_CONTROL_CORE_UXV = item("integrated_control_core_uxv");

    public static final ItemEntry<Item> INTEGRATED_CONTROL_CORE_OPV = item("integrated_control_core_opv");

    public static final ItemEntry<Item> INTEGRATED_CONTROL_CORE_MAX = item("integrated_control_core_max");

    private static ItemEntry<Item> item(String name) {
        return GTLModularMachines.REGISTRATE
            .item(name, Item::new)
            .model(NonNullBiConsumer.noop())
            .register();
    }

    public static void init() {}
}
