package com.gtlmodular.common.machine.requester;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;

import com.lowdragmc.lowdraglib.syncdata.IContentChangeAware;
import com.lowdragmc.lowdraglib.syncdata.ITagSerializable;

import java.util.function.IntFunction;

public final class RequesterSlots implements ITagSerializable<CompoundTag>, IContentChangeAware {

    private final RequesterSlot[] slots;
    private Runnable onContentsChanged = () -> {};

    public RequesterSlots(int size) {
        this.slots = new RequesterSlot[size];
        for (int i = 0; i < size; i++) {
            slots[i] = new RequesterSlot(null, 0L, 0L);
        }
    }

    public int size() {
        return slots.length;
    }

    public RequesterSlot slot(int index) {
        return index >= 0 && index < slots.length ? slots[index] : RequesterSlot.EMPTY;
    }

    public RequesterSlot[] raw() {
        return slots;
    }

    public boolean mutate(int index, IntFunction<Boolean> action) {
        if (index < 0 || index >= slots.length) return false;
        if (!Boolean.TRUE.equals(action.apply(index))) return false;
        markDirty();
        return true;
    }

    /** 静默写入（引擎刷新 stock 用）：不标脏，避免每轮轮询都触发存档。 */
    public void setStockSilently(int index, long stock) {
        if (index >= 0 && index < slots.length) {
            slots[index].setStock(stock);
        }
    }

    public int configuredCount() {
        int n = 0;
        for (RequesterSlot slot : slots) {
            if (!slot.isEmpty()) n++;
        }
        return n;
    }

    public void clearAll() {
        boolean any = false;
        for (RequesterSlot slot : slots) {
            if (!slot.isEmpty()) {
                slot.setKey(null);
                any = true;
            }
        }
        if (any) markDirty();
    }

    public void markDirty() {
        if (onContentsChanged != null) onContentsChanged.run();
    }

    @Override
    public Runnable getOnContentsChanged() {
        return onContentsChanged;
    }

    @Override
    public void setOnContentsChanged(Runnable onContentsChanged) {
        this.onContentsChanged = onContentsChanged;
    }

    @Override
    public CompoundTag serializeNBT() {
        CompoundTag tag = new CompoundTag();
        tag.put("List", RequesterSlot.writeList(slots));
        tag.putBoolean("LayoutV2", true);
        return tag;
    }

    @Override
    public void deserializeNBT(CompoundTag tag) {
        if (tag == null) return;
        ListTag list = tag.contains("List") ? tag.getList("List", Tag.TAG_COMPOUND) : null;
        boolean legacy = !tag.getBoolean("LayoutV2");
        RequesterSlot.readList(list, slots, legacy);
    }
}
