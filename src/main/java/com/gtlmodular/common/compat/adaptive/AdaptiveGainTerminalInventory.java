package com.gtlmodular.common.compat.adaptive;

import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.machine.trait.MachineTrait;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;

import com.lowdragmc.lowdraglib.misc.ItemStackTransfer;
import com.lowdragmc.lowdraglib.syncdata.annotation.Persisted;
import com.lowdragmc.lowdraglib.syncdata.field.ManagedFieldHolder;

public final class AdaptiveGainTerminalInventory extends MachineTrait {

    private static final ManagedFieldHolder FIELDS = new ManagedFieldHolder(AdaptiveGainTerminalInventory.class);
    private static final AdaptiveGainHatchKind[] KINDS = AdaptiveGainHatchKind.values();

    @Persisted
    private final ItemStackTransfer gtlmodularAdaptiveGainHatches = new ItemStackTransfer(KINDS.length) {

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return KINDS[slot].stackTier(stack) >= 0;
        }
    };

    public AdaptiveGainTerminalInventory(MetaMachine machine) {
        super(machine);
        gtlmodularAdaptiveGainHatches.setOnContentsChanged(machine::markDirty);
        // MachineTrait 只注册生命周期回调，持久化和同步字段走方块实体的存储。
        var rootStorage = machine.getHolder().getRootStorage();
        if (rootStorage != null) {
            rootStorage.attach(getSyncStorage());
        }
    }

    @Override
    public ManagedFieldHolder getFieldHolder() {
        return FIELDS;
    }

    public void writeTiers(CompoundTag data) {
        for (AdaptiveGainHatchKind kind : KINDS) {
            data.putInt(kind.dataKey(), kind.activeTier(gtlmodularAdaptiveGainHatches.getStackInSlot(kind.ordinal())));
        }
    }

    public void dropContents() {
        if (machine.getLevel() instanceof ServerLevel level) {
            BlockPos pos = machine.getPos();
            for (AdaptiveGainHatchKind kind : KINDS) {
                int slot = kind.ordinal();
                ItemStack stack = gtlmodularAdaptiveGainHatches.getStackInSlot(slot);
                if (!stack.isEmpty()) {
                    gtlmodularAdaptiveGainHatches.setStackInSlot(slot, ItemStack.EMPTY);
                    Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), stack);
                }
            }
        }
    }

    ItemStackTransfer templates() {
        return gtlmodularAdaptiveGainHatches;
    }
}
