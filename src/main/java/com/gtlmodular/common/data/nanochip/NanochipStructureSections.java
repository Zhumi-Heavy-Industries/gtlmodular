package com.gtlmodular.common.data.nanochip;

import com.gregtechceu.gtceu.api.pattern.MultiblockState;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import com.gtlmodular.common.data.AddCompatBlocks;
import com.gtlmodular.common.data.NanochipBlocks;
import com.gtlmodular.common.data.nanochip.NanochipComplexPattern.ModuleControllerSlot;
import com.gtlmodular.common.machine.nanochip.NanochipModuleKind;
import com.tterrag.registrate.util.entry.BlockEntry;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import static com.gtlmodular.common.data.nanochip.NanochipComplexPattern.AIR;
import static com.gtlmodular.common.data.nanochip.NanochipComplexPattern.FIREWALL;
import static com.gtlmodular.common.data.nanochip.NanochipComplexPattern.FRAME;
import static com.gtlmodular.common.data.nanochip.NanochipComplexPattern.GLASS;
import static com.gtlmodular.common.data.nanochip.NanochipComplexPattern.HATCH;
import static com.gtlmodular.common.data.nanochip.NanochipComplexPattern.IGNORED;
import static com.gtlmodular.common.data.nanochip.NanochipComplexPattern.MATRIX;
import static com.gtlmodular.common.data.nanochip.NanochipComplexPattern.MESH;
import static com.gtlmodular.common.data.nanochip.NanochipComplexPattern.MODULE_SLOT;
import static com.gtlmodular.common.data.nanochip.NanochipComplexPattern.MODULE_SLOT_NAME;
import static com.gtlmodular.common.data.nanochip.NanochipComplexPattern.NAC_SLICES;
import static com.gtlmodular.common.data.nanochip.NanochipComplexPattern.REINFORCEMENT;
import static com.gtlmodular.common.data.nanochip.NanochipComplexPattern.TOWER_SPACE;
import static com.gtlmodular.common.data.nanochip.NanochipComplexPattern.block;
import static com.gtlmodular.common.data.nanochip.NanochipComplexPattern.decode;

public final class NanochipStructureSections {

    private NanochipStructureSections() {}

    public static final int NAC_W = 63;
    public static final int NAC_H = 49;
    public static final int NAC_D = 63;

    public static final int MOD_W = 7;
    public static final int MOD_H = 3;
    public static final int MOD_D = 7;

    public static final int NAC_CTRL_X = 31;
    public static final int NAC_CTRL_ROW = 8;
    public static final int NAC_CTRL_Z = 32;

    public static final int MOD_CTRL_X = 3;
    public static final int MOD_CTRL_ROW = 2;

    public static final int MOD_CTRL_Z = 6;

    public static List<BlockPos> moduleSlotsOf(MultiblockState state) {
        if (state == null) {
            return List.of();
        }
        Map<Long, Set<String>> slots = state.getMatchContext().get("slots");
        if (slots == null || slots.isEmpty()) {
            return List.of();
        }
        List<BlockPos> out = new ArrayList<>();
        for (Map.Entry<Long, Set<String>> entry : slots.entrySet()) {
            Set<String> names = entry.getValue();
            if (names != null && names.contains(MODULE_SLOT_NAME)) {
                out.add(BlockPos.of(entry.getKey()));
            }
        }
        return out;
    }

    @Deprecated
    private static BlockPos patternToHostOffset(int x, int rowFromBottom, int z) {
        return new BlockPos(NAC_CTRL_X - x, rowFromBottom - NAC_CTRL_ROW, NAC_CTRL_Z - z);
    }

    private static volatile List<ModuleControllerSlot> moduleControllerCache;

    public static final boolean NAC_MODULE_SLOTS_CANONICAL_MINUS_Z = true;

    private static final ModuleControllerSlot[] NAC_MODULE_PREVIEW_SLOTS = {
        new ModuleControllerSlot(null, new BlockPos(-23, -6, -10), Direction.NORTH),
        new ModuleControllerSlot(null, new BlockPos(-23, -6, 6), Direction.NORTH),
        new ModuleControllerSlot(null, new BlockPos(-17, -6, -19), Direction.NORTH),
        new ModuleControllerSlot(null, new BlockPos(-17, -6, 15), Direction.NORTH),
        new ModuleControllerSlot(null, new BlockPos(-8, -6, -25), Direction.NORTH),
        new ModuleControllerSlot(null, new BlockPos(-8, -6, 21), Direction.NORTH),
        new ModuleControllerSlot(null, new BlockPos(8, -6, -25), Direction.NORTH),
        new ModuleControllerSlot(null, new BlockPos(8, -6, 21), Direction.NORTH),
        new ModuleControllerSlot(null, new BlockPos(17, -6, -19), Direction.NORTH),
        new ModuleControllerSlot(null, new BlockPos(17, -6, 15), Direction.NORTH),
        new ModuleControllerSlot(null, new BlockPos(23, -6, -10), Direction.NORTH),
        new ModuleControllerSlot(null, new BlockPos(23, -6, 6), Direction.NORTH),
    };

    private static final ModuleControllerSlot[] NAC_MODULE_PREVIEW_SLOTS_OUTWARD_EDGES = {
        new ModuleControllerSlot(null, new BlockPos(-26, -6, -7), Direction.WEST),
        new ModuleControllerSlot(null, new BlockPos(-26, -6, 9), Direction.WEST),
        new ModuleControllerSlot(null, new BlockPos(-20, -6, -16), Direction.WEST),
        new ModuleControllerSlot(null, new BlockPos(-20, -6, 18), Direction.WEST),
        new ModuleControllerSlot(null, new BlockPos(-8, -6, -25), Direction.NORTH),
        new ModuleControllerSlot(null, new BlockPos(-8, -6, 27), Direction.SOUTH),
        new ModuleControllerSlot(null, new BlockPos(8, -6, -25), Direction.NORTH),
        new ModuleControllerSlot(null, new BlockPos(8, -6, 27), Direction.SOUTH),
        new ModuleControllerSlot(null, new BlockPos(20, -6, -16), Direction.EAST),
        new ModuleControllerSlot(null, new BlockPos(20, -6, 18), Direction.EAST),
        new ModuleControllerSlot(null, new BlockPos(26, -6, -7), Direction.EAST),
        new ModuleControllerSlot(null, new BlockPos(26, -6, 9), Direction.EAST),
    };

    public static List<ModuleControllerSlot> moduleControllerOffsets() {
        List<ModuleControllerSlot> cached = moduleControllerCache;
        if (cached != null) {
            return cached;
        }
        ModuleControllerSlot[] table = NAC_MODULE_SLOTS_CANONICAL_MINUS_Z ? NAC_MODULE_PREVIEW_SLOTS :
            NAC_MODULE_PREVIEW_SLOTS_OUTWARD_EDGES;
        List<NanochipModuleKind> kinds = List.of(NanochipModuleKind.values());
        List<ModuleControllerSlot> built = new ArrayList<>(table.length);
        for (int i = 0; i < table.length; i++) {
            ModuleControllerSlot slot = table[i];
            String moduleId = kinds.isEmpty() ? null : kinds.get(i % kinds.size()).machineId();
            built.add(new ModuleControllerSlot(moduleId, slot.offset(), slot.front()));
        }
        moduleControllerCache = List.copyOf(built);
        return moduleControllerCache;
    }

    private static final int NAC_TABLE_SIZE = 12;

    /** 已停用：仅在死的反推里用过。见上方"2026-10 已停用"整段说明。 */
    @Deprecated
    private static final int MAX_AXIAL_DISTANCE = 3;

    /** 已停用：仅在死的反推里用过。见上方"2026-10 已停用"整段说明。 */
    @Deprecated
    private static final int EXPECTED_BASE_COUNT = 12;

    @Deprecated
    private static List<ModuleControllerSlot> deriveModuleControllerOffsets() {
        String[][] aisles = decode(NAC_SLICES, NAC_H, NAC_W);
        Set<Long> fCells = new HashSet<>();
        for (int z = 0; z < aisles.length; z++) {
            String[] slice = aisles[z];
            if (slice == null) {
                continue;
            }
            for (int row = 0; row < slice.length; row++) {
                String rowStr = slice[row];
                if (rowStr == null) {
                    continue;
                }
                for (int x = 0; x < rowStr.length(); x++) {
                    if (rowStr.charAt(x) == MODULE_SLOT) {
                        fCells.add(new BlockPos(x, row, z).asLong());
                    }
                }
            }
        }
        if (fCells.isEmpty()) {
            throw new IllegalStateException("主机图案（NAC_SLICES）里一个 F（模块位）都没有");
        }
        List<BlockPos> centres = new ArrayList<>();
        long sumX = 0;
        long sumZ = 0;
        for (long packed : fCells) {
            BlockPos c = BlockPos.of(packed);
            if (isBaseCentre(fCells, c)) {
                centres.add(c);
                sumX += c.getX();
                sumZ += c.getZ();
            }
        }
        if (centres.size() != EXPECTED_BASE_COUNT) {
            throw new IllegalStateException(
                "基座中心判据命中 " + centres.size() + " 个（期望 " + EXPECTED_BASE_COUNT + "）⇒ 模块预览位点不可信"
            );
        }
        double centreX = (double) sumX / centres.size();
        double centreZ = (double) sumZ / centres.size();
        List<NanochipModuleKind> kinds = List.of(NanochipModuleKind.values());
        List<ModuleControllerSlot> out = new ArrayList<>(centres.size());
        for (int i = 0; i < centres.size(); i++) {
            BlockPos base = centres.get(i);
            BlockPos best = null;
            double bestDist = -1.0D;
            for (
                int[] d : new int[][] {
                    { MAX_AXIAL_DISTANCE, 0 },
                    { -MAX_AXIAL_DISTANCE, 0 },
                    { 0, MAX_AXIAL_DISTANCE },
                    { 0, -MAX_AXIAL_DISTANCE }
                }
            ) {
                BlockPos edge = base.offset(d[0], 0, d[1]);
                if (!fCells.contains(edge.asLong())) {
                    continue;
                }
                double dx = edge.getX() - centreX;
                double dz = edge.getZ() - centreZ;
                double dist = dx * dx + dz * dz;
                if (dist > bestDist) {
                    bestDist = dist;
                    best = edge;
                }
            }
            if (best == null) {
                throw new IllegalStateException("基座 " + base.toShortString() + " 找不到朝外的模块位");
            }
            int fx = base.getX() - best.getX();
            int fz = base.getZ() - best.getZ();
            Direction front = patternDirToHostFront(Integer.signum(fx), Integer.signum(fz));
            String moduleId = kinds.get(i % kinds.size()).machineId();
            out.add(
                new ModuleControllerSlot(
                    moduleId,
                    patternToHostOffset(best.getX(), best.getY(), best.getZ()),
                    front
                )
            );
        }
        out.sort(
            Comparator.comparingInt((ModuleControllerSlot s) -> s.offset().getX())
                .thenComparingInt(s -> s.offset().getY())
                .thenComparingInt(s -> s.offset().getZ())
        );
        return List.copyOf(out);
    }

    @Deprecated
    private static boolean isBaseCentre(Set<Long> fCells, BlockPos c) {
        return fCells.contains(c.offset(MAX_AXIAL_DISTANCE, 0, 0).asLong()) &&
            fCells.contains(c.offset(-MAX_AXIAL_DISTANCE, 0, 0).asLong()) &&
            fCells.contains(c.offset(0, 0, MAX_AXIAL_DISTANCE).asLong()) &&
            fCells.contains(c.offset(0, 0, -MAX_AXIAL_DISTANCE).asLong());
    }

    @Deprecated
    private static Direction patternDirToHostFront(int signX, int signZ) {
        if (signX > 0) {
            return Direction.EAST;
        }
        if (signX < 0) {
            return Direction.WEST;
        }
        if (signZ > 0) {
            return Direction.SOUTH;
        }
        if (signZ < 0) {
            return Direction.NORTH;
        }
        return Direction.NORTH;
    }

    private static int[] counts;

    private static int[] counts() {
        if (counts == null) {
            int[] c = new int[128];
            for (String slice : NAC_SLICES) {
                if (slice.isEmpty()) {
                    continue;
                }
                for (String entry : slice.split(";")) {
                    int second = entry.indexOf(',', entry.indexOf(',') + 1);
                    String content = entry.substring(second + 1);
                    for (int i = 0; i < content.length(); i++) {
                        c[content.charAt(i)]++;
                    }
                }
            }
            counts = c;
        }
        return counts;
    }

    public static int countOf(char ch) {
        int[] c = counts();
        return ch < c.length ? c[ch] : 0;
    }

    public static int blockCount() {
        int total = 0;
        int[] c = counts();
        for (int i = 0; i < c.length; i++) {
            if (i != ' ') {
                total += c[i];
            }
        }
        return total;
    }

    public static Component structureSummary() {
        MutableComponent out = Component.literal(
            String.format(
                Locale.ROOT,
                "§7%d×%d×%d，原版 1:1，共 %d 个方块：",
                NAC_W,
                NAC_H,
                NAC_D,
                blockCount()
            )
        );
        appendEntry(out, MESH, NanochipBlocks.MESH_INTERFACE_CASING, true);
        appendEntry(out, REINFORCEMENT, NanochipBlocks.REINFORCEMENT_CASING, false);
        appendEntry(out, GLASS, AddCompatBlocks.NANOCHIP_COMPLEX_GLASS, false);
        appendEntry(out, MATRIX, NanochipBlocks.COMPUTATIONAL_MATRIX_CASING, false);
        appendEntry(out, FIREWALL, NanochipBlocks.FIREWALL_PROJECTION_CASING, false);
        out.append(Component.literal(" §7· 硅岩框架§f" + countOf(FRAME)));
        out.append(Component.literal("§7 · 控制器在自底往上第 §f" + (NAC_CTRL_ROW + 1) + "§7 层"));
        return out;
    }

    public static Component materialList() {
        MutableComponent out = Component.empty();
        appendEntry(out, MESH, NanochipBlocks.MESH_INTERFACE_CASING, true);
        appendEntry(out, REINFORCEMENT, NanochipBlocks.REINFORCEMENT_CASING, false);
        appendEntry(out, GLASS, AddCompatBlocks.NANOCHIP_COMPLEX_GLASS, false);
        appendEntry(out, MATRIX, NanochipBlocks.COMPUTATIONAL_MATRIX_CASING, false);
        appendEntry(out, FIREWALL, NanochipBlocks.FIREWALL_PROJECTION_CASING, false);
        out.append(Component.literal(" 硅岩框架 §7gtceu:naquadah_frame§f" + countOf(FRAME)));
        return out;
    }

    private static Component blockName(BlockEntry<? extends Block> entry) {
        ResourceLocation id = entry.getId();
        return Component.translatable("block." + id.getNamespace() + "." + id.getPath());
    }

    private static void appendEntry(
        MutableComponent out, char ch, BlockEntry<? extends Block> entry, boolean first
    ) {
        if (!first) {
            out.append(Component.literal(" §7· "));
        }
        out.append(blockName(entry));
        out.append(Component.literal(" §f" + countOf(ch)));
    }

    private static void appendEntry(
        MutableComponent out, char ch, ResourceLocation id, boolean first
    ) {
        if (!first) {
            out.append(Component.literal(" §7· "));
        }
        out.append(Component.translatable("block." + id.getNamespace() + "." + id.getPath()));
        out.append(Component.literal(" §f" + countOf(ch)));
    }

    // **镜像不是旋转** ⇒ 必须枚举 **4 × 2 = 8 个元素**（只枚举 4 个会把结论说错，O.53 的教训）。

    private static volatile int[][] STRICT_CELLS;

    /** 只认唯一方块判定的字符；其它字符返回 {@code null}（多解格不参与清单，避免误报）。 */
    private static Block strictBlockFor(char ch) {
        return switch (ch) {
            case FIREWALL -> block(NanochipBlocks.FIREWALL_PROJECTION_CASING);
            case MESH -> block(NanochipBlocks.MESH_INTERFACE_CASING);
            case REINFORCEMENT -> block(NanochipBlocks.REINFORCEMENT_CASING);
            case GLASS -> AddCompatBlocks.glassBlock();
            case MATRIX -> block(NanochipBlocks.COMPUTATIONAL_MATRIX_CASING);
            default -> null;
        };
    }

    private interface NacCellSink {

        void accept(int x, int row, int z, char ch);
    }

    private static void forEachNacCell(NacCellSink sink) {
        for (int z = 0; z < NAC_SLICES.length; z++) {
            String slice = NAC_SLICES[z];
            if (slice == null) {
                continue;
            }
            for (String grp : slice.split(";")) {
                String g = grp.trim();
                if (g.isEmpty()) {
                    continue;
                }
                int c1 = g.indexOf(',');
                int c2 = c1 < 0 ? -1 : g.indexOf(',', c1 + 1);
                if (c2 < 0) {
                    continue;
                }
                int row, pad;
                try {
                    row = Integer.parseInt(g.substring(0, c1).trim());
                    pad = Integer.parseInt(g.substring(c1 + 1, c2).trim());
                } catch (NumberFormatException e) {
                    continue;
                }
                String content = g.substring(c2 + 1);
                for (int i = 0; i < content.length(); i++) {
                    sink.accept(pad + i, row, z, content.charAt(i));
                }
            }
        }
    }

    private static int[][] strictCells() {
        int[][] local = STRICT_CELLS;
        if (local != null) {
            return local;
        }
        List<int[]> out = new ArrayList<>();
        forEachNacCell(
            (x, row, z, ch) -> {
                if (strictBlockFor(ch) != null) {
                    out.add(new int[] { x, row, z, ch });
                }
            }
        );
        local = out.toArray(new int[0][]);
        STRICT_CELLS = local;
        return local;
    }

    public static void elementOffset(int element, int wx, int wy, int wz, int[] out) {
        int dx, dz;
        switch (element) {
            case 1 -> {
                dx = wz;
                dz = -wx;
            }
            case 2 -> {
                dx = -wx;
                dz = -wz;
            }
            case 3 -> {
                dx = -wz;
                dz = wx;
            }
            case 4 -> {
                dx = -wx;
                dz = wz;
            }
            case 5 -> {
                dx = wx;
                dz = -wz;
            }
            case 6 -> {
                dx = wz;
                dz = wx;
            }
            case 7 -> {
                dx = -wz;
                dz = -wx;
            }
            default -> {
                dx = wx;
                dz = wz;
            }
        }
        out[0] = dx;
        out[1] = wy;
        out[2] = dz;
    }

    public static List<String> auditStructure(Level level, BlockPos controller, int max) {
        List<String> lines = new ArrayList<>();
        try {
            if (level == null || controller == null || max <= 0) {
                return lines;
            }
            int[][] cells = strictCells();
            if (cells.length == 0) {
                return lines;
            }
            int step = Math.max(1, cells.length / 128);
            int bestElement = -1, bestScore = -1;
            int[] off = new int[3];
            for (int e = 0; e < 8; e++) {
                int score = 0, seen = 0;
                for (int i = 0; i < cells.length; i += step) {
                    int[] c = cells[i];
                    elementOffset(
                        e, NAC_CTRL_X - c[0], c[1] - NAC_CTRL_ROW, NAC_CTRL_Z - c[2], off
                    );
                    BlockPos pos = controller.offset(off[0], off[1], off[2]);
                    if (!level.isLoaded(pos)) {
                        seen++;
                        continue;
                    }
                    seen++;
                    Block want = strictBlockFor((char) c[3]);
                    if (want != null && level.getBlockState(pos).is(want)) {
                        score++;
                    }
                }
                if (seen > 0 && score > bestScore) {
                    bestScore = score;
                    bestElement = e;
                }
            }
            if (bestElement < 0) {
                return lines;
            }
            int bad = 0;
            for (int[] c : cells) {
                elementOffset(
                    bestElement,
                    NAC_CTRL_X - c[0],
                    c[1] - NAC_CTRL_ROW,
                    NAC_CTRL_Z - c[2],
                    off
                );
                BlockPos pos = controller.offset(off[0], off[1], off[2]);
                if (!level.isLoaded(pos)) {
                    continue;
                }
                Block want = strictBlockFor((char) c[3]);
                if (want == null) {
                    continue;
                }
                BlockState actual = level.getBlockState(pos);
                if (actual.is(want)) {
                    continue;
                }
                bad++;
                if (lines.size() < max) {
                    lines.add(
                        String.format(
                            Locale.ROOT,
                            "(%d, %d, %d) 需要 %s，实际 %s [图案 '%c']",
                            pos.getX(),
                            pos.getY(),
                            pos.getZ(),
                            want.getName().getString(),
                            actual.getBlock().getName().getString(),
                            (char) c[3]
                        )
                    );
                }
            }
            if (bad > lines.size()) {
                lines.add("…… 共 " + bad + " 格不符（只列了前 " + lines.size() + " 格）");
            }
            return lines;
        } catch (Throwable t) {
            return lines;
        }
    }

    // 坐标表必须与图案同源 —— 两份各写一遍，一旦分叉就是「预检与图案脱节 ⇒ 合法结构永不成形」。

    public static final int IDENTITY_ROLE_MESH = 0;
    public static final int IDENTITY_ROLE_REINFORCEMENT = 1;
    public static final int IDENTITY_ROLE_FIREWALL = 2;
    public static final int IDENTITY_ROLE_GLASS = 3;
    public static final int IDENTITY_ROLE_MATRIX = 4;

    /** 身份格角色码：模块的空格位（{@code where(AIR, air())} ⇒ 必须为空；判定用 {@code Level.isEmptyBlock}）。 */
    public static final int IDENTITY_ROLE_AIR = 5;

    private static int hostRoleOf(char ch) {
        return switch (ch) {
            case FIREWALL -> IDENTITY_ROLE_FIREWALL;
            case MESH -> IDENTITY_ROLE_MESH;
            case REINFORCEMENT -> IDENTITY_ROLE_REINFORCEMENT;
            case GLASS -> IDENTITY_ROLE_GLASS;
            case MATRIX -> IDENTITY_ROLE_MATRIX;
            default -> -1;
        };
    }

    public static int[] hostIdentityCells() {
        int[][] cells = strictCells();
        int[] out = new int[cells.length * 4];
        int n = 0;
        for (int[] c : cells) {
            int role = hostRoleOf((char) c[3]);
            if (role < 0) {
                continue;
            }
            out[n++] = c[0];
            out[n++] = c[1];
            out[n++] = c[2];
            out[n++] = role;
        }
        return Arrays.copyOf(out, n);
    }

    public static int[] hostCapabilityCells() {
        List<int[]> cells = new ArrayList<>();
        forEachNacCell(
            (x, row, z, ch) -> {
                if (ch == MODULE_SLOT || ch == HATCH || ch == IGNORED) {
                    cells.add(new int[] { x, row, z });
                }
            }
        );
        int[] out = new int[cells.size() * 3];
        for (int i = 0; i < cells.size(); i++) {
            int[] c = cells.get(i);
            out[i * 3] = c[0];
            out[i * 3 + 1] = c[1];
            out[i * 3 + 2] = c[2];
        }
        return out;
    }

    public static int[] hostCheckCells() {
        List<int[]> cells = new ArrayList<>();
        forEachNacCell(
            (x, row, z, ch) -> {
                if (ch == AIR || ch == TOWER_SPACE || ch == IGNORED) {
                    return;
                }
                cells.add(new int[] { x, row, z });
            }
        );
        int[] out = new int[cells.size() * 3];
        for (int i = 0; i < cells.size(); i++) {
            int[] c = cells.get(i);
            out[i * 3] = c[0];
            out[i * 3 + 1] = c[1];
            out[i * 3 + 2] = c[2];
        }
        return out;
    }
}
