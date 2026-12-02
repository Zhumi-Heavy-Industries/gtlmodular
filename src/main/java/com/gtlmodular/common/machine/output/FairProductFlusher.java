package com.gtlmodular.common.machine.output;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class FairProductFlusher {

    private final ArrayDeque<Object> rotation = new ArrayDeque<>();

    @SuppressWarnings("unchecked")
    public <K> ProductFlusher.Result flush(
        ProductTable<K> table, ProductFlusher.Sink<K> sink, ProductFlusher.Budget budget
    ) {
        syncRotation(table);

        long amountLeft = budget.maxAmount();
        int attempted = 0;
        int flushedEntries = 0;
        long flushedAmount = 0;
        int candidates = Math.min(budget.maxEntries(), rotation.size());

        for (int i = 0; i < candidates && amountLeft > 0; i++) {
            K key = (K) rotation.pollFirst();
            if (key == null) {
                break;
            }
            long available = table.amount(key);
            if (available <= 0) {
                continue;
            }
            long want = Math.min(available, amountLeft);
            attempted++;
            long accepted = sink.insert(key, want);
            if (accepted < 0 || accepted > want) {
                throw new IllegalStateException(
                    "下游返回了非法接受量: key=" + key + " 请求=" + want + " 接受=" + accepted
                );
            }
            if (accepted > 0) {
                table.subtract(key, accepted);
                amountLeft -= accepted;
                flushedAmount += accepted;
                flushedEntries++;
            }
            if (table.amount(key) > 0) {
                rotation.addLast(key);
            }
            if (accepted < want) {
                break;
            }
        }

        return new ProductFlusher.Result(
            attempted, flushedEntries, flushedAmount, !table.isEmpty()
        );
    }

    private <K> void syncRotation(ProductTable<K> table) {
        if (table.isEmpty()) {
            rotation.clear();
            return;
        }
        List<ProductTable.Entry<K>> entries = table.snapshot();
        Set<K> present = new HashSet<>(entries.size());
        for (ProductTable.Entry<K> entry : entries) {
            present.add(entry.key());
        }
        rotation.removeIf(key -> !present.contains(key));
        Set<Object> queued = new HashSet<>(rotation);
        for (ProductTable.Entry<K> entry : entries) {
            if (queued.add(entry.key())) {
                rotation.addLast(entry.key());
            }
        }
    }

    public int queueSize() {
        return rotation.size();
    }
}
