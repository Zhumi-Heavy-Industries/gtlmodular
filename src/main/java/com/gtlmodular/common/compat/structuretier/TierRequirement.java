package com.gtlmodular.common.compat.structuretier;

import java.util.List;

/**
 * 升到某一级的全部要求。
 *
 * <p>两种升级方式由 {@link #getCosts()} 是否为空区分：
 * <ul>
 *   <li><b>直接升级</b>：costs 为空 —— 玩家点一下就解锁，不扣任何材料；</li>
 *   <li><b>提交材料</b>：costs 非空 —— 按清单从背包扣，付不清则部分付款、等级不动。</li>
 * </ul>
 *
 * <p>「直接升级」不是「忘了填成本」：机器必须显式用 {@link #free()} 构造，
 * 这样 UI 能把两者显示成不同的操作，而不是都画成空清单。
 */
public final class TierRequirement {

    private static final TierRequirement FREE = new TierRequirement(List.of(), List.of());

    private final List<TierCost> costs;

    public TierRequirement(List<TierCost> costs, List<?> conditions) {
        this.costs = costs == null ? List.of() : List.copyOf(costs);
    }

    /** 直接升级：不需要提交任何材料。 */
    public static TierRequirement free() {
        return FREE;
    }

    public List<TierCost> getCosts() {
        return costs;
    }

    /** 是否为「直接升级」（不收材料）。 */
    public boolean isFree() {
        return costs.isEmpty();
    }
}
