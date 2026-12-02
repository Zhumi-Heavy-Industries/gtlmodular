package com.gtlmodular.common.data;

import com.gregtechceu.gtceu.common.data.GTModels;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;

import com.gtlmodular.GTLModular;
import com.tterrag.registrate.providers.DataGenContext;
import com.tterrag.registrate.providers.RegistrateBlockstateProvider;
import com.tterrag.registrate.providers.RegistrateItemModelProvider;
import com.tterrag.registrate.util.nullness.NonNullBiConsumer;

public final class CasingModels {

    private CasingModels() {}

    public static NonNullBiConsumer<DataGenContext<Block, Block>, RegistrateBlockstateProvider> cube(String name) {
        ResourceLocation model = location(name);
        return GTModels.cubeAllModel(model.getPath(), model);
    }

    public static <T extends Block> NonNullBiConsumer<DataGenContext<Block, T>, RegistrateBlockstateProvider> existing(
        String name
    ) {
        return (context, provider) -> provider.simpleBlock(
            context.getEntry(), provider.models().getExistingFile(location(name))
        );
    }

    public static void item(
        DataGenContext<Item, ? extends Item> context, RegistrateItemModelProvider provider
    ) {
        provider.withExistingParent(context.getName(), location(context.getName()));
    }

    public static ResourceLocation location(String name) {
        return new ResourceLocation(GTLModular.MOD_ID, "block/casings/" + name);
    }
}
