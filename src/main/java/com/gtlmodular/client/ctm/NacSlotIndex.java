package com.gtlmodular.client.ctm;

import com.gregtechceu.gtceu.api.block.IMachineBlock;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.machine.feature.multiblock.IMultiController;
import com.gregtechceu.gtceu.api.machine.feature.multiblock.IMultiPart;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;

import com.gtlmodular.common.machine.nanochip.NanochipAssemblyComplexMachine;
import com.gtlmodular.common.machine.nanochip.NanochipModuleMachine;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

public final class NacSlotIndex {

    private static final Map<Key, Entry> CACHE = new ConcurrentHashMap<>();

    private static final int MAX_CACHE_ENTRIES = 4096;

    private static final AtomicInteger WARN_BUDGET = new AtomicInteger(3);

    private NacSlotIndex() {}

    private record Key(ResourceKey<Level> dimension, long controller) {}

    private record Entry(String source, Set<Long> slots) {}

    public static boolean isNacSlot(BlockGetter level, BlockPos pos) {
        try {
            if (level == null || pos == null) {
                return false;
            }
            MetaMachine machine = MetaMachine.getMachine(level, pos);
            if (!(machine instanceof IMultiPart part)) {
                return false;
            }
            long key = pos.asLong();
            for (IMultiController controller : part.getControllers()) {
                if (!(controller instanceof MetaMachine meta)) {
                    continue;
                }
                Set<Long> slots = slotsOf(meta);
                if (slots != null && slots.contains(key)) {
                    return true;
                }
            }
            return false;
        } catch (Throwable failure) {
            warnFailure(failure);
            return false;
        }
    }

    public static Set<Long> snapshot() {
        Set<Long> out = new HashSet<>();
        for (Entry entry : CACHE.values()) {
            out.addAll(entry.slots());
        }
        return out;
    }

    public static List<ControllerSlots> publishedCache() {
        try {
            List<ControllerSlots> out = new ArrayList<>(CACHE.size());
            for (Map.Entry<Key, Entry> cached : CACHE.entrySet()) {
                Key key = cached.getKey();
                Entry entry = cached.getValue();
                if (key == null || key.dimension() == null || entry == null) {
                    continue;
                }
                out.add(
                    new ControllerSlots(
                        key.dimension(),
                        key.controller(),
                        BlockPos.of(key.controller()),
                        entry.source(),
                        entry.slots()
                    )
                );
            }
            return out;
        } catch (Throwable failure) {
            warnFailure(failure);
            return List.of();
        }
    }

    public record ControllerSlots(
        ResourceKey<Level> dimension,
        long controller,
        BlockPos pos,
        String source,
        Set<Long> slots
    ) {

        public String key() {
            return dimension.location() + "@" + controller;
        }
    }

    public static int seedNearby(Level level, BlockPos center, int chunkRadius) {
        if (level == null || center == null || chunkRadius < 0) {
            return 0;
        }
        try {
            int hits = 0;
            int cx = center.getX() >> 4;
            int cz = center.getZ() >> 4;
            for (int dx = -chunkRadius; dx <= chunkRadius; dx++) {
                for (int dz = -chunkRadius; dz <= chunkRadius; dz++) {
                    var chunk = level.getChunkSource().getChunk(cx + dx, cz + dz, false);
                    if (chunk == null) {
                        continue;
                    }
                    for (BlockPos pos : chunk.getBlockEntities().keySet()) {
                        if (!(level.getBlockState(pos).getBlock() instanceof IMachineBlock)) {
                            continue;
                        }
                        if (isNacSlot(level, pos)) {
                            hits++;
                        }
                    }
                }
            }
            return hits;
        } catch (Throwable failure) {
            warnFailure(failure);
            return 0;
        }
    }

    private static Set<Long> slotsOf(MetaMachine controller) {
        String published = publishedSlots(controller);
        if (published == null || published.isEmpty()) {
            return null;
        }
        Level controllerLevel = controller.getLevel();
        Key key = new Key(
            controllerLevel == null ? null : controllerLevel.dimension(),
            controller.getPos().asLong()
        );
        Entry cached = CACHE.get(key);
        if (cached != null && cached.source().equals(published)) {
            return cached.slots();
        }
        Set<Long> built = decode(published);
        CACHE.put(key, new Entry(published, built));
        if (CACHE.size() > MAX_CACHE_ENTRIES) {
            CACHE.clear();
        }
        return built;
    }

    private static String publishedSlots(MetaMachine controller) {
        if (controller instanceof NanochipAssemblyComplexMachine host) {
            return host.nacSlotsEncoded();
        }
        if (controller instanceof NanochipModuleMachine module) {
            return module.nacSlotsEncoded();
        }
        return null;
    }

    private static Set<Long> decode(String encoded) {
        Set<Long> out = new HashSet<>();
        for (String token : encoded.split(",")) {
            String trimmed = token.trim();
            if (trimmed.isEmpty()) {
                continue;
            }
            try {
                out.add(Long.parseLong(trimmed));
            } catch (NumberFormatException ignored) {}
        }
        return out;
    }

    public static void reset() {
        CACHE.clear();
    }

    private static void warnFailure(Throwable failure) {
        if (WARN_BUDGET.getAndDecrement() > 0) {}
    }
}
