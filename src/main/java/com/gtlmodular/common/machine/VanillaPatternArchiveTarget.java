package com.gtlmodular.common.machine;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import appeng.api.inventories.InternalInventory;
import com.lowdragmc.lowdraglib.misc.ItemStackTransfer;
import org.gtlcore.gtlcore.common.machine.multiblock.part.ae.MEPatternBufferPartMachine;

public final class VanillaPatternArchiveTarget implements PatternArchiveTarget {

    private final MEPatternBufferPartMachine machine;

    public VanillaPatternArchiveTarget(MEPatternBufferPartMachine machine) {
        this.machine = machine;
    }

    public MEPatternBufferPartMachine machine() {
        return this.machine;
    }

    private ItemStackTransfer inventory() {
        try {
            return machine.getPatternInventory();
        } catch (Throwable ignored) {
            return null;
        }
    }

    private InternalInventory terminalInventory() {
        try {
            return machine.getTerminalPatternInventory();
        } catch (Throwable ignored) {
            return null;
        }
    }

    @Override
    public int capacity() {
        ItemStackTransfer inventory = inventory();
        return inventory == null ? 0 : inventory.getSlots();
    }

    @Override
    public int maxCapacity() {
        return capacity();
    }

    @Override
    public int reserve() {
        return 0;
    }

    @Override
    public boolean canFit(int needed) {
        return needed <= capacity();
    }

    @Override
    public int highestUsedSlot() {
        ItemStackTransfer inventory = inventory();
        if (inventory == null) {
            return -1;
        }
        int slots;
        try {
            slots = inventory.getSlots();
        } catch (Throwable ignored) {
            return -1;
        }
        for (int i = slots - 1; i >= 0; i--) {
            try {
                ItemStack stack = inventory.getStackInSlot(i);
                if (stack != null && !stack.isEmpty()) {
                    return i;
                }
            } catch (Throwable ignored) {
                // 单槽读不出来 ⇒ 跳过它（绝不因此丢掉别的槽）
            }
        }
        return -1;
    }

    @Override
    public ItemStack patternAt(int slot) {
        ItemStackTransfer inventory = inventory();
        return inventory == null ? ItemStack.EMPTY : inventory.getStackInSlot(slot);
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
        return false;
    }

    @Override
    public boolean includeNameInArchive() {
        return false;
    }

    @Override
    public LazyPatternArchiveCodec.PlaceMode placeMode() {
        return LazyPatternArchiveCodec.PlaceMode.APPEND;
    }

    @Override
    public LazyPatternArchiveCodec.Payload buildArchive(
        boolean includeSettings, boolean includeName
    ) {
        LazyPatternArchiveCodec.Payload payload = new LazyPatternArchiveCodec.Payload();
        int capacity = capacity();
        payload.capacity = capacity;
        payload.includeSettings = false;
        payload.includeName = false;
        payload.name = "";
        payload.dimension = dimensionId();
        try {
            BlockPos pos = machine.getPos();
            payload.pos = pos == null ? 0L : pos.asLong();
        } catch (Throwable ignored) {}

        ItemStackTransfer inventory = inventory();
        if (inventory == null) {
            payload.slotCount = 0;
            payload.patternCount = 0;
            return payload;
        }
        int highest = -1;
        for (int i = 0; i < capacity; i++) {
            ItemStack stack;
            try {
                stack = inventory.getStackInSlot(i);
            } catch (Throwable failure) {

                continue;
            }
            if (stack == null || stack.isEmpty()) {
                continue;
            }
            payload.entries.add(
                new LazyPatternArchiveCodec.Entry(i, stack.copy(), null, null, null)
            );
            highest = i;
        }
        payload.slotCount = highest < 0 ? 0 : highest + 1;
        payload.patternCount = payload.entries.size();
        return payload;
    }

    private String dimensionId() {
        try {
            Level level = machine.getLevel();
            return level == null ? "" : level.dimension().location().toString();
        } catch (Throwable ignored) {
            return "";
        }
    }

    @Override
    public void writePattern(int slot, ItemStack stack) {
        InternalInventory terminal = terminalInventory();
        if (terminal == null) {
            throw new IllegalStateException(
                "gtlcore 原版样板总成的样板仓不可用（getTerminalPatternInventory() == null）"
            );
        }
        terminal.setItemDirect(slot, stack);
    }

    @Override
    public void writeRecipeType(int slot, int recipeType) {}

    @Override
    public void writeManualType(int slot, ResourceLocation typeId) {}

    @Override
    public boolean writeCatalyst(int slot, CompoundTag catalyst) {
        return false;
    }

    @Override
    public void writeSettings(CompoundTag settings) {}

    @Override
    public void writeName(String name) {}

    @Override
    public void growForBatchInsert(int count) {}

    @Override
    public void growToCapacity(int needed) {}

    @Override
    public void clearAll() {
        int capacity = capacity();
        if (capacity <= 0) {
            return;
        }
        InternalInventory terminal = terminalInventory();
        if (terminal == null) {
            throw new IllegalStateException(
                "gtlcore 原版样板总成的样板仓不可用（getTerminalPatternInventory() == null）"
            );
        }
        for (int i = 0; i < capacity; i++) {
            try {
                ItemStack current = terminal.getStackInSlot(i);
                if (current == null || current.isEmpty()) {
                    continue;
                }
                terminal.setItemDirect(i, ItemStack.EMPTY);
            } catch (Throwable failure) {

            }
        }
    }

    @Override
    public void afterBulkChange() {}
}
