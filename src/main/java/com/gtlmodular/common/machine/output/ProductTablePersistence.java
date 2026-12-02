package com.gtlmodular.common.machine.output;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;

public final class ProductTablePersistence {

    public static final int VERSION = 1;

    static final String TAG_VERSION = "v";
    static final String TAG_ENTRIES = "e";
    static final String TAG_KEY = "k";
    static final String TAG_AMOUNT = "n";
    static final String TAG_OVERFLOW = "o";

    public interface KeyCodec<K> {

        CompoundTag write(K key);

        K read(CompoundTag tag);
    }

    private ProductTablePersistence() {}

    public static <K> CompoundTag save(ProductTable<K> table, KeyCodec<K> codec) {
        CompoundTag root = new CompoundTag();
        root.putInt(TAG_VERSION, VERSION);
        ListTag entries = new ListTag();
        for (ProductTable.Entry<K> entry : table.snapshot()) {
            CompoundTag item = new CompoundTag();
            item.put(TAG_KEY, codec.write(entry.key()));
            item.putLong(TAG_AMOUNT, entry.amount());
            long overflow = table.overflow(entry.key());
            if (overflow > 0) {
                item.putLong(TAG_OVERFLOW, overflow);
            }
            entries.add(item);
        }
        root.put(TAG_ENTRIES, entries);
        return root;
    }

    public static <K> boolean load(ProductTable<K> table, CompoundTag root, KeyCodec<K> codec) {
        table.clear();
        int version = root.contains(TAG_VERSION) ? root.getInt(TAG_VERSION) : -1;
        if (version != VERSION) {
            return false;
        }
        ListTag entries = root.getList(TAG_ENTRIES, Tag.TAG_COMPOUND);
        for (int i = 0; i < entries.size(); i++) {
            CompoundTag item = entries.getCompound(i);
            K key = codec.read(item.getCompound(TAG_KEY));
            if (key == null) {
                continue;
            }
            long amount = item.getLong(TAG_AMOUNT);
            long overflow = item.getLong(TAG_OVERFLOW);
            if (amount < 0 || overflow < 0) {
                table.clear();
                return false;
            }
            table.restore(key, amount, overflow);
        }
        return true;
    }
}
