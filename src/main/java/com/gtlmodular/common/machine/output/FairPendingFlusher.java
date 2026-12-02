package com.gtlmodular.common.machine.output;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class FairPendingFlusher<K> {

    /** 下游写入与模拟；simulate 必须反映真实可用量，不能默认全收。 */
    public interface Sink<K> {

        long insert(K key, long amount);

        long simulate(K key, long amount);
    }

    public record Budget(int maxKeys, long maxAmountPerKey) {

        public Budget {
            if (maxKeys <= 0) {
                throw new IllegalArgumentException("maxKeys 必须为正");
            }
            if (maxAmountPerKey <= 0) {
                throw new IllegalArgumentException("maxAmountPerKey 必须为正");
            }
        }
    }

    public record Result(int triedKeys, int movedKeys, Int128 moved, boolean hasPending) {}

    private final ArrayDeque<K> rotation = new ArrayDeque<>();

    public Result flush(PendingProducts<K> pending, Sink<K> sink, Budget budget, boolean simulate) {
        syncRotation(pending);
        Int128 moved = Int128.ZERO;
        int tried = 0;
        int movedKeys = 0;
        int candidates = Math.min(budget.maxKeys(), rotation.size());

        for (int i = 0; i < candidates; i++) {
            K key = rotation.pollFirst();
            if (key == null) {
                break;
            }
            Int128 amount = pending.amount(key);
            if (amount.isZero()) {
                continue;
            }
            long chunk = Math.min(amount.toLongClamped(), budget.maxAmountPerKey());
            if (chunk <= 0) {
                rotation.addLast(key);
                break;
            }
            tried++;
            long accepted = simulate ? sink.simulate(key, chunk) : sink.insert(key, chunk);
            if (accepted < 0 || accepted > chunk) {
                throw new IllegalStateException(
                    "下游返回了非法接受量: key=" + key + " 请求=" + chunk + " 接受=" + accepted
                );
            }
            if (accepted > 0) {
                if (!simulate) {
                    pending.drain(key, accepted);
                }
                moved = moved.add(Int128.of(accepted));
                movedKeys++;
            }
            if (pending.amount(key).isZero()) {
                continue;
            }
            rotation.addLast(key);
            if (accepted < chunk) {
                break;
            }
        }

        if (simulate) {
            syncRotation(pending);
        }
        return new Result(tried, movedKeys, moved, !pending.isEmpty());
    }

    public int queueSize() {
        return rotation.size();
    }

    private void syncRotation(PendingProducts<K> pending) {
        if (pending.isEmpty()) {
            rotation.clear();
            return;
        }
        List<K> keys = pending.keys();
        Set<K> present = new HashSet<>(keys.size());
        for (K key : keys) {
            present.add(key);
        }
        rotation.removeIf(key -> !present.contains(key));
        Set<K> queued = new HashSet<>(rotation);
        for (K key : keys) {
            if (queued.add(key)) {
                rotation.addLast(key);
            }
        }
    }
}
