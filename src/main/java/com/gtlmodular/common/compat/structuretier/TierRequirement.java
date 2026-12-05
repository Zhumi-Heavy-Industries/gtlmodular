package com.gtlmodular.common.compat.structuretier;

import java.util.List;

/** 3.6 {@code TierRequirement} 的本地替身。 */
public final class TierRequirement {

    private final List<TierCost> costs;

    public TierRequirement(List<TierCost> costs, List<?> conditions) {
        this.costs = costs;
    }

    public List<TierCost> getCosts() {
        return costs;
    }
}
