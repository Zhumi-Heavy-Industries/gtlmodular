package com.gtlmodular.common.machine.nanochip;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;

import com.gtlmodular.common.config.GTLModularConfig;

import java.util.Arrays;
import java.util.Collection;
import java.util.Locale;

public final class NanochipCalibration {

    public static final int BATCH_SIZE = 1000;

    public static final int BATCH_COUNT = 100;

    public static final int HISTORY_SIZE = BATCH_SIZE * BATCH_COUNT;

    public enum Family {

        PRIMITIVE("primitives", "基础电路", 0.0D, 0.0D, 0.0D),

        CRYSTAL("crystals", "晶体电路", 0.20D, 0.40D, 0.60D),

        WETWARE("wetwares", "湿件电路", 0.20D, 0.40D, 0.60D),

        BIOWARE("bios", "生物活性电路", 0.20D, 0.40D, 0.60D),

        OPTICAL("opticals", "光学电路", 0.20D, 0.40D, 0.60D),

        EXOTIC("exotics", "奇异电路", 0.01D, 0.05D, 0.20D),

        COSMIC("cosmics", "寰宇电路", 0.01D, 0.05D, 0.20D),

        TEMPORAL("temporals", "超因果电路", 0.01D, 0.05D, 0.20D),

        SPECIAL("specials", "特殊电路", 0.01D, 0.05D, 0.20D);

        private final String key;
        private final String nameZh;
        private final double t1;
        private final double t2;
        private final double t3;

        Family(String key, String nameZh, double t1, double t2, double t3) {
            this.key = key;
            this.nameZh = nameZh;
            this.t1 = t1;
            this.t2 = t2;
            this.t3 = t3;
        }

        public String key() {
            return key;
        }

        public String nameZh() {
            return nameZh;
        }

        public boolean calibratable() {
            return t1 > 0.0D;
        }

        public double threshold(int tier) {
            return switch (tier) {
                case 1 -> t1;
                case 2 -> t2;
                case 3 -> t3;
                default -> 0.0D;
            };
        }

        public boolean mergedAway() {
            return this == SPECIAL;
        }

        public boolean specialStyleEffects() {
            return this == SPECIAL || this == EXOTIC || this == COSMIC || this == TEMPORAL;
        }

        public static Family[] barFamilies() {
            Family[] all = values();
            int n = 0;
            for (Family f : all) {
                if (!f.mergedAway()) {
                    n++;
                }
            }
            Family[] out = new Family[n];
            int i = 0;
            for (Family f : all) {
                if (!f.mergedAway()) {
                    out[i++] = f;
                }
            }
            return out;
        }

        public static Family of(ResourceLocation id) {
            if (id == null) {
                return PRIMITIVE;
            }
            String p = id.getPath().toLowerCase(Locale.ROOT);
            if (p.contains("pico") || p.contains("quantum")) {
                return TEMPORAL;
            }
            if (p.contains("wetware")) {
                return WETWARE;
            }
            if (p.contains("bioware") || p.contains("bio_processor") || p.contains("bioprocessor")) {
                return BIOWARE;
            }
            if (p.contains("optical")) {
                return OPTICAL;
            }
            if (p.contains("crystal")) {
                return CRYSTAL;
            }
            if (p.contains("exotic")) {
                return EXOTIC;
            }
            if (p.contains("cosmic")) {
                return COSMIC;
            }
            if (
                p.contains("temporal") || p.contains("suprachronal") || p.contains("spacetime") ||
                    p.contains("supracausal")
            ) {
                return TEMPORAL;
            }
            return PRIMITIVE;
        }

        public static Family of(ItemStack stack) {
            if (stack == null || stack.isEmpty()) {
                return PRIMITIVE;
            }
            return of(ForgeRegistries.ITEMS.getKey(stack.getItem()));
        }

        public int color() {
            return switch (this) {
                case PRIMITIVE -> 0x9E9E9E;
                case CRYSTAL -> 0x7FE7FF;
                case WETWARE -> 0x8AE234;
                case BIOWARE -> 0xFF8FD8;
                case OPTICAL -> 0xFFD54F;
                case EXOTIC -> 0xB388FF;
                case COSMIC -> 0x536DFE;
                case TEMPORAL -> 0xFF6E40;
                case SPECIAL -> 0xFFFFFF;
            };
        }
    }

    public static boolean whitelistMatches(ResourceLocation id, Collection<String> entries) {
        if (id == null || entries == null || entries.isEmpty()) {
            return false;
        }
        String full = id.toString();
        for (String entry : entries) {
            if (entry == null || entry.isEmpty()) {
                continue;
            }
            if (entry.endsWith("*")) {
                if (full.startsWith(entry.substring(0, entry.length() - 1))) {
                    return true;
                }
            } else if (full.equals(entry)) {
                return true;
            }
        }
        return false;
    }

    // cursor / cursorFill）—— 「最老的一整批 1000 条一起减掉」正是「占比上限 99.999%、100% 不可达」

    private final byte[] ring = new byte[HISTORY_SIZE];

    private int ringPos;

    private int totalAll;

    private int recorded;

    private final int[] familyTotals = new int[Family.values().length];

    /** 夹逼到 {@code [lo, hi]}（外部输入 NBT 一律先过这里）。 */
    private static int clamp(int v, int lo, int hi) {
        return v < lo ? lo : Math.min(v, hi);
    }

    private void recountFamilyTotals() {
        Arrays.fill(familyTotals, 0);
        int valid = clamp(totalAll, 0, HISTORY_SIZE);
        for (int i = 0; i < valid; i++) {
            familyTotals[ring[i]]++;
        }
        totalAll = valid;
    }

    private static final int RLE_SHIFT = 4;

    private static final int RLE_ORD_MASK = (1 << RLE_SHIFT) - 1;

    private int runEnd(int from) {
        byte v = ring[from];
        int j = from + 1;
        while (j < HISTORY_SIZE && ring[j] == v) {
            j++;
        }
        return j;
    }

    private int[] encodeRingRle() {
        int runs = 0;
        for (int i = 0; i < HISTORY_SIZE; i = runEnd(i)) {
            runs++;
        }
        int[] out = new int[runs];
        int n = 0;
        for (int i = 0; i < HISTORY_SIZE; i = runEnd(i)) {
            out[n++] = ((runEnd(i) - i) << RLE_SHIFT) | (ring[i] & RLE_ORD_MASK);
        }
        return out;
    }

    private boolean decodeRingRle(int[] rle) {
        if (rle == null || rle.length == 0) {
            return false;
        }
        int pos = 0;
        for (int packed : rle) {
            int len = packed >>> RLE_SHIFT;
            int ord = packed & RLE_ORD_MASK;
            if (len <= 0 || ord >= Family.values().length || pos + len > HISTORY_SIZE) {
                return false;
            }
            Arrays.fill(ring, pos, pos + len, (byte) ord);
            pos += len;
        }
        return pos == HISTORY_SIZE;
    }

    private void migrateLegacyBatches(CompoundTag tag) {
        int written = 0;
        for (int b = 0; b < BATCH_COUNT && written < HISTORY_SIZE; b++) {
            String key = "B" + b;
            if (!tag.contains(key)) {
                continue;
            }
            int[] arr = tag.getIntArray(key);
            int n = Math.min(arr.length, Family.values().length);
            for (int ord = 0; ord < n && written < HISTORY_SIZE; ord++) {
                int c = clamp(arr[ord], 0, HISTORY_SIZE - written);
                if (c <= 0) {
                    continue;
                }
                Arrays.fill(ring, written, written + c, (byte) ord);
                written += c;
            }
        }
        totalAll = written;
        ringPos = written % HISTORY_SIZE;
        recountFamilyTotals();
    }

    public void record(Family family) {
        record(family, 1);
    }

    public void record(Family family, int amount) {
        if (family == null || amount <= 0) {
            return;
        }
        recorded = (int) Math.min((long) HISTORY_SIZE, (long) recorded + (long) amount);
        final int ord = family.ordinal();
        if (amount >= HISTORY_SIZE) {
            Arrays.fill(ring, (byte) ord);
            Arrays.fill(familyTotals, 0);
            familyTotals[ord] = HISTORY_SIZE;
            totalAll = HISTORY_SIZE;
            ringPos = 0;
            return;
        }
        int remaining = amount;
        int space = HISTORY_SIZE - totalAll;
        if (space > 0) {
            int put = Math.min(space, remaining);
            int span = Math.min(put, HISTORY_SIZE - ringPos);
            Arrays.fill(ring, ringPos, ringPos + span, (byte) ord);
            if (put > span) {
                Arrays.fill(ring, 0, put - span, (byte) ord);
            }
            familyTotals[ord] += put;
            totalAll += put;
            ringPos = (ringPos + put) % HISTORY_SIZE;
            remaining -= put;
        }
        while (remaining > 0) {
            int span = Math.min(remaining, HISTORY_SIZE - ringPos);
            for (int i = 0; i < span; i++) {
                familyTotals[ring[ringPos + i]]--;
            }
            Arrays.fill(ring, ringPos, ringPos + span, (byte) ord);
            familyTotals[ord] += span;
            ringPos = (ringPos + span) % HISTORY_SIZE;
            remaining -= span;
        }
    }

    public int countOf(Family family) {
        return familyTotals[family.ordinal()];
    }

    public int total() {
        return totalAll;
    }

    public static boolean useFullWindowDenominator() {
        return GTLModularConfig.isNanochipCalibrationUseFullWindow();
    }

    public static double denominatorFor(long historyTotal, boolean fullWindow) {
        return fullWindow ? (double) HISTORY_SIZE : (double) Math.max(0L, historyTotal);
    }

    public double denominator() {
        return denominatorFor(total(), useFullWindowDenominator());
    }

    public static String denominatorModeKey(boolean fullWindow) {
        return fullWindow ? "gtlmodular.nanochip.calibration.denominator.vanilla" :
            "gtlmodular.nanochip.calibration.denominator.recorded";
    }

    public double percentage(Family family) {
        double den = denominator();
        return den <= 0.0D ? 0.0D : countOf(family) / den;
    }

    public int tierOf(Family family) {
        if (!family.calibratable()) {
            return 0;
        }
        double pct = percentage(family);
        int tier = 0;
        for (int t = 1; t <= 3; t++) {
            if (family.threshold(t) > 0.0D && pct >= family.threshold(t)) {
                tier = t;
            }
        }
        return tier;
    }

    public Family activeFamily() {
        Family best = null;
        int bestTier = 0;
        int bestCount = -1;
        for (Family f : Family.values()) {
            if (f.mergedAway()) {
                continue;
            }
            int t = tierOf(f);
            if (t <= 0) {
                continue;
            }
            int c = countOf(f);
            if (t > bestTier || (t == bestTier && c > bestCount)) {
                best = f;
                bestTier = t;
                bestCount = c;
            }
        }
        return best;
    }

    public int activeTier() {
        Family f = activeFamily();
        return f == null ? 0 : tierOf(f);
    }

    public double euMultiplier() {
        Family active = activeFamily();
        if (active == null || active == Family.SPECIAL || active.specialStyleEffects()) {
            return 1.0D;
        }
        return tierOf(active) >= 1 ? 0.8D : 1.0D;
    }

    public double durationMultiplier(Family recipeFamily) {
        Family active = activeFamily();
        if (active == null || recipeFamily == null || active != recipeFamily) {
            return 1.0D;
        }
        int tier = tierOf(active);
        if (active == Family.SPECIAL || active.specialStyleEffects()) {
            return switch (tier) {
                case 1 -> 0.80D;
                case 2 -> 0.60D;
                case 3 -> 0.50D;
                default -> 1.0D;
            };
        }
        return tier >= 2 ? 0.8D : 1.0D;
    }

    public boolean specialActive(Family family) {
        return activeFamily() == family && tierOf(family) >= 3;
    }

    /** 一行摘要（同步到客户端显示）。 */
    public String summary() {
        Family active = activeFamily();
        if (active == null) {
            return "未校准 · 历史 " + total() + " / " + HISTORY_SIZE + " 个电路";
        }
        return active.nameZh() + " 第 " + tierOf(active) + " 档 · 占比 " +
            String.format(Locale.ROOT, "%.2f", percentage(active) * 100.0D) + "%";
    }

    public String breakdown() {
        StringBuilder sb = new StringBuilder();
        for (Family f : Family.values()) {
            if (f.mergedAway()) {
                continue;
            }
            int c = countOf(f);
            if (c <= 0) {
                continue;
            }
            if (sb.length() > 0) {
                sb.append("｜");
            }
            sb.append(f.nameZh())
                .append(' ')
                .append(String.format(Locale.ROOT, "%.2f", percentage(f) * 100.0D))
                .append('%');
        }
        return sb.toString();
    }

    public double batchProgress() {
        return (ringPos % BATCH_SIZE) / (double) BATCH_SIZE;
    }

    public int clear() {
        int before = totalAll;
        Arrays.fill(ring, (byte) 0);
        Arrays.fill(familyTotals, 0);
        totalAll = 0;
        recorded = 0;
        ringPos = 0;
        return before;
    }

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putInt("Cursor", ringPos);
        tag.putInt("Fill", ringPos % BATCH_SIZE);
        tag.putInt("Recorded", recorded);
        tag.putInt("Total", totalAll);
        tag.putIntArray("RingRLE", encodeRingRle());
        return tag;
    }

    public void load(CompoundTag tag) {
        Arrays.fill(ring, (byte) 0);
        Arrays.fill(familyTotals, 0);
        totalAll = 0;
        ringPos = 0;
        recorded = 0;

        recorded = clamp(tag.getInt("Recorded"), 0, HISTORY_SIZE);
        if (tag.contains("RingRLE")) {
            if (decodeRingRle(tag.getIntArray("RingRLE"))) {
                totalAll = clamp(tag.getInt("Total"), 0, HISTORY_SIZE);
                ringPos = clamp(tag.getInt("Cursor"), 0, HISTORY_SIZE - 1);
                if (totalAll < HISTORY_SIZE) {
                    ringPos = totalAll;
                }
                recountFamilyTotals();
            }
            return;
        }
        migrateLegacyBatches(tag);
    }
}
