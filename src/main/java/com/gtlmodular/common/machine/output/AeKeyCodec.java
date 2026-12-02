package com.gtlmodular.common.machine.output;

import net.minecraft.nbt.CompoundTag;

import appeng.api.stacks.AEKey;

public final class AeKeyCodec implements ProductTablePersistence.KeyCodec<AEKey> {

    public static final AeKeyCodec INSTANCE = new AeKeyCodec();

    private AeKeyCodec() {}

    @Override
    public CompoundTag write(AEKey key) {
        return key.toTagGeneric();
    }

    @Override
    public AEKey read(CompoundTag tag) {
        try {
            return AEKey.fromTagGeneric(tag);
        } catch (RuntimeException exception) {
            return null;
        }
    }
}
