package com.gtlmodular.common.machine.requester;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;

import appeng.api.stacks.AEKey;
import appeng.api.stacks.GenericStack;
import com.lowdragmc.lowdraglib.syncdata.ITagSerializable;
import org.jetbrains.annotations.Nullable;

import java.util.Objects;

public final class RequesterSlot implements ITagSerializable<CompoundTag> {

    /** 空槽（不可变，避免共享可变对象被误改）。 */
    public static final RequesterSlot EMPTY = new RequesterSlot(null, 0L, 0L);

    public static final long MAX_AMOUNT = 9_200_000_000_000_000_000L;

    public static final long BUCKET_VOLUME = 1000L;

    @Nullable
    private AEKey key;
    private long target;
    private long batch;
    private long stock;

    public RequesterSlot(@Nullable AEKey key, long target, long batch) {
        this.key = key;
        this.target = clamp(target);
        this.batch = clamp(batch);
    }

    public static RequesterSlot of(@Nullable GenericStack stack) {
        if (stack == null) return EMPTY;
        return new RequesterSlot(stack.what(), stack.amount(), 0L);
    }

    public static long clamp(long value) {
        if (value <= 0L) return 0L;
        return Math.min(value, MAX_AMOUNT);
    }

    @Nullable
    public AEKey key() {
        return key;
    }

    public boolean isEmpty() {
        return key == null;
    }

    public long target() {
        return target;
    }

    public long batch() {
        return batch;
    }

    public long stock() {
        return stock;
    }

    public boolean setKey(@Nullable AEKey newKey) {
        if (newKey == null) {
            boolean changed = key != null;
            key = null;
            target = 0L;
            batch = 0L;
            stock = 0L;
            return changed;
        }
        if (newKey.equals(key)) return false;
        boolean typeChanged = key != null && !key.getClass().equals(newKey.getClass());
        key = newKey;
        if (typeChanged) batch = 0L;
        stock = 0L;
        return true;
    }

    public boolean accept(@Nullable GenericStack stack) {
        if (stack == null) return setKey(null);
        boolean changed = setKey(stack.what());
        if (target != stack.amount()) {
            target = clamp(stack.amount());
            changed = true;
        }
        return changed;
    }

    public boolean setTarget(long value) {
        long next = clamp(value);
        if (next == target) return false;
        target = next;
        return true;
    }

    public boolean setBatch(long value) {
        long next = clamp(value);
        if (next == batch) return false;
        batch = next;
        return true;
    }

    public boolean setStock(long value) {
        long next = Math.max(0L, Math.min(value, MAX_AMOUNT));
        if (next == stock) return false;
        stock = next;
        return true;
    }

    public long effectiveBatch(int fallback) {
        return batch > 0L ? batch : Math.max(1, fallback);
    }

    public GenericStack configStack() {
        return key == null ? null : new GenericStack(key, target);
    }

    public GenericStack stockStack() {
        return key == null || stock <= 0L ? null : new GenericStack(key, stock);
    }

    /** 用于同步比对的不可变快照（stock 也参与，因为界面要显示它）。 */
    public RequesterSlot snapshot() {
        return copy();
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof RequesterSlot other)) return false;
        if (target != other.target || batch != other.batch || stock != other.stock) return false;
        if (key == null) return other.key == null;
        return key.equals(other.key);
    }

    @Override
    public int hashCode() {
        return Objects.hash(key, target, batch, stock);
    }

    public RequesterSlot copy() {
        RequesterSlot copy = new RequesterSlot(key, target, batch);
        copy.stock = stock;
        return copy;
    }

    @Override
    public CompoundTag serializeNBT() {
        CompoundTag tag = new CompoundTag();
        if (key != null) {
            tag.put("Key", key.toTagGeneric());
            tag.putLong("Target", target);
            tag.putLong("Batch", batch);
            tag.putLong("Stock", stock);
        }
        return tag;
    }

    @Override
    public void deserializeNBT(CompoundTag tag) {
        if (tag == null || tag.isEmpty()) {
            key = null;
            target = 0L;
            batch = 0L;
            stock = 0L;
            return;
        }
        AEKey parsed = tag.contains("Key") ? AEKey.fromTagGeneric(tag.getCompound("Key")) : null;
        key = parsed;
        target = clamp(tag.getLong("Target"));
        batch = clamp(tag.getLong("Batch"));
        stock = Math.max(0L, tag.getLong("Stock"));
    }

    public static ListTag writeList(RequesterSlot[] slots) {
        ListTag list = new ListTag();
        for (int i = 0; i < slots.length; i++) {
            RequesterSlot slot = slots[i];
            CompoundTag tag = slot == null ? new CompoundTag() : slot.serializeNBT();
            tag.putInt("Slot", i);
            list.add(tag);
        }
        return list;
    }

    public static void readList(ListTag list, RequesterSlot[] slots, boolean legacyLayout) {
        for (int i = 0; i < slots.length; i++) {
            slots[i] = new RequesterSlot(null, 0L, 0L);
        }
        if (list == null) return;
        for (int i = 0; i < list.size(); i++) {
            Tag element = list.get(i);
            if (!(element instanceof CompoundTag tag)) continue;
            int index = tag.getInt("Slot");
            int mapped = legacyLayout ? mapLegacyIndex(index) : index;
            if (mapped < 0 || mapped >= slots.length) continue;
            RequesterSlot slot = new RequesterSlot(null, 0L, 0L);
            slot.deserializeNBT(tag);
            slots[mapped] = slot;
        }
    }

    private static int mapLegacyIndex(int oldIndex) {
        return oldIndex >= 0 && oldIndex < MAX_LEGACY_SLOT_COUNT ? oldIndex : -1;
    }

    static final int MAX_LEGACY_SLOT_COUNT = 64;
}
