package com.gtlmodular.common.machine;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

public final class MoltenPatternArchiveTarget implements PatternArchiveTarget {

    private final MoltenPatternAssemblyPartMachine machine;

    public MoltenPatternArchiveTarget(MoltenPatternAssemblyPartMachine machine) {
        this.machine = machine;
    }

    public MoltenPatternAssemblyPartMachine machine() {
        return this.machine;
    }

    @Override
    public int capacity() {
        return machine.archiveCapacity();
    }

    @Override
    public int maxCapacity() {
        return machine.archiveMaxCapacity();
    }

    @Override
    public int reserve() {
        return machine.archiveReserve();
    }

    @Override
    public boolean canFit(int needed) {
        return machine.archiveCanFit(needed);
    }

    @Override
    public int highestUsedSlot() {
        return machine.archiveHighestUsedSlot();
    }

    @Override
    public ItemStack patternAt(int slot) {
        return machine.archivePatternAt(slot);
    }

    @Override
    public boolean isRemote() {
        return machine.isRemote();
    }

    @Override
    public BlockPos pos() {
        return machine.getPos();
    }

    @Override
    public boolean includeSettingsInArchive() {
        return machine.isArchiveIncludeSettings();
    }

    @Override
    public boolean includeNameInArchive() {
        return machine.isArchiveIncludeName();
    }

    @Override
    public LazyPatternArchiveCodec.PlaceMode placeMode() {
        return machine.archivePlaceMode();
    }

    @Override
    public LazyPatternArchiveCodec.Payload buildArchive(
        boolean includeSettings, boolean includeName
    ) {
        return machine.buildArchivePayload(includeSettings, includeName);
    }

    @Override
    public void writePattern(int slot, ItemStack stack) {
        machine.archiveWritePattern(slot, stack);
    }

    @Override
    public void writeRecipeType(int slot, int recipeType) {
        machine.writeArchivedRecipeType(slot, recipeType);
    }

    @Override
    public void writeManualType(int slot, ResourceLocation typeId) {
        machine.writeArchivedManualType(slot, typeId);
    }

    @Override
    public boolean writeCatalyst(int slot, CompoundTag catalyst) {
        return machine.writeArchivedCatalyst(slot, catalyst);
    }

    @Override
    public void writeSettings(CompoundTag settings) {
        machine.writeArchivedSettings(settings);
    }

    @Override
    public void writeName(String name) {
        machine.writeArchivedName(name);
    }

    @Override
    public void growForBatchInsert(int count) {
        machine.beginArchiveBulkWrite();
    }

    /** <b>no-op</b>：同 {@link #growForBatchInsert(int)}（现役机容量不可变）。 */
    @Override
    public void growToCapacity(int needed) {
        machine.beginArchiveBulkWrite();
    }

    @Override
    public void clearAll() {
        machine.clearArchiveContent();
    }

    @Override
    public void afterBulkChange() {
        machine.afterArchiveBulkChange();
    }
}
