package com.gtlmodular.common.machine;

import net.minecraft.world.level.Level;

import appeng.api.crafting.IPatternDetails;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.GenericStack;
import appeng.api.stacks.KeyCounter;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

public final class PatternCatalystFilter implements IPatternDetails {

    private final IPatternDetails delegate;

    private final IInput[] filteredInputs;

    @Nullable
    private final int[] keptIndices;

    private PatternCatalystFilter(
        IPatternDetails delegate,
        IInput[] filteredInputs,
        @Nullable int[] keptIndices
    ) {
        this.delegate = delegate;
        this.filteredInputs = filteredInputs;
        this.keptIndices = keptIndices;
    }

    public static IPatternDetails wrap(
        IPatternDetails delegate, Set<AEKey> catalystKeys, Level level
    ) {
        if (delegate == null || catalystKeys == null || catalystKeys.isEmpty()) {
            return delegate;
        }
        IInput[] originals;
        try {
            originals = delegate.getInputs();
        } catch (Throwable ignored) {
            return delegate;
        }
        if (originals == null || originals.length == 0) {
            return delegate;
        }
        List<IInput> kept = new ArrayList<>(originals.length);
        List<Integer> keptIndexList = new ArrayList<>(originals.length);
        for (int i = 0; i < originals.length; i++) {
            IInput input = originals[i];
            if (input != null && isCatalystInput(input, catalystKeys, level)) {
                continue;
            }
            kept.add(input);
            keptIndexList.add(i);
        }
        if (kept.size() == originals.length) {
            return delegate;
        }
        int[] indices = new int[keptIndexList.size()];
        for (int i = 0; i < indices.length; i++) {
            indices[i] = keptIndexList.get(i);
        }
        return new PatternCatalystFilter(delegate, kept.toArray(IInput[]::new), indices);
    }

    private static boolean isCatalystInput(IInput input, Set<AEKey> catalystKeys, Level level) {
        try {
            GenericStack[] possible = input.getPossibleInputs();
            if (possible == null || possible.length == 0) {
                return false;
            }
            boolean allCatalyst = true;
            for (GenericStack stack : possible) {
                if (stack == null || stack.what() == null || !catalystKeys.contains(stack.what())) {
                    allCatalyst = false;
                    break;
                }
            }
            if (allCatalyst) {
                return true;
            }
            return possible.length == 1 && possible[0] != null && possible[0].what() != null &&
                catalystKeys.contains(possible[0].what());
        } catch (Throwable ignored) {
            return false;
        }
    }

    /** 拆回原样板（机器侧推料/找槽位时必须用原样板）。 */
    public IPatternDetails unwrap() {
        return this.delegate;
    }

    @Override
    public AEItemKey getDefinition() {
        return this.delegate.getDefinition();
    }

    @Override
    public IInput[] getInputs() {
        return this.filteredInputs;
    }

    @Override
    public GenericStack[] getOutputs() {
        return this.delegate.getOutputs();
    }

    @Override
    public boolean supportsPushInputsToExternalInventory() {
        return this.delegate.supportsPushInputsToExternalInventory();
    }

    @Override
    public void pushInputsToExternalInventory(
        KeyCounter[] inputHolder, PatternInputSink inputSink
    ) {
        int[] indices = this.keptIndices;
        if (indices == null) {
            this.delegate.pushInputsToExternalInventory(inputHolder, inputSink);
            return;
        }
        IInput[] originals = this.delegate.getInputs();
        KeyCounter[] expanded = new KeyCounter[originals == null ? indices.length : originals.length];
        for (int i = 0; i < expanded.length; i++) {
            expanded[i] = new KeyCounter();
        }
        for (int i = 0; i < indices.length && i < inputHolder.length; i++) {
            KeyCounter source = inputHolder[i];
            if (source == null) {
                continue;
            }
            KeyCounter target = expanded[indices[i]];
            for (AEKey key : source.keySet()) {
                long amount = source.get(key);
                if (amount > 0L) {
                    target.add(key, amount);
                }
            }
        }
        this.delegate.pushInputsToExternalInventory(expanded, inputSink);
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) {
            return true;
        }
        if (!(obj instanceof IPatternDetails other)) {
            return false;
        }
        IPatternDetails target = obj instanceof PatternCatalystFilter filter ? filter.delegate : other;
        return this.delegate.equals(target);
    }

    @Override
    public int hashCode() {
        return this.delegate.hashCode();
    }

    @Override
    public String toString() {
        return "PatternCatalystFilter[" + this.delegate + "]";
    }
}
