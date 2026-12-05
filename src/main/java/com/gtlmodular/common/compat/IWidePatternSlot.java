package com.gtlmodular.common.compat;

import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.KeyCounter;
import it.unimi.dsi.fastutil.objects.Object2LongMap;
import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;
import org.gtlcore.gtlcore.utils.datastructure.Int128;

/**
 * 3.6 的 {@code com.gtladd.gtladditions.api.machine.IWidePatternSlot} 的本地同名替身。
 *
 * @see IWidePatternBuffer
 */
public interface IWidePatternSlot {

    Object2ObjectOpenHashMap<AEKey, Int128> wideInputs();

    boolean canPushWide(KeyCounter[] counters);

    Object2LongMap<AEItemKey> catalystItems();

    Object2LongMap<AEFluidKey> catalystFluids();
}
