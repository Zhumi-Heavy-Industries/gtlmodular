package com.gtlmodular.common.data;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import com.tterrag.registrate.util.entry.RegistryEntry;

import static com.gtlmodular.common.data.GTLModularMachines.REGISTRATE;

public final class GTLModularCreativeTabs {

    private GTLModularCreativeTabs() {}

    public static final RegistryEntry<CreativeModeTab> TOOLS = REGISTRATE
        .defaultCreativeTab(
            REGISTRATE,
            "tools",
            builder -> {
                builder.title(Component.translatable("itemGroup.gtlmodular.tools"));
                builder.icon(
                    () -> GTLModularItems.WHALE_TERMINAL == null ? new ItemStack(Items.LAPIS_LAZULI) :
                        GTLModularItems.WHALE_TERMINAL.asStack()
                );
                builder.displayItems(
                    (params, output) -> {
                        if (GTLModularItems.WHALE_TERMINAL != null) {
                            output.accept(GTLModularItems.WHALE_TERMINAL.get());
                        }
                    }
                );
                builder.build();
            }
        )
        .register();

    public static void init() {}
}
