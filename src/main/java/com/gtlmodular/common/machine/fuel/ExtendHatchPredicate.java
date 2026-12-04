package com.gtlmodular.common.machine.fuel;

import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.machine.multiblock.PartAbility;
import com.gregtechceu.gtceu.api.pattern.BlockPattern;
import com.gregtechceu.gtceu.api.pattern.Predicates;
import com.gregtechceu.gtceu.api.pattern.TraceabilityPredicate;
import com.gregtechceu.gtceu.api.pattern.predicates.PredicateBlocks;
import com.gregtechceu.gtceu.api.pattern.predicates.SimplePredicate;
import com.gregtechceu.gtceu.api.registry.GTRegistries;

import net.minecraft.resources.ResourceLocation;

import com.gtlmodular.common.config.GTLModularConfig;
import com.gtlmodular.common.data.fuel.AccelerateHatches;
import com.gtlmodular.common.data.fuel.OverclockHatches;

import java.util.ArrayDeque;
import java.util.Collections;
import java.util.Deque;
import java.util.IdentityHashMap;
import java.util.Set;
import java.util.function.Supplier;

public final class ExtendHatchPredicate {

    private ExtendHatchPredicate() {}

    private static final String ENHANCEDCORE_PATTERNS = "com.gtl.enhancedcore.common.structure.GtlMegastructurePatterns";

    private static final Set<String> ENHANCEDCORE_MACHINES = Set.of(
        "atomic_energy_excitation_plant",
        "crystalline_infinity",
        "suprachronal_assembly_line",
        "super_particle_collider",
        "advanced_sps_crafting",
        "advanced_neutron_activator",
        "gravitation_shockburst",
        "mega_extractor",
        "mega_presser",
        "mega_distillery",
        "mega_canner",
        "mega_wiremill",
        "dimensional_focus_engraving_array",
        "super_blast_smelter",
        "huge_incubator",
        "holy_separator",
        "inferno_cleft_smelting_vault",
        "advanced_vacuum_drying_furnace",
        "field_extruder_factory",
        "cooling_tower",
        "mage_assembler"
    );

    private static final Deque<ResourceLocation> BUILDING = new ArrayDeque<>();

    private static final Deque<Set<String>> ADDED = new ArrayDeque<>();

    public static boolean isExtendMachine(ResourceLocation id) {
        if (id == null) {
            return false;
        }
        // 手抄名单在模组换代后必然漏登记，曾经因此让加速仓漏放进被改写的机器，
        Boolean enhanced = enhancedTargets(id);
        if (enhanced != null) {
            return enhanced;
        }
        return ENHANCEDCORE_MACHINES.contains(id.getPath());
    }

    private static Boolean enhancedTargets(ResourceLocation id) {
        try {
            Class<?> patterns = Class.forName(ENHANCEDCORE_PATTERNS);
            Object result = patterns.getMethod("targets", ResourceLocation.class).invoke(null, id);
            return result instanceof Boolean matched ? matched : null;
        } catch (ReflectiveOperationException | RuntimeException absent) {
            return null;
        }
    }

    public static boolean inExtendBuild() {
        return !BUILDING.isEmpty();
    }

    public static BlockPattern buildWithCredential(
        ResourceLocation id, Supplier<BlockPattern> original
    ) {
        BUILDING.push(id);
        ADDED.push(Collections.newSetFromMap(new IdentityHashMap<>()));
        try {
            return original.get();
        } finally {
            BUILDING.pop();
            ADDED.pop();
        }
    }

    public static boolean shouldExtend(PartAbility[] abilities) {
        if (!GTLModularConfig.isExtendHatchesEnabled() || !inExtendBuild()) {
            return false;
        }
        if (abilities == null) {
            return true;
        }
        for (PartAbility ability : abilities) {
            if (ability == OverclockHatches.OVERCLOCK_HATCH) {
                return false;
            }
        }
        return true;
    }

    public static TraceabilityPredicate union(TraceabilityPredicate original) {
        return original;
    }

    public static final PartAbility OVERCLOCK_ABILITY = OverclockHatches.OVERCLOCK_HATCH;

    public static final PartAbility ACCELERATE_ABILITY = AccelerateHatches.ACCELERATE_HATCH;

    public static boolean shouldAttachFor(ResourceLocation id) {
        return GTLModularConfig.isExtendHatchesEnabled() && isExtendMachine(id) &&
            !HatchQuotaRepair.isGenerator(GTRegistries.MACHINES.get(id));
    }

    public static boolean containsOverclock(TraceabilityPredicate cell) {
        return containsAbility(cell, OVERCLOCK_ABILITY);
    }

    public static boolean containsAccelerate(TraceabilityPredicate cell) {
        return containsAbility(cell, ACCELERATE_ABILITY);
    }

    private static boolean containsAbility(TraceabilityPredicate cell, PartAbility ability) {
        for (SimplePredicate simple : cell.limited) {
            if (isOnlyOf(simple, ability)) {
                return true;
            }
        }
        for (SimplePredicate simple : cell.common) {
            if (isOnlyOf(simple, ability)) {
                return true;
            }
        }
        return false;
    }

    private static boolean isOnlyOf(SimplePredicate simple, PartAbility ability) {
        if (!(simple instanceof PredicateBlocks blocks) || blocks.blocks == null || blocks.blocks.length == 0) {
            return false;
        }
        var allowed = ability.getAllBlocks();
        if (allowed.isEmpty()) {
            return false;
        }
        for (var block : blocks.blocks) {
            if (!allowed.contains(block)) {
                return false;
            }
        }
        return true;
    }

    public static void attach(TraceabilityPredicate cell, PartAbility ability) {
        TraceabilityPredicate branch = Predicates.abilities(ability).setMaxGlobalLimited(1);
        for (SimplePredicate simple : branch.limited) {
            simple.minCount = -1;
            simple.minLayerCount = -1;
            simple.maxCount = 1;
            cell.limited.add(simple);
        }
        for (SimplePredicate simple : branch.common) {
            simple.minCount = -1;
            simple.minLayerCount = -1;
            simple.maxCount = 1;
            cell.limited.add(simple);
        }
    }

    private static boolean markAdded(PartAbility ability) {
        Set<String> current = ADDED.peek();
        if (current == null) {
            return false;
        }
        return current.add(ability.getName());
    }

    public static boolean isExtendMachine(MetaMachine machine) {
        if (machine == null) {
            return false;
        }
        var definition = machine.getDefinition();
        return definition != null && isExtendMachine(definition.getId());
    }
}
