package com.gtlmodular.common.machine.nanochip;

import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Objects;

public final class NanochipPortNetwork {

    /** 投递节拍：每 10 tick（0.5 秒）尝试一次；相位按方块坐标错开，避免所有总成同一 tick 抢线程。 */
    public static final int TRANSFER_INTERVAL = 10;

    /** 线路冲突的日志限流（同一波特 200 tick 内只报一次，避免刷屏）。 */
    public static final int CONFLICT_LOG_INTERVAL = 200;

    public record ChannelKey(ResourceKey<Level> dimension, int frequency, int color) {

        @Override
        public String toString() {
            return dimension.location() + "@" + frequency + "/" + color;
        }
    }

    public record Line(
        List<NanochipSenderAssemblyMachine> senders,
        List<NanochipReceiverAssemblyMachine> receivers
    ) {

        public boolean conflict() {
            return senders.size() > 1;
        }

        public boolean hasReceiver() {
            return !receivers.isEmpty();
        }
    }

    private static final Line EMPTY_LINE = new Line(List.of(), List.of());

    private static final Map<ChannelKey, List<NanochipPortPartMachine>> CHANNELS = new HashMap<>();

    private static final Map<NanochipPortPartMachine, ChannelKey> REGISTERED = new IdentityHashMap<>();

    private static final Comparator<NanochipPortPartMachine> BY_POS = Comparator
        .comparingLong(port -> port.getPos().asLong());

    private NanochipPortNetwork() {}

    public static void refresh(NanochipPortPartMachine port) {
        if (port == null || port.isRemote()) {
            return;
        }
        ChannelKey now = port.channelKey();
        ChannelKey old = REGISTERED.get(port);
        if (Objects.equals(now, old)) {
            return;
        }
        if (old != null) {
            removeFrom(old, port);
            REGISTERED.remove(port);
        }
        if (now != null) {
            CHANNELS.computeIfAbsent(now, k -> new ArrayList<>()).add(port);
            REGISTERED.put(port, now);
        }
    }

    public static void unregister(NanochipPortPartMachine port) {
        if (port == null) {
            return;
        }
        ChannelKey old = REGISTERED.remove(port);
        if (old != null) {
            removeFrom(old, port);
        }
    }

    private static void removeFrom(ChannelKey key, NanochipPortPartMachine port) {
        List<NanochipPortPartMachine> list = CHANNELS.get(key);
        if (list == null) {
            return;
        }
        list.remove(port);
        if (list.isEmpty()) {
            CHANNELS.remove(key);
        }
    }

    public static Line resolve(ChannelKey key) {
        if (key == null) {
            return EMPTY_LINE;
        }
        List<NanochipPortPartMachine> members = CHANNELS.get(key);
        if (members == null || members.isEmpty()) {
            return EMPTY_LINE;
        }
        List<NanochipSenderAssemblyMachine> senders = new ArrayList<>(2);
        List<NanochipReceiverAssemblyMachine> receivers = new ArrayList<>(2);
        // 这里顺手把它从表里清掉，避免表里留下"已经不在世界里"的幽灵成员。
        for (Iterator<NanochipPortPartMachine> it = members.iterator(); it.hasNext();) {
            NanochipPortPartMachine port = it.next();
            if (port.getLevel() == null || port.isInValid()) {
                it.remove();
                REGISTERED.remove(port);
                continue;
            }
            if (port instanceof NanochipSenderAssemblyMachine sender) {
                senders.add(sender);
            } else if (port instanceof NanochipReceiverAssemblyMachine receiver) {
                receivers.add(receiver);
            }
        }
        if (members.isEmpty()) {
            CHANNELS.remove(key);
        }
        if (senders.isEmpty() && receivers.isEmpty()) {
            return EMPTY_LINE;
        }
        senders.sort(BY_POS);
        receivers.sort(BY_POS);
        return new Line(List.copyOf(senders), List.copyOf(receivers));
    }

    public static int channelCount() {
        return CHANNELS.size();
    }

    public static int memberCount(ChannelKey key) {
        List<NanochipPortPartMachine> list = key == null ? null : CHANNELS.get(key);
        return list == null ? 0 : list.size();
    }
}
