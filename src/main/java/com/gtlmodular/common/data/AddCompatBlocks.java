package com.gtlmodular.common.data;

import com.gregtechceu.gtceu.api.pattern.Predicates;
import com.gregtechceu.gtceu.api.pattern.TraceabilityPredicate;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraftforge.registries.ForgeRegistries;

import com.lowdragmc.lowdraglib.utils.BlockInfo;

import javax.annotation.Nullable;

public final class AddCompatBlocks {

    public static final ResourceLocation NANOCHIP_COMPLEX_GLASS = new ResourceLocation(
        "gtladditions", "nanochip_complex_glass"
    );

    private AddCompatBlocks() {}

    @Nullable
    public static Block glassBlock() {
        return ForgeRegistries.BLOCKS.getValue(NANOCHIP_COMPLEX_GLASS);
    }

    public static ItemStack glassStack() {
        Item item = ForgeRegistries.ITEMS.getValue(NANOCHIP_COMPLEX_GLASS);
        return item == null ? ItemStack.EMPTY : new ItemStack(item);
    }

    public static TraceabilityPredicate glassPredicate() {
        return Predicates.custom(
            state -> {
                Block block = glassBlock();
                return block != null && state.getBlockState().getBlock() == block;
            },
            () -> {
                Block block = glassBlock();
                return block == null ? new BlockInfo[0] : new BlockInfo[] { new BlockInfo(block.defaultBlockState()) };
            }
        );
    }
}
