package com.gtlmodular.common.item.terminal;

import net.minecraft.server.level.ServerPlayer;

import appeng.api.stacks.AEKey;
import appeng.api.stacks.GenericStack;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class TerminalMaterialRequest {

    private static final ShanhaiTerminalMaterialService MATERIALS = new ShanhaiTerminalMaterialService();

    private final ShanhaiStructurePlan plan;
    private final Map<AEKey, Long> shortages;
    private final List<GenericStack> inputs;
    private final long totalAmount;

    private TerminalMaterialRequest(ShanhaiStructurePlan plan, Map<AEKey, Long> shortages) {
        this.plan = plan;
        // 处理样板输入必须“每个 key 一条”：同一个 AEKey 分裂成多个 GenericStack 时，
        Map<AEKey, Long> merged = new LinkedHashMap<>();
        for (Map.Entry<AEKey, Long> entry : shortages.entrySet()) {
            if (entry.getKey() == null || entry.getValue() == null || entry.getValue() <= 0)
                continue;
            merged.merge(
                entry.getKey(),
                entry.getValue(),
                (left, right) -> Math.min(Long.MAX_VALUE, left + right)
            );
        }
        this.shortages = Collections.unmodifiableMap(merged);
        List<GenericStack> list = new ArrayList<>(merged.size());
        long total = 0L;
        for (Map.Entry<AEKey, Long> entry : merged.entrySet()) {
            list.add(new GenericStack(entry.getKey(), entry.getValue()));
            total = Math.min(Long.MAX_VALUE, total + Math.max(0L, entry.getValue()));
        }
        this.inputs = Collections.unmodifiableList(list);
        this.totalAmount = total;
    }

    public static TerminalMaterialRequest create(
        ServerPlayer player, ShanhaiStructurePlan plan, ShanhaiTerminalAeBinding.Context ae
    ) {
        return new TerminalMaterialRequest(plan, MATERIALS.shortages(plan, player, ae));
    }

    public ShanhaiStructurePlan plan() {
        return plan;
    }

    public Map<AEKey, Long> shortages() {
        return shortages;
    }

    public List<GenericStack> inputs() {
        return inputs;
    }

    public long totalAmount() {
        return totalAmount;
    }

    public int kindCount() {
        return shortages.size();
    }

    public boolean isEmpty() {
        return shortages.isEmpty();
    }
}
