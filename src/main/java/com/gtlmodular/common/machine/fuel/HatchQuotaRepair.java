package com.gtlmodular.common.machine.fuel;

import com.gregtechceu.gtceu.api.block.IMachineBlock;
import com.gregtechceu.gtceu.api.capability.recipe.EURecipeCapability;
import com.gregtechceu.gtceu.api.machine.MachineDefinition;
import com.gregtechceu.gtceu.api.machine.MultiblockMachineDefinition;
import com.gregtechceu.gtceu.api.pattern.BlockPattern;
import com.gregtechceu.gtceu.api.pattern.TraceabilityPredicate;
import com.gregtechceu.gtceu.api.pattern.predicates.PredicateBlocks;
import com.gregtechceu.gtceu.api.pattern.predicates.SimplePredicate;
import com.gregtechceu.gtceu.api.recipe.GTRecipeType;

import net.minecraft.world.level.block.Block;

import com.gtlmodular.common.data.fuel.AccelerateHatches;
import com.gtlmodular.common.data.fuel.OverclockHatches;
import com.gtlmodular.common.data.thread.ThreadHatchMachines;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class HatchQuotaRepair {

    private enum GainHatch {
        ACCELERATE,
        OVERCLOCK,
        THREAD,
        NONE
    }

    // Pattern matching first needs these after registration. Generator detection can run earlier.
    private static final class HatchBlocks {

        private static final Set<Block> ACCELERATE = Set.copyOf(AccelerateHatches.ACCELERATE_HATCH.getAllBlocks());
        private static final Set<Block> OVERCLOCK = Set.copyOf(OverclockHatches.OVERCLOCK_HATCH.getAllBlocks());
        private static final Set<Block> THREAD = Set.copyOf(ThreadHatchMachines.THREAD_HATCH.getAllBlocks());
    }

    private HatchQuotaRepair() {}

    public static boolean isGenerator(MachineDefinition definition) {
        if (definition instanceof MultiblockMachineDefinition multiblock && multiblock.isGenerator()) {
            return true;
        }
        GTRecipeType[] types = definition == null ? null : definition.getRecipeTypes();
        if (types == null) {
            return false;
        }
        for (GTRecipeType type : types) {
            if (type != null && type.getMaxOutputs(EURecipeCapability.CAP) > 0) {
                return true;
            }
        }
        return false;
    }

    private static GainHatch classify(SimplePredicate simple) {
        if (
            !(simple instanceof PredicateBlocks predicate) || predicate.blocks == null || predicate.blocks.length == 0
        ) {
            return GainHatch.NONE;
        }
        Block[] blocks = predicate.blocks;
        if (isSubsetOf(blocks, HatchBlocks.ACCELERATE)) {
            return GainHatch.ACCELERATE;
        }
        if (isSubsetOf(blocks, HatchBlocks.OVERCLOCK)) {
            return GainHatch.OVERCLOCK;
        }
        if (isSubsetOf(blocks, HatchBlocks.THREAD)) {
            return GainHatch.THREAD;
        }
        return GainHatch.NONE;
    }

    private static boolean isSubsetOf(Block[] blocks, Set<Block> allowed) {
        for (Block block : blocks) {
            if (!allowed.contains(block)) {
                return false;
            }
        }
        return true;
    }

    private static Block controllerBlock(TraceabilityPredicate cell) {
        for (SimplePredicate simple : cell.common) {
            if (simple instanceof PredicateBlocks blocks && blocks.blocks != null && blocks.blocks.length == 1) {
                return blocks.blocks[0];
            }
        }
        return null;
    }

    public static void normalizePattern(BlockPattern pattern, boolean addHatches) {
        if (ExtendHatchPredicate.inExtendBuild()) {
            return;
        }
        TraceabilityPredicate[][][] matches = blockMatches(pattern);
        if (matches == null) {
            return;
        }

        Set<TraceabilityPredicate> visited = Collections.newSetFromMap(new IdentityHashMap<>());
        Map<SimplePredicate, GainHatch> classified = new IdentityHashMap<>();
        Map<GainHatch, List<SimplePredicate>> quotas = new EnumMap<>(GainHatch.class);
        Set<GainHatch> kinds = EnumSet.noneOf(GainHatch.class);
        TraceabilityPredicate slot = null;
        int bestPriority = Integer.MAX_VALUE;

        for (TraceabilityPredicate[][] aisle : matches) {
            for (TraceabilityPredicate[] row : aisle) {
                for (TraceabilityPredicate cell : row) {
                    if (cell == null || !visited.add(cell)) {
                        continue;
                    }
                    if (
                        addHatches && cell.isController &&
                            controllerBlock(cell) instanceof IMachineBlock machineBlock &&
                            isGenerator(machineBlock.getDefinition())
                    ) {
                        addHatches = false;
                    }

                    kinds.clear();
                    collect(cell.limited, classified, quotas, kinds);
                    collect(cell.common, classified, quotas, kinds);

                    // Tier and removable cells must keep their original empty limited list.
                    if (addHatches && !cell.isController && !cell.limited.isEmpty() && !cell.isAir() && !cell.isAny()) {
                        int priority = slotPriority(cell, kinds);
                        if (priority < bestPriority) {
                            bestPriority = priority;
                            slot = cell;
                        }
                    }
                }
            }
        }

        boolean hasAccelerate = keepOnlyOne(quotas.getOrDefault(GainHatch.ACCELERATE, List.of()));
        boolean hasOverclock = keepOnlyOne(quotas.getOrDefault(GainHatch.OVERCLOCK, List.of()));
        keepOnlyOne(quotas.getOrDefault(GainHatch.THREAD, List.of()));

        if (addHatches && slot != null) {
            if (!hasAccelerate) {
                ExtendHatchPredicate.attach(slot, AccelerateHatches.ACCELERATE_HATCH);
            }
            if (!hasOverclock) {
                ExtendHatchPredicate.attach(slot, OverclockHatches.OVERCLOCK_HATCH);
            }
        }
    }

    private static void collect(
        List<SimplePredicate> predicates, Map<SimplePredicate, GainHatch> classified,
        Map<GainHatch, List<SimplePredicate>> quotas, Set<GainHatch> kinds
    ) {
        for (SimplePredicate simple : predicates) {
            GainHatch kind = classified.get(simple);
            if (kind == null) {
                kind = classify(simple);
                classified.put(simple, kind);
                if (kind != GainHatch.NONE) {
                    quotas.computeIfAbsent(kind, ignored -> new ArrayList<>()).add(simple);
                }
            }
            if (kind != GainHatch.NONE) {
                kinds.add(kind);
            }
        }
    }

    private static int slotPriority(TraceabilityPredicate cell, Set<GainHatch> kinds) {
        if (kinds.contains(GainHatch.OVERCLOCK)) {
            return 0;
        }
        if (kinds.contains(GainHatch.ACCELERATE)) {
            return 1;
        }
        if (!kinds.isEmpty()) {
            return Integer.MAX_VALUE;
        }
        for (SimplePredicate simple : cell.limited) {
            if (simple.minCount > 0 || simple.minLayerCount > 0) {
                return 3;
            }
        }
        return 2;
    }

    private static boolean keepOnlyOne(List<SimplePredicate> sameKind) {
        boolean first = true;
        for (SimplePredicate simple : sameKind) {
            simple.minCount = -1;
            simple.minLayerCount = -1;
            if (first) {
                simple.maxCount = 1;
                if (simple.previewCount < 0) {
                    simple.previewCount = 1;
                }
                first = false;
            } else {
                simple.maxCount = 0;
                simple.previewCount = 0;
            }
        }
        return !sameKind.isEmpty();
    }

    private static TraceabilityPredicate[][][] blockMatches(BlockPattern pattern) {
        if (pattern == null) {
            return null;
        }
        try {
            var field = BlockPattern.class.getDeclaredField("blockMatches");
            field.setAccessible(true);
            Object raw = field.get(pattern);
            return raw instanceof TraceabilityPredicate[][][] matches ? matches : null;
        } catch (ReflectiveOperationException | RuntimeException failed) {
            return null;
        }
    }
}
