package com.gtlmodular.common.machine.output;

import it.unimi.dsi.fastutil.objects.Object2ObjectLinkedOpenHashMap;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

public final class MEOutputBuffer<K, S> {

    public interface Codec<K, S> {

        K keyOf(S value);

        long amountOf(S value);

        S withAmount(S value, long amount);
    }

    public record AcceptResult<S>(List<S> remainder, List<S> filtered) {

        public boolean fullyAccepted() {
            return remainder.isEmpty();
        }
    }

    private final PendingProducts<K> pending;
    private final Codec<K, S> codec;
    private final FairPendingFlusher<K> flusher = new FairPendingFlusher<>();
    private final Predicate<S> allowed;
    private final Object2ObjectLinkedOpenHashMap<K, S> templates = new Object2ObjectLinkedOpenHashMap<>();

    public MEOutputBuffer(PendingProducts<K> pending, Codec<K, S> codec, Predicate<S> allowed) {
        if (pending == null || codec == null) {
            throw new IllegalArgumentException("pending / codec 不能为 null");
        }
        this.pending = pending;
        this.codec = codec;
        this.allowed = allowed == null ? value -> true : allowed;
    }

    public AcceptResult<S> accept(List<S> contents, boolean simulate) {
        List<S> remainder = new ArrayList<>();
        List<S> filtered = new ArrayList<>();
        if (contents == null) {
            return new AcceptResult<>(remainder, filtered);
        }
        for (S value : contents) {
            if (value == null) {
                continue;
            }
            long amount = codec.amountOf(value);
            if (amount <= 0) {
                continue;
            }
            if (!allowed.test(value)) {
                filtered.add(value);
                continue;
            }
            K key = codec.keyOf(value);
            if (!simulate) {
                templates.putIfAbsent(key, value);
            }
            Int128 accepted = simulate ? pending.simulateAccept(key, Int128.of(amount)) :
                pending.accept(key, Int128.of(amount));
            long acceptedLong = accepted.toLongClamped();
            long left = amount - acceptedLong;
            if (left > 0) {
                remainder.add(codec.withAmount(value, left));
            }
        }
        return new AcceptResult<>(remainder, filtered);
    }

    public FairPendingFlusher.Result flush(
        FairPendingFlusher.Sink<K> sink, FairPendingFlusher.Budget budget, boolean simulate
    ) {
        return flusher.flush(pending, sink, budget, simulate);
    }

    public List<S> drainRemainders() {
        List<S> out = new ArrayList<>();
        for (K key : pending.keys()) {
            Int128 amount = pending.amount(key);
            if (amount.isZero()) {
                continue;
            }
            S template = templates.get(key);
            if (template == null) {
                continue;
            }
            if (amount.exceedsLong()) {
                throw new IllegalStateException("单 key 余量超过 long，需分片交付: " + key);
            }
            long chunk = amount.low();
            pending.drain(key, chunk);
            out.add(codec.withAmount(template, chunk));
        }
        templates.keySet().removeIf(key -> pending.amount(key).isZero());
        return out;
    }

    public Int128 pendingAmount() {
        return pending.total();
    }

    public int pendingEntries() {
        return pending.size();
    }

    public boolean hasPending() {
        return !pending.isEmpty();
    }
}
