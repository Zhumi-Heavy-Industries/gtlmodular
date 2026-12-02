package com.gtlmodular.common.machine.nanochip;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;

import java.util.ArrayList;
import java.util.List;

public final class NanochipSplitterRules {

    public static final int MAX_RULES = 6;

    /** 单条规则单次搬运上限（防止一条规则把整条通道瞬间抽干）。 */
    public static final int MAX_TRANSFER_PER_RULE = 256;

    public static final class Rule {

        private NanochipColor in = NanochipColor.WHITE;
        private NanochipColor out = NanochipColor.ORANGE;
        private String itemFilter = "";

        /** 红石阈值（0 = 不要求；>0 = 控制器处的红石信号必须 ≥ 该值）。 */
        private int redstoneThreshold;

        private boolean enabled = true;

        public NanochipColor in() {
            return in;
        }

        public NanochipColor out() {
            return out;
        }

        public String itemFilter() {
            return itemFilter;
        }

        public int redstoneThreshold() {
            return redstoneThreshold;
        }

        public boolean enabled() {
            return enabled;
        }

        public void setEnabled(boolean enabled) {
            this.enabled = enabled;
        }

        public void cycleIn() {
            in = in.next();
        }

        public void cycleOut() {
            out = out.next();
        }

        public void setFilter(String itemFilter) {
            this.itemFilter = itemFilter == null ? "" : itemFilter;
        }

        public void setRedstoneThreshold(int threshold) {
            this.redstoneThreshold = Math.max(0, Math.min(15, threshold));
        }

        public boolean effective() {
            return enabled && in != out;
        }

        CompoundTag save() {
            CompoundTag tag = new CompoundTag();
            tag.putInt("In", in.ordinal());
            tag.putInt("Out", out.ordinal());
            tag.putString("Filter", itemFilter);
            tag.putInt("Redstone", redstoneThreshold);
            tag.putBoolean("Enabled", enabled);
            return tag;
        }

        static Rule load(CompoundTag tag) {
            Rule rule = new Rule();
            // 而分流规则的两端**必须**是一个具体颜色 ⇒ 用 fromIndexOr 兜底成白色。
            rule.in = NanochipColor.fromIndexOr(tag.getInt("In"), NanochipColor.WHITE);
            rule.out = NanochipColor.fromIndexOr(tag.getInt("Out"), NanochipColor.WHITE);
            rule.itemFilter = tag.getString("Filter");
            rule.redstoneThreshold = Math.max(0, Math.min(15, tag.getInt("Redstone")));
            rule.enabled = !tag.contains("Enabled") || tag.getBoolean("Enabled");
            return rule;
        }
    }

    private final List<Rule> rules = new ArrayList<>();

    public List<Rule> rules() {
        return rules;
    }

    public boolean isEmpty() {
        return rules.isEmpty();
    }

    public boolean addRule() {
        if (rules.size() >= MAX_RULES) {
            return false;
        }
        Rule rule = new Rule();
        rules.add(rule);
        return true;
    }

    public void removeRule(int index) {
        if (index >= 0 && index < rules.size()) {
            rules.remove(index);
        }
    }

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        ListTag list = new ListTag();
        for (Rule rule : rules) {
            list.add(rule.save());
        }
        tag.put("Rules", list);
        return tag;
    }

    public void load(CompoundTag tag) {
        rules.clear();
        ListTag list = tag.getList("Rules", CompoundTag.TAG_COMPOUND);
        for (int i = 0; i < list.size() && rules.size() < MAX_RULES; i++) {
            rules.add(Rule.load(list.getCompound(i)));
        }
    }
}
