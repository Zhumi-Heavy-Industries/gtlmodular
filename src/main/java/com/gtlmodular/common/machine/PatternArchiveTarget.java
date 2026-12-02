package com.gtlmodular.common.machine;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

public interface PatternArchiveTarget {

    int capacity();

    int maxCapacity();

    int reserve();

    boolean canFit(int needed);

    int highestUsedSlot();

    ItemStack patternAt(int slot);

    boolean isRemote();

    BlockPos pos();

    boolean includeSettingsInArchive();

    boolean includeNameInArchive();

    LazyPatternArchiveCodec.PlaceMode placeMode();

    LazyPatternArchiveCodec.Payload buildArchive(boolean includeSettings, boolean includeName);

    void writePattern(int slot, ItemStack stack);

    void writeRecipeType(int slot, int recipeType);

    void writeManualType(int slot, ResourceLocation typeId);

    boolean writeCatalyst(int slot, CompoundTag catalyst);

    void writeSettings(CompoundTag settings);

    void writeName(String name);

    void growForBatchInsert(int count);

    void growToCapacity(int needed);

    void clearAll();

    void afterBulkChange();
}
