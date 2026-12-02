package com.gtlmodular.common.machine.output;

import it.unimi.dsi.fastutil.objects.Object2LongLinkedOpenHashMap;

import java.util.ArrayList;
import java.util.List;

public final class ProductTable<K> {

    private final Object2LongLinkedOpenHashMap<K> amounts = new Object2LongLinkedOpenHashMap<>();
    private final Object2LongLinkedOpenHashMap<K> overflow = new Object2LongLinkedOpenHashMap<>();
    private final Capacity capacity;

    public record Entry<K>(K key, long amount) {}

    public record Capacity(int maxEntries, long maxAmount) {

        public Capacity {
            if (maxEntries <= 0) {
                throw new IllegalArgumentException("maxEntries 必须为正");
            }
            if (maxAmount <= 0) {
                throw new IllegalArgumentException("maxAmount 必须为正");
            }
        }
    }

    public ProductTable() {
        this(null);
    }

    public ProductTable(Capacity capacity) {
        this.capacity = capacity;
    }

    public long add(K key, long amount) {
        if (key == null) {
            throw new IllegalArgumentException("产物 key 不能为 null");
        }
        if (amount <= 0) {
            return 0;
        }
        long current = amounts.getLong(key);
        if (capacity != null) {
            if (current == 0 && amounts.size() >= capacity.maxEntries()) {
                return 0;
            }
            long roomByCapacity = capacity.maxAmount() - current;
            if (roomByCapacity <= 0) {
                return 0;
            }
            amount = Math.min(amount, roomByCapacity);
            if (amount <= 0) {
                return 0;
            }
        }
        long room = Long.MAX_VALUE - current;
        if (amount > room) {
            if (room > 0) {
                amounts.put(key, Long.MAX_VALUE);
            }
            overflow.addTo(key, amount - room);
            return amount;
        }
        amounts.addTo(key, amount);
        return amount;
    }

    public long amount(K key) {
        return amounts.getLong(key);
    }

    public long overflow(K key) {
        return overflow.getLong(key);
    }

    public boolean isSaturated(K key) {
        return overflow.getLong(key) > 0;
    }

    public boolean isEmpty() {
        return amounts.isEmpty();
    }

    public int size() {
        return amounts.size();
    }

    public boolean isFull() {
        return capacity != null && amounts.size() >= capacity.maxEntries();
    }

    public Capacity capacity() {
        return capacity;
    }

    public List<Entry<K>> snapshot() {
        return peek(Integer.MAX_VALUE);
    }

    /** 从存档恢复一条记录；数量必须非负，溢出单独记。 */
    public void restore(K key, long amount, long overflow) {
        if (key == null) {
            throw new IllegalArgumentException("产物 key 不能为 null");
        }
        if (amount < 0 || overflow < 0) {
            throw new IllegalArgumentException("恢复的数量不能为负: " + amount + "/" + overflow);
        }
        if (amount > 0) {
            amounts.put(key, amount);
        }
        if (overflow > 0) {
            this.overflow.put(key, overflow);
        }
    }

    public List<Entry<K>> peek(int maxEntries) {
        if (maxEntries <= 0 || amounts.isEmpty()) {
            return List.of();
        }
        List<Entry<K>> result = new ArrayList<>(Math.min(maxEntries, amounts.size()));
        for (var it = amounts.object2LongEntrySet().fastIterator(); it.hasNext();) {
            if (result.size() >= maxEntries) {
                break;
            }
            var entry = it.next();
            result.add(new Entry<>(entry.getKey(), entry.getLongValue()));
        }
        return result;
    }

    public void subtract(K key, long amount) {
        if (amount <= 0) {
            return;
        }
        long current = amounts.getLong(key);
        if (amount > current) {
            throw new IllegalStateException(
                "扣减超过待刷数量: key=" + key + " 现有=" + current + " 扣减=" + amount
            );
        }
        long left = current - amount;
        if (left == 0) {
            amounts.removeLong(key);
        } else {
            amounts.put(key, left);
        }
    }

    public void clear() {
        amounts.clear();
        overflow.clear();
    }
}
