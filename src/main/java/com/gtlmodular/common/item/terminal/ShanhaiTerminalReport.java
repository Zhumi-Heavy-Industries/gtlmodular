package com.gtlmodular.common.item.terminal;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;

public record ShanhaiTerminalReport(
    long id,
    Type type,
    BlockPos target,
    int[] counts,
    Component summary,
    List<Category> categories,
    List<Component> names,
    List<List<Item>> icons,
    List<Component> details,
    List<Line> lines,
    int omitted,
    long elapsedMs
) {

    public enum Type {
        SCAN,
        MODULES,
        BUILD,
        CRAFT
    }

    public static final String CHAT_COMMAND = "/gtlmodular_terminal_report ";

    public record Category(Component label, int color) {}

    public record Line(BlockPos pos, int category, int name) {}

    public static final int MAX_LINES = 4096;
    private static final int MAX_TABLE = 256;
    private static final int MAX_ICONS = 512;
    private static final AtomicLong NEXT_ID = new AtomicLong(System.currentTimeMillis());

    public static long nextId() {
        return NEXT_ID.incrementAndGet();
    }

    public ShanhaiTerminalReport {
        target = target.immutable();
        counts = counts.clone();
        summary = summary == null ? Component.empty() : summary;
        categories = List.copyOf(categories);
        names = List.copyOf(names);
        icons = icons.stream().map(List::copyOf).toList();
        details = List.copyOf(details);
        lines = List.copyOf(lines);
    }

    @Override
    public int[] counts() {
        return counts.clone();
    }

    public static final class Builder {

        private final long id = nextId();
        private final Type type;
        private final BlockPos target;
        private final int[] counts;
        private final List<Category> categories = new ArrayList<>();
        private final Map<String, Integer> categoryIndex = new HashMap<>();
        private final List<Component> names = new ArrayList<>();
        private final List<List<Item>> icons = new ArrayList<>();
        private final List<Component> details = new ArrayList<>();
        private final Map<String, Integer> nameIndex = new HashMap<>();
        private final List<Line> lines = new ArrayList<>();
        private Component summary = Component.empty();
        private int omitted;
        private long elapsedMs;

        public Builder(Type type, BlockPos target, int... counts) {
            this.type = type;
            this.target = target;
            this.counts = counts;
        }

        public Builder summary(Component summary) {
            this.summary = summary;
            return this;
        }

        public long id() {
            return id;
        }

        public Builder elapsed(long millis) {
            this.elapsedMs = Math.max(0, millis);
            return this;
        }

        public int size() {
            return lines.size() + omitted;
        }

        public boolean full() {
            return lines.size() >= MAX_LINES;
        }

        public void add(
            BlockPos pos,
            String categoryKey,
            Component categoryLabel,
            int color,
            Component name
        ) {
            add(pos, categoryKey, categoryLabel, color, name, List.of());
        }

        public void add(
            BlockPos pos,
            String categoryKey,
            Component categoryLabel,
            int color,
            Component name,
            List<ItemStack> items
        ) {
            add(pos, categoryKey, categoryLabel, color, name, items, Component.empty());
        }

        public void add(
            BlockPos pos,
            String categoryKey,
            Component categoryLabel,
            int color,
            Component name,
            List<ItemStack> items,
            Component detail
        ) {
            if (lines.size() >= MAX_LINES) {
                omitted++;
                return;
            }
            int category = categoryIndex.computeIfAbsent(
                categoryKey,
                key -> {
                    categories.add(new Category(categoryLabel, color & 0xFFFFFF));
                    return categories.size() - 1;
                }
            );
            int nameId = nameIndex.computeIfAbsent(
                name.getString() + '|' + name.hashCode(),
                key -> {
                    names.add(name);
                    icons.add(
                        items.stream()
                            .filter(stack -> !stack.isEmpty())
                            .map(ItemStack::getItem)
                            .distinct()
                            .limit(MAX_ICONS)
                            .toList()
                    );
                    details.add(detail);
                    return names.size() - 1;
                }
            );
            lines.add(new Line(pos, category, nameId));
        }

        public ShanhaiTerminalReport build() {
            return new ShanhaiTerminalReport(
                id,
                type,
                target,
                counts,
                summary,
                categories,
                names,
                icons,
                details,
                lines,
                omitted,
                elapsedMs
            );
        }
    }

    public void encode(FriendlyByteBuf buf) {
        buf.writeLong(id);
        buf.writeEnum(type);
        buf.writeBlockPos(target);
        buf.writeVarIntArray(counts);
        buf.writeComponent(summary);
        buf.writeVarInt(categories.size());
        for (Category category : categories) {
            buf.writeComponent(category.label());
            buf.writeInt(category.color());
        }
        buf.writeVarInt(names.size());
        for (Component name : names) buf.writeComponent(name);
        for (List<Item> items : icons) {
            buf.writeVarInt(items.size());
            for (Item item : items) buf.writeId(BuiltInRegistries.ITEM, item);
        }
        for (Component detail : details) buf.writeComponent(detail);
        buf.writeVarInt(omitted);
        buf.writeLong(elapsedMs);
        buf.writeVarInt(lines.size());
        for (Line line : lines) {
            buf.writeLong(line.pos().asLong());
            buf.writeVarInt(line.category());
            buf.writeVarInt(line.name());
        }
    }

    public static ShanhaiTerminalReport decode(FriendlyByteBuf buf) {
        long id = buf.readLong();
        Type type = buf.readEnum(Type.class);
        BlockPos target = buf.readBlockPos();
        int[] counts = buf.readVarIntArray(16);
        Component summary = buf.readComponent();
        int categoryCount = checked(buf.readVarInt(), MAX_TABLE);
        List<Category> categories = new ArrayList<>(categoryCount);
        for (int i = 0; i < categoryCount; i++)
            categories.add(new Category(buf.readComponent(), buf.readInt()));
        int nameCount = checked(buf.readVarInt(), MAX_LINES);
        List<Component> names = new ArrayList<>(nameCount);
        for (int i = 0; i < nameCount; i++) names.add(buf.readComponent());
        List<List<Item>> icons = new ArrayList<>(nameCount);
        for (int i = 0; i < nameCount; i++) {
            int iconCount = checked(buf.readVarInt(), MAX_ICONS);
            List<Item> items = new ArrayList<>(iconCount);
            for (int j = 0; j < iconCount; j++) items.add(buf.readById(BuiltInRegistries.ITEM));
            icons.add(items);
        }
        List<Component> details = new ArrayList<>(nameCount);
        for (int i = 0; i < nameCount; i++) details.add(buf.readComponent());
        int omitted = Math.max(0, buf.readVarInt());
        long elapsedMs = Math.max(0, buf.readLong());
        int lineCount = checked(buf.readVarInt(), MAX_LINES);
        List<Line> lines = new ArrayList<>(lineCount);
        for (int i = 0; i < lineCount; i++) {
            BlockPos pos = BlockPos.of(buf.readLong());
            int category = checked(buf.readVarInt(), categoryCount - 1);
            int name = checked(buf.readVarInt(), nameCount - 1);
            lines.add(new Line(pos, category, name));
        }
        return new ShanhaiTerminalReport(
            id,
            type,
            target,
            counts,
            summary,
            categories,
            names,
            icons,
            details,
            lines,
            omitted,
            elapsedMs
        );
    }

    private static int checked(int value, int max) {
        if (value < 0 || value > max) throw new IllegalArgumentException("哦鲸鲸终端报告数据越界: " + value);
        return value;
    }
}
