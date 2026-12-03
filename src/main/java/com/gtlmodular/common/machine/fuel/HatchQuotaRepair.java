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

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraftforge.registries.ForgeRegistries;

import com.gtlmodular.common.data.fuel.AccelerateHatches;
import com.gtlmodular.common.data.fuel.OverclockHatches;
import com.gtlmodular.common.data.thread.ThreadHatchMachines;

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;

public final class HatchQuotaRepair {

    private static final int ACCELERATE = 0;
    private static final int OVERCLOCK = 1;
    private static final int THREAD = 2;

    private static final ResourceLocation EXOTIC_CHEMICAL_COMPLEX = ResourceLocation.tryParse(
        "gtladditions:exotic_chemical_complex"
    );
    private static final ResourceLocation DIMENSION_FOCUS_ARRAY = ResourceLocation.tryParse(
        "gtladditions:dimension_focus_infinity_crafting_array"
    );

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

    private static boolean matchesKind(SimplePredicate simple, int kind) {
        return switch (kind) {
            case ACCELERATE -> isAccelerate(simple);
            case OVERCLOCK -> isOverclock(simple);
            case THREAD -> isThread(simple);
            default -> false;
        };
    }

    private static boolean isAccelerate(SimplePredicate simple) {
        return isSubsetOf(simple, Set.copyOf(AccelerateHatches.ACCELERATE_HATCH.getAllBlocks()));
    }

    private static boolean isOverclock(SimplePredicate simple) {
        return isSubsetOf(simple, Set.copyOf(OverclockHatches.OVERCLOCK_HATCH.getAllBlocks()));
    }

    private static boolean isThread(SimplePredicate simple) {
        return isSubsetOf(simple, Set.copyOf(ThreadHatchMachines.THREAD_HATCH.getAllBlocks()));
    }

    private static boolean isGainHatch(SimplePredicate simple) {
        return isAccelerate(simple) || isOverclock(simple) || isThread(simple);
    }

    private static boolean isSubsetOf(SimplePredicate simple, Set<Block> allowed) {
        if (!(simple instanceof PredicateBlocks blocks) || blocks.blocks == null || blocks.blocks.length == 0) {
            return false;
        }
        if (allowed.isEmpty()) {
            return false;
        }
        for (Block block : blocks.blocks) {
            if (!allowed.contains(block)) {
                return false;
            }
        }
        return true;
    }

    private static boolean usableSlot(TraceabilityPredicate predicate, boolean requireCountedSlot) {
        return predicate != null && !predicate.isAir() && !predicate.isAny() &&
            (!requireCountedSlot || !predicate.isController && !predicate.limited.isEmpty());
    }

    private static boolean containsKind(TraceabilityPredicate predicate, int kind) {
        if (predicate == null) {
            return false;
        }
        for (SimplePredicate simple : predicate.common) {
            if (matchesKind(simple, kind)) {
                return true;
            }
        }
        for (SimplePredicate simple : predicate.limited) {
            if (matchesKind(simple, kind)) {
                return true;
            }
        }
        return false;
    }

    private static boolean containsGainHatch(TraceabilityPredicate predicate) {
        if (predicate == null) {
            return false;
        }
        for (SimplePredicate simple : predicate.common) {
            if (isGainHatch(simple)) {
                return true;
            }
        }
        for (SimplePredicate simple : predicate.limited) {
            if (isGainHatch(simple)) {
                return true;
            }
        }
        return false;
    }

    private static void limitToOne(SimplePredicate simple) {
        simple.minCount = -1;
        simple.minLayerCount = -1;
        simple.maxCount = 1;
    }

    private static void relaxMinimum(SimplePredicate simple) {
        simple.minCount = -1;
        simple.minLayerCount = -1;
    }

    private static void attachAccelerate(
        TraceabilityPredicate predicate, TraceabilityPredicate branch
    ) {
        for (SimplePredicate simple : branch.limited) {
            limitToOne(simple);
            predicate.limited.add(simple);
        }
        for (SimplePredicate simple : branch.common) {
            limitToOne(simple);
            predicate.limited.add(simple);
        }
    }

    private static Block controllerBlock(TraceabilityPredicate cell) {
        for (SimplePredicate simple : cell.common) {
            if (simple instanceof PredicateBlocks blocks && blocks.blocks != null && blocks.blocks.length == 1) {
                return blocks.blocks[0];
            }
        }
        return null;
    }

    public static void normalizePattern(BlockPattern pattern, boolean addAccelerate) {
        if (ExtendHatchPredicate.inExtendBuild()) {
            return;
        }
        TraceabilityPredicate[][][] matches = blockMatches(pattern);
        if (matches == null) {
            return;
        }

        Set<SimplePredicate> seen = Collections.newSetFromMap(new IdentityHashMap<>());
        List<SimplePredicate> accelerate = new ArrayList<>();
        List<SimplePredicate> overclock = new ArrayList<>();
        List<SimplePredicate> thread = new ArrayList<>();
        boolean requireCountedSlot = false;

        for (TraceabilityPredicate[][] aisle : matches) {
            for (TraceabilityPredicate[] row : aisle) {
                for (TraceabilityPredicate cell : row) {
                    if (cell == null) {
                        continue;
                    }
                    if (addAccelerate && cell.isController) {
                        Block block = controllerBlock(cell);
                        ResourceLocation id = block == null ? null : ForgeRegistries.BLOCKS.getKey(block);
                        // 异星化工复合体的升级层不允许使用带数量限制的仓位。
                        addAccelerate = !EXOTIC_CHEMICAL_COMPLEX.equals(id) &&
                            !(block instanceof IMachineBlock machineBlock && isGenerator(machineBlock.getDefinition()));
                        // GTLAdditions 校验可移除格时要求 limited 为空，阵列只能在原有计数仓位加仓。
                        requireCountedSlot = DIMENSION_FOCUS_ARRAY.equals(id);
                    }
                    for (SimplePredicate simple : cell.limited) {
                        if (!isGainHatch(simple) || !seen.add(simple)) {
                            continue;
                        }
                        if (isAccelerate(simple)) {
                            accelerate.add(simple);
                        } else if (isOverclock(simple)) {
                            overclock.add(simple);
                        } else {
                            thread.add(simple);
                        }
                    }
                    for (SimplePredicate simple : cell.common) {
                        if (!isGainHatch(simple) || !seen.add(simple)) {
                            continue;
                        }
                        relaxMinimum(simple);
                        if (isAccelerate(simple)) {
                            accelerate.add(simple);
                        } else if (isOverclock(simple)) {
                            overclock.add(simple);
                        } else {
                            thread.add(simple);
                        }
                    }
                }
            }
        }

        boolean hasAccelerate = keepOnlyOne(accelerate);
        boolean hasOverclock = keepOnlyOne(overclock);
        keepOnlyOne(thread);

        // 因此这里对两种仓分别判断、分别补。
        if (!addAccelerate) {
            return;
        }
        TraceabilityPredicate slot = firstWithKind(matches, OVERCLOCK, requireCountedSlot);
        if (slot == null) {
            slot = firstWithKind(matches, ACCELERATE, requireCountedSlot);
        }
        if (slot == null) {
            slot = firstUsableWithoutAnyGainHatch(matches, requireCountedSlot);
        }
        if (slot == null) {
            return;
        }
        if (!hasAccelerate) {
            attachAccelerate(slot, AccelerateHatchPredicate.branch());
        }
        if (!hasOverclock) {
            attachAccelerate(slot, OverclockHatches.branch());
        }
    }

    private static TraceabilityPredicate firstWithKind(
        TraceabilityPredicate[][][] matches, int kind, boolean requireCountedSlot
    ) {
        for (TraceabilityPredicate[][] aisle : matches) {
            for (TraceabilityPredicate[] row : aisle) {
                for (TraceabilityPredicate cell : row) {
                    if (usableSlot(cell, requireCountedSlot) && containsKind(cell, kind)) {
                        return cell;
                    }
                }
            }
        }
        return null;
    }

    /** 找第一个没有任何增益仓的可放格（避免和别的仓抢位置）。 */
    private static TraceabilityPredicate firstUsableWithoutAnyGainHatch(
        TraceabilityPredicate[][][] matches, boolean requireCountedSlot
    ) {
        for (TraceabilityPredicate[][] aisle : matches) {
            for (TraceabilityPredicate[] row : aisle) {
                for (TraceabilityPredicate cell : row) {
                    if (usableSlot(cell, requireCountedSlot) && !containsGainHatch(cell)) {
                        return cell;
                    }
                }
            }
        }
        return null;
    }

    private static boolean keepOnlyOne(List<SimplePredicate> sameKind) {
        boolean first = true;
        for (SimplePredicate simple : sameKind) {
            relaxMinimum(simple);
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
