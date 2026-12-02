package com.gtlmodular.common.machine.output;

import java.util.List;

public final class ProductFlusher {

    private ProductFlusher() {}

    public record Budget(int maxEntries, long maxAmount) {

        public Budget {
            if (maxEntries <= 0) {
                throw new IllegalArgumentException("maxEntries 必须为正");
            }
            if (maxAmount <= 0) {
                throw new IllegalArgumentException("maxAmount 必须为正");
            }
        }
    }

    public record Result(
        int attempted, int flushedEntries, long flushedAmount, boolean hasLeftover
    ) {}

    @FunctionalInterface
    public interface Sink<K> {

        long insert(K key, long amount);
    }

    public static <K> Result flush(ProductTable<K> table, Sink<K> sink, Budget budget) {
        List<ProductTable.Entry<K>> batch = table.peek(budget.maxEntries());
        long amountLeft = budget.maxAmount();
        int attempted = 0;
        int flushedEntries = 0;
        long flushedAmount = 0;

        for (ProductTable.Entry<K> entry : batch) {
            if (amountLeft <= 0) {
                break;
            }
            long want = Math.min(entry.amount(), amountLeft);
            attempted++;
            long accepted = sink.insert(entry.key(), want);
            if (accepted < 0 || accepted > want) {
                throw new IllegalStateException(
                    "下游返回了非法接受量: key=" + entry.key() + " 请求=" + want + " 接受=" + accepted
                );
            }
            if (accepted > 0) {
                table.subtract(entry.key(), accepted);
                amountLeft -= accepted;
                flushedAmount += accepted;
                flushedEntries++;
            }
            if (accepted < want) {
                break;
            }
        }

        return new Result(attempted, flushedEntries, flushedAmount, !table.isEmpty());
    }
}
