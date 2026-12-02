package com.gtlmodular.common.machine.output;

import appeng.api.networking.IGridNode;
import appeng.api.networking.ticking.IGridTickable;
import appeng.api.networking.ticking.TickRateModulation;
import appeng.api.networking.ticking.TickingRequest;
import appeng.api.stacks.AEKey;

import java.util.function.LongSupplier;
import java.util.function.Supplier;

public final class ProductFlushTicker implements IGridTickable {

    private final ProductTable<AEKey> table;
    private final Supplier<ProductFlusher.Sink<AEKey>> sink;
    private final LongSupplier gameTime;
    private final ProductFlusher.Budget budget;
    private final FlushBackoff backoff = new FlushBackoff();

    public ProductFlushTicker(
        ProductTable<AEKey> table,
        Supplier<ProductFlusher.Sink<AEKey>> sink,
        LongSupplier gameTime,
        ProductFlusher.Budget budget
    ) {
        if (table == null || sink == null || gameTime == null || budget == null) {
            throw new IllegalArgumentException("ProductFlushTicker 的参数不能为 null");
        }
        this.table = table;
        this.sink = sink;
        this.gameTime = gameTime;
        this.budget = budget;
    }

    @Override
    public TickingRequest getTickingRequest(IGridNode node) {
        return new TickingRequest(2, 40, table.isEmpty(), true);
    }

    @Override
    public TickRateModulation tickingRequest(IGridNode node, int ticksSinceLastCall) {
        if (table.isEmpty()) {
            return TickRateModulation.SLEEP;
        }
        long now = gameTime.getAsLong();
        if (!backoff.shouldAttempt(now)) {
            return TickRateModulation.IDLE;
        }
        ProductFlusher.Sink<AEKey> currentSink = sink.get();
        if (currentSink == null) {
            backoff.onFailure(now);
            return TickRateModulation.SLOWER;
        }
        ProductFlusher.Result result = ProductFlusher.flush(table, currentSink, budget);
        if (result.flushedAmount() > 0) {
            backoff.onSuccess();
            return result.hasLeftover() ? TickRateModulation.SAME : TickRateModulation.IDLE;
        }
        backoff.onFailure(now);
        return TickRateModulation.SLOWER;
    }
}
