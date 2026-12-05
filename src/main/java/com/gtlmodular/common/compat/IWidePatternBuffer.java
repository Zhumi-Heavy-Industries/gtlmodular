package com.gtlmodular.common.compat;

import appeng.api.stacks.AEKey;
import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;
import org.gtlcore.gtlcore.utils.datastructure.Int128;
import org.jetbrains.annotations.Nullable;

/**
 * 3.6 的 {@code com.gtladd.gtladditions.api.machine.IWidePatternBuffer} 的本地同名替身。
 *
 * <p>3.3-fix15 没有宽表库存显示协议（它随 3.6 的 Jade mixin 一起消失），
 * 本模组的宽表槽数据仍然保留，接口仅为保持内部读取口径与编译期类型安全。
 * 3.3 下没有任何外部消费者，实际是「数据在、显示协议不接」。
 */
public interface IWidePatternBuffer {

    Object2ObjectOpenHashMap<AEKey, Int128> widePending();

    @Nullable
    IWidePatternSlot wideSlot(int index);

    int wideSlotCount();
}
