package com.gtlmodular.common.machine.output;

import it.unimi.dsi.fastutil.objects.Object2ObjectLinkedOpenHashMap;

import java.util.ArrayList;
import java.util.List;

public final class PendingProducts<K> {

    public record Capacity(int maxEntries, Int128 maxPerKey, Int128 maxTotal) {

        public Capacity {
            if (maxEntries <= 0) {
                throw new IllegalArgumentException("maxEntries 必须为正");
            }
            if (maxPerKey == null || maxPerKey.isZero()) {
                throw new IllegalArgumentException("maxPerKey 必须为正");
            }
            if (maxTotal == null || maxTotal.isZero()) {
                throw new IllegalArgumentException("maxTotal 必须为正");
            }
        }
    }

    private final Object2ObjectLinkedOpenHashMap<K, Int128> pending = new Object2ObjectLinkedOpenHashMap<>();
    private final Capacity capacity;
    private Int128 total = Int128.ZERO;

    public PendingProducts(Capacity capacity) {
        if (capacity == null) {
            throw new IllegalArgumentException("pending 必须有界");
        }
        this.capacity = capacity;
    }

    public Int128 simulateAccept(K key, Int128 amount) {
        if (amount == null || amount.isZero()) {
            return Int128.ZERO;
        }
        Int128 room = roomFor(key);
        return amount.compareTo(room) < 0 ? amount : room;
    }

    public Int128 accept(K key, Int128 amount) {
        if (key == null) {
            throw new IllegalArgumentException("key 不能为 null");
        }
        Int128 accepted = simulateAccept(key, amount);
        if (accepted.isZero()) {
            return Int128.ZERO;
        }
        Int128 current = pending.getOrDefault(key, Int128.ZERO);
        pending.put(key, current.add(accepted));
        total = total.add(accepted);
        return accepted;
    }

    public long acceptLong(K key, long amount) {
        Int128 accepted = accept(key, Int128.of(amount));
        return accepted.exceedsLong() ? Long.MAX_VALUE : accepted.low();
    }

    public long drain(K key, long wanted) {
        if (wanted <= 0) {
            return 0;
        }
        Int128 current = pending.get(key);
        if (current == null || current.isZero()) {
            return 0;
        }
        long chunk = Math.min(wanted, current.toLongClamped());
        if (chunk <= 0) {
            return 0;
        }
        Int128 rest = current.subtract(Int128.of(chunk));
        if (rest.isZero()) {
            pending.remove(key);
        } else {
            pending.put(key, rest);
        }
        total = total.subtract(Int128.of(chunk));
        return chunk;
    }

    public Int128 amount(K key) {
        return pending.getOrDefault(key, Int128.ZERO);
    }

    public Int128 total() {
        return total;
    }

    public boolean isEmpty() {
        return pending.isEmpty();
    }

    public int size() {
        return pending.size();
    }

    public Capacity capacity() {
        return capacity;
    }

    public List<K> keys() {
        return new ArrayList<>(pending.keySet());
    }

    public void clear() {
        pending.clear();
        total = Int128.ZERO;
    }

    private Int128 roomFor(K key) {
        Int128 current = pending.getOrDefault(key, Int128.ZERO);
        Int128 perKeyRoom = capacity.maxPerKey()
            .subtract(
                current.compareTo(capacity.maxPerKey()) < 0 ? current : capacity.maxPerKey()
            );
        Int128 totalRoom = capacity.maxTotal()
            .subtract(
                total.compareTo(capacity.maxTotal()) < 0 ? total : capacity.maxTotal()
            );
        if (current.isZero() && pending.size() >= capacity.maxEntries()) {
            return Int128.ZERO;
        }
        return perKeyRoom.compareTo(totalRoom) < 0 ? perKeyRoom : totalRoom;
    }
}
