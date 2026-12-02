package com.gtlmodular.common.machine.output;

import appeng.api.config.Actionable;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEKey;
import appeng.api.storage.MEStorage;

public final class AeStorageSink implements ProductFlusher.Sink<AEKey> {

    private final MEStorage storage;
    private final IActionSource source;

    public AeStorageSink(MEStorage storage, IActionSource source) {
        if (storage == null) {
            throw new IllegalArgumentException("storage 不能为 null");
        }
        if (source == null) {
            throw new IllegalArgumentException("source 不能为 null");
        }
        this.storage = storage;
        this.source = source;
    }

    @Override
    public long insert(AEKey key, long amount) {
        if (key == null || amount <= 0) {
            return 0;
        }
        return storage.insert(key, amount, Actionable.MODULATE, source);
    }
}
