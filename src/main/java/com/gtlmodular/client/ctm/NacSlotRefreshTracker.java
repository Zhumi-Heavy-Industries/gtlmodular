package com.gtlmodular.client.ctm;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import com.gtlmodular.GTLModular;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;

@Mod.EventBusSubscriber(modid = GTLModular.MOD_ID, value = Dist.CLIENT)
public final class NacSlotRefreshTracker {

    public static final boolean ENABLED = true;

    public static final int WINDOW_TICKS = 10;

    public static final int MAX_SECTIONS_PER_TICK = 64;

    public static final int MAX_DIRTY_PER_CONTROLLER = 256;

    public static final int MAX_BASELINE_ENTRIES = 4096;

    public static final int MAX_WINDOW_ENTRIES = 512;

    public static final int MAX_DIAG_LINES = 0;

    private static final Map<String, Baseline> BASELINE = new HashMap<>();

    private static final Map<Long, Integer> WINDOW = new HashMap<>();

    private static ClientLevel lastLevel;

    private static final AtomicInteger DIAG_LINES = new AtomicInteger(MAX_DIAG_LINES);
    private static long lastDiagTick = Long.MIN_VALUE;

    private NacSlotRefreshTracker() {}

    public static void reset() {
        BASELINE.clear();
        WINDOW.clear();
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (!ENABLED || event.phase != TickEvent.Phase.END) {
            return;
        }
        try {
            ClientLevel level = Minecraft.getInstance().level;
            if (level != lastLevel) {
                lastLevel = level;
                BASELINE.clear();
                WINDOW.clear();
            }
            if (level == null) {
                return;
            }
            long now = level.getGameTime();
            List<NacSlotIndex.ControllerSlots> published = NacSlotIndex.publishedCache();
            int dirtied = trackChanges(level, published);
            dirtied += reDirtyWindow(level, now);
            if (dirtied > 0) {
                report(published, dirtied, now);
            }
        } catch (Throwable failure) {
            warnFailure(failure);
        }
    }

    private static int trackChanges(
        ClientLevel level, List<NacSlotIndex.ControllerSlots> published
    ) {
        if (BASELINE.size() > MAX_BASELINE_ENTRIES) {
            BASELINE.clear();
        }
        Set<String> alive = new HashSet<>();
        int dirtied = 0;
        for (NacSlotIndex.ControllerSlots controller : published) {
            String key = controller.key();
            alive.add(key);
            Baseline previous = BASELINE.get(key);
            if (previous != null && previous.sameAs(controller)) {
                continue;
            }
            if (previous == null) {
                BASELINE.put(key, new Baseline(controller.source(), Set.of()));
                continue;
            }
            Set<Long> added = new HashSet<>(controller.slots());
            added.removeAll(previous.slots());
            Set<Long> removed = new HashSet<>(previous.slots());
            removed.removeAll(controller.slots());
            BASELINE.put(key, new Baseline(controller.source(), copy(controller.slots())));
            dirtied += dirty(level, added, controller.pos());
            dirtied += dirty(level, removed, null);
            if (dirtied >= MAX_SECTIONS_PER_TICK) {
                break;
            }
        }
        if (BASELINE.size() > alive.size()) {
            BASELINE.keySet().retainAll(alive);
        }
        return dirtied;
    }

    private static int dirty(ClientLevel level, Set<Long> positions, BlockPos fallback) {
        if (positions.isEmpty() && fallback == null) {
            return 0;
        }
        int count = 0;
        if (positions.isEmpty()) {
            markSection(level, fallback);
            return 1;
        }
        int seen = 0;
        for (long packed : positions) {
            if (seen++ >= MAX_DIRTY_PER_CONTROLLER) {
                break;
            }
            markSection(level, BlockPos.of(packed));
            count++;
            if (count >= MAX_SECTIONS_PER_TICK) {
                break;
            }
        }
        return count;
    }

    private static void markSection(ClientLevel level, BlockPos pos) {
        int cx = SectionPos.blockToSectionCoord(pos.getX());
        int cy = SectionPos.blockToSectionCoord(pos.getY());
        int cz = SectionPos.blockToSectionCoord(pos.getZ());
        Minecraft.getInstance().levelRenderer.setSectionDirty(cx, cy, cz);
        WINDOW.put(
            SectionPos.asLong(cx, cy, cz),
            (int) Math.min(level.getGameTime() + WINDOW_TICKS, Integer.MAX_VALUE)
        );
        while (WINDOW.size() > MAX_WINDOW_ENTRIES) {
            Iterator<Long> oldest = WINDOW.keySet().iterator();
            if (!oldest.hasNext()) {
                break;
            }
            WINDOW.remove(oldest.next());
        }
    }

    private static int reDirtyWindow(ClientLevel level, long now) {
        if (WINDOW.isEmpty()) {
            return 0;
        }
        int count = 0;
        Iterator<Map.Entry<Long, Integer>> it = WINDOW.entrySet().iterator();
        while (it.hasNext() && count < MAX_SECTIONS_PER_TICK) {
            Map.Entry<Long, Integer> entry = it.next();
            if (entry.getValue() <= now) {
                it.remove();
                continue;
            }
            long key = entry.getKey();
            Minecraft.getInstance().levelRenderer
                .setSectionDirty(SectionPos.x(key), SectionPos.y(key), SectionPos.z(key));
            count++;
        }
        return count;
    }

    private static Set<Long> copy(Set<Long> slots) {
        return slots == null || slots.isEmpty() ? new HashSet<>() : new HashSet<>(slots);
    }

    private record Baseline(String source, Set<Long> slots) {

        boolean sameAs(NacSlotIndex.ControllerSlots controller) {
            return source != null && source.equals(controller.source()) && slots.equals(controller.slots());
        }
    }

    private static void report(
        List<NacSlotIndex.ControllerSlots> published, int sections, long now
    ) {
        if (DIAG_LINES.get() <= 0 || now == lastDiagTick) {
            return;
        }
        lastDiagTick = now;
        DIAG_LINES.decrementAndGet();
        List<String> summary = new ArrayList<>();
        int total = 0;
        for (NacSlotIndex.ControllerSlots controller : published) {
            total += controller.slots().size();
            if (summary.size() < 4) {
                summary.add(controller.pos().toShortString() + "×" + controller.slots().size());
            }
        }
    }

    private static void warnFailure(Throwable failure) {
        if (DIAG_LINES.get() > 0) {
            DIAG_LINES.decrementAndGet();
        }
    }

    public static int baselineSize() {
        return BASELINE.size();
    }

    public static int windowSize() {
        return WINDOW.size();
    }

    public static int diagBudgetLeft() {
        return DIAG_LINES.get();
    }
}
