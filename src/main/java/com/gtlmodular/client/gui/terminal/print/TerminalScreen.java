package com.gtlmodular.client.gui.terminal.print;

import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.machine.multiblock.MultiblockControllerMachine;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;

import com.gtlmodular.client.ShanhaiStructureHighlightClient;
import com.gtlmodular.client.ShanhaiTerminalReportClient;
import com.gtlmodular.client.gui.terminal.print.TerminalTheme.Fam;
import com.gtlmodular.client.gui.terminal.print.TerminalTheme.Page;
import com.gtlmodular.common.data.GTLModularItems;
import com.gtlmodular.common.item.ShanhaiUltimateTerminalConfig;
import com.gtlmodular.common.item.terminal.ShanhaiChamberClassifier;
import com.gtlmodular.common.item.terminal.ShanhaiTerminalReport;
import com.gtlmodular.network.GTLModularNetwork;
import com.gtlmodular.network.OpenEcoSubsystemPacket;
import com.gtlmodular.network.ShanhaiStructureHighlightPacket;
import com.gtlmodular.network.UltimateTerminalConfigPacket;
import com.gtlmodular.network.UltimateTerminalConfigPacket.Field;
import com.mojang.math.Axis;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;

public final class TerminalScreen extends Screen {

    public record Hit(
        float x, float y, float w, float h, String label, boolean ink, Runnable action
    ) {}

    public record ReportRow(
        String category,
        String name,
        int count,
        int color,
        List<BlockPos> coords,
        boolean expandable
    ) {}

    public record Target(float x, float y, float w, float h, String label, boolean ink) {}

    private final InteractionHand hand;
    private final boolean preview;

    public Page page = Page.MAIN;
    public float scale = 1f;
    public float originX;
    public float originY;
    public float mouseX;
    public float mouseY;
    public float seconds;

    public String playerName = "wangxiaoai";
    public String machineName = "待扫描目标";
    public String boundAeText = "OVERWORLD 128, 64, -37";
    public String tierName = "恒星炽热外壳";
    public String tierPicked = "";
    public String family = "sc";
    public int tierIndex;
    public int repeat = 1;
    public int placed = 5;
    public int placeCount = 96;
    public int conflictCount = 12;
    public int missingCount = 8;
    public boolean boundAe = true;
    public boolean boundEco;
    public boolean switchesView;
    public boolean tierOpen;
    public boolean layerOpen;
    public boolean showBoxes;
    public int layerDraft = 1;
    public int filter;
    public int reportScroll;
    public int reportOmitted;
    public final int[] flags = { 1, 1, 0, 1, 0, 0, 1, 0 };
    public final boolean[] chamberOn = { true, true, true, false, true, false, true, false };
    public final int[] chamberRequired = new int[8];
    public List<ReportRow> reportRows = new ArrayList<>();
    public boolean[] expanded = new boolean[0];

    private final List<Hit> hits = new ArrayList<>();
    private int overlayHitStart = -1;

    /** 当前正在绘制的内容层（页框/正文/弹层）的纵向位移；命中注册必须带上它，否则过场 0.55s 内点击范围比画面高 5px。 */
    private float hitOffsetY;

    private final TerminalReticle reticle = new TerminalReticle();
    private final MineMenu menu = new MineMenu();
    private long openedAt;
    private long lastPerfLogAt;
    private boolean reportDefaultApplied;
    private Page drawnPage;
    private long pageSwitchAt;
    private Page prevDrawnPage = Page.MAIN;
    private final TerminalTransition transition = new TerminalTransition();
    private @Nullable ShanhaiTerminalReport report;
    private final @Nullable ShanhaiTerminalReport forcedReport;

    public TerminalScreen(InteractionHand hand, boolean preview) {
        this(hand, preview, null);
    }

    public TerminalScreen(@Nullable ShanhaiTerminalReport forcedReport) {
        this(null, false, forcedReport);
    }

    private TerminalScreen(
        InteractionHand hand,
        boolean preview,
        @Nullable ShanhaiTerminalReport forcedReport
    ) {
        super(Component.literal("哦鲸鲸终端"));
        this.hand = hand;
        this.preview = preview;
        this.forcedReport = forcedReport;
        if (forcedReport != null) this.page = Page.REPORT;
    }

    private static final class MineMenu {

        float px, py, tx, ty;
    }

    @Override
    protected void init() {
        super.init();
        this.scale = Math.min(
            1f,
            Math.min((width - 8f) / TerminalTheme.W, (height - 8f) / TerminalTheme.H)
        );
        // 原点必须落在整数 GUI 像素上：半像素起始会让整张纸的字形被重采样，看着整体发糊。
        this.originX = Math.round((width - TerminalTheme.W * scale) / 2f);
        this.originY = Math.round((height - TerminalTheme.H * scale) / 2f);
        this.openedAt = System.nanoTime();
        hideCursor();
        loadState();
    }

    private boolean cursorHidden;

    private void hideCursor() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.getWindow() == null) return;
        GLFW.glfwSetInputMode(
            mc.getWindow().getWindow(), GLFW.GLFW_CURSOR, GLFW.GLFW_CURSOR_HIDDEN
        );
        cursorHidden = true;
    }

    private void restoreCursor() {
        if (!cursorHidden) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.getWindow() != null) {
            GLFW.glfwSetInputMode(
                mc.getWindow().getWindow(), GLFW.GLFW_CURSOR, GLFW.GLFW_CURSOR_NORMAL
            );
        }
        cursorHidden = false;
    }

    private void loadState() {
        // 否则（预览/未手持/报告直达）一律保持网页端的「待扫描目标」。
        machineName = "待扫描目标";
        if (preview) {
            reportRows = sampleRows();
            expanded = new boolean[reportRows.size()];
            if (expanded.length > 0) expanded[0] = true;
            return;
        }
        if (forcedReport != null) {
            if (Minecraft.getInstance().player != null) {
                playerName = Minecraft.getInstance().player.getGameProfile().getName();
            }
            applyReport(forcedReport);
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) playerName = mc.player.getGameProfile().getName();
        ItemStack stack = heldStack();
        if (stack.isEmpty()) {
            reportRows = sampleRows();
            expanded = new boolean[reportRows.size()];
            return;
        }
        repeat = Math.max(1, ShanhaiUltimateTerminalConfig.getRepeatCount(stack));
        flags[0] = ShanhaiUltimateTerminalConfig.isMirrored(stack) ? 1 : 0;
        flags[1] = ShanhaiUltimateTerminalConfig.isReplaceMode(stack) ? 1 : 0;
        flags[2] = ShanhaiUltimateTerminalConfig.isAbsoluteReplaceMode(stack) ? 1 : 0;
        flags[3] = ShanhaiUltimateTerminalConfig.isAeMode(stack) ? 1 : 0;
        flags[4] = ShanhaiUltimateTerminalConfig.isOrderMode(stack) ? 1 : 0;
        flags[5] = ShanhaiUltimateTerminalConfig.isNoChamberMode(stack) ? 1 : 0;
        flags[6] = ShanhaiUltimateTerminalConfig.isDismantleMode(stack) ? 1 : 0;
        flags[7] = ShanhaiUltimateTerminalConfig.isModuleCheckMode(stack) ? 1 : 0;
        family = ShanhaiUltimateTerminalConfig.getReplacementFamily(stack);
        tierIndex = ShanhaiUltimateTerminalConfig.getReplacementTier(stack, family);
        tierIndex = Math.max(0, Math.min(tierIndex, TerminalTierPanel.count(family) - 1));
        tierName = TerminalTierPanel.nameForRaw(family, tierIndex);
        boundAe = ShanhaiUltimateTerminalConfig.getBoundAe(stack) != null;
        boundEco = ShanhaiUltimateTerminalConfig.getBoundEco(stack) != null;
        var ae = ShanhaiUltimateTerminalConfig.getBoundAe(stack);
        if (ae != null) boundAeText = ae.dimension().location() + " " + ae.pos().toShortString();
        if (family == null || family.isEmpty()) family = "sc";

        // 主机名：读物品上绑定的控制器，但**必须**本次登录扫描过才算数。
        // 绑定坐标是写在物品 NBT 里的（跨存档/重启保留），直接拿来显示的话，重进游戏后
        machineName = "待扫描目标";
        var ctrl = ShanhaiUltimateTerminalConfig.getBoundController(stack);
        if (ctrl != null && mc.level != null && scannedThisSession(ctrl.pos())) {
            var machine = MetaMachine.getMachine(mc.level, ctrl.pos());
            if (machine instanceof MultiblockControllerMachine controller) {
                var def = controller.getDefinition();
                if (def != null)
                    machineName = stripColorCodes(def.asStack().getHoverName().getString());
            }
        }

        applyReport(ShanhaiTerminalReportClient.latestScan());
    }

    private static boolean scannedThisSession(BlockPos pos) {
        ShanhaiTerminalReport r = ShanhaiTerminalReportClient.latestScan();
        return r != null && r.type() == ShanhaiTerminalReport.Type.SCAN && pos.equals(r.target());
    }

    private void applyReport(ShanhaiTerminalReport r) {
        report = r;
        placed = 0;
        if (r != null) {
            int[] c = r.counts();
            if (c.length >= 5) {
                missingCount = Math.max(0, c[0]);
                conflictCount = Math.max(0, c[2]);
                placeCount = Math.max(0, c[4]);
                for (int i = 0; i < chamberRequired.length; i++) {
                    chamberRequired[i] = c.length > 5 + i ? Math.max(0, c[5 + i]) : 0;
                }
            } else if (c.length >= 3) {
                placeCount = c[0];
                conflictCount = c[1];
                missingCount = c[2];
            }
            long groupStart = System.nanoTime();
            reportRows = groupReport(r);
            long groupMs = (System.nanoTime() - groupStart) / 1_000_000L;
            if (groupMs >= 100L) {}

            reportOmitted = r.omitted();

            for (int i = 0; i < chamberOn.length; i++) {
                ShanhaiChamberClassifier.Type type = ShanhaiChamberClassifier.Type.values()[i];
                String label = Component.translatable(type.translationKey()).getString();
                int typeColor = type.color() & 0xFFFFFF;
                boolean found = r.categories().stream()
                    .anyMatch(
                        cat -> cat.label().getString().equals(label) || (cat.color() & 0xFFFFFF) == typeColor
                    );
                chamberOn[i] = found;
                if (found) placed++;
            }
        } else {
            reportRows = new ArrayList<>();
            reportOmitted = 0;
            placeCount = 0;
            conflictCount = 0;
            missingCount = 0;
            Arrays.fill(chamberOn, false);
            Arrays.fill(chamberRequired, 0);
        }
        expanded = new boolean[reportRows.size()];
        if (expanded.length > 0) expanded[0] = true;
    }

    private ItemStack heldStack() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return ItemStack.EMPTY;
        if (hand != null) {
            ItemStack s = mc.player.getItemInHand(hand);
            if (!s.isEmpty()) return s;
        }
        for (ItemStack s : mc.player.getInventory().items) {
            if (s.getItem() == GTLModularItems.WHALE_TERMINAL.get()) return s;
        }
        return ItemStack.EMPTY;
    }

    private static List<ReportRow> groupReport(ShanhaiTerminalReport report) {
        final class Aggregate {

            final String category;
            final String name;
            final int color;
            final List<BlockPos> coords = new ArrayList<>();
            int count;

            Aggregate(String category, String name, int color) {
                this.category = category;
                this.name = name;
                this.color = color;
            }
        }
        LinkedHashMap<Long, Aggregate> grouped = new LinkedHashMap<>();
        var cats = report.categories();
        var names = report.names();
        List<String> displayNames = new ArrayList<>(names.size());
        for (Component name : names) displayNames.add(displayName(name.getString()));
        List<String> categoryNames = new ArrayList<>(cats.size());
        for (ShanhaiTerminalReport.Category category : cats) {
            categoryNames.add(stripColorCodes(category.label().getString()));
        }
        for (ShanhaiTerminalReport.Line line : report.lines()) {
            if (line.category() < 0 || line.category() >= cats.size() || line.name() < 0 || line.name() >= names.size())
                continue;
            long key = ((long) line.category() << 32) | (line.name() & 0xFFFFFFFFL);
            Aggregate row = grouped.get(key);
            if (row == null) {
                String category = categoryNames.get(line.category());
                String name = displayNames.get(line.name());
                row = new Aggregate(category, name, cats.get(line.category()).color());
                grouped.put(key, row);
            }
            row.count++;
            row.coords.add(line.pos());
        }
        List<ReportRow> rows = new ArrayList<>(grouped.size());
        for (Aggregate row : grouped.values()) {
            rows.add(new ReportRow(row.category, row.name, row.count, row.color, row.coords, true));
        }
        return rows;
    }

    private static String displayName(String name) {
        if (name == null) return "";
        int cut = name.indexOf('、');
        if (cut > 0) name = name.substring(0, cut);
        name = stripColorCodes(name);
        return TerminalFonts.clip(Fam.CN, 8f, name, 330f);
    }

    public static String stripColorCodes(String s) {
        if (s == null || s.indexOf('§') < 0) return s == null ? "" : s;
        StringBuilder sb = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '§' && i + 1 < s.length()) {
                i++;
                continue;
            }
            sb.append(c);
        }
        return sb.toString();
    }

    private static List<ReportRow> sampleRows() {
        List<ReportRow> rows = new ArrayList<>();
        rows.add(
            new ReportRow(
                "可放置",
                "恒星炎炀容器 Ⅶ",
                24,
                TerminalTheme.COBALT,
                List.of(
                    new BlockPos(128, 64, -37),
                    new BlockPos(128, 65, -37),
                    new BlockPos(129, 64, -37)
                ),
                true
            )
        );
        rows.add(new ReportRow("可放置", "太空电梯模块", 8, TerminalTheme.COBALT, List.of(), false));
        rows.add(
            new ReportRow(
                "冲突",
                "组件装配外壳",
                6,
                TerminalTheme.AMBER,
                List.of(new BlockPos(130, 64, -37)),
                false
            )
        );
        rows.add(
            new ReportRow(
                "缺失",
                "线圈 Ⅸ",
                15,
                TerminalTheme.RED,
                List.of(new BlockPos(131, 64, -37)),
                false
            )
        );
        return rows;
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        if (cursorHidden) hideCursor();
        if (page == Page.REPORT && !reportDefaultApplied && !reportRows.isEmpty()) {
            reportDefaultApplied = true;
            if (expanded.length != reportRows.size()) expanded = new boolean[reportRows.size()];
            expanded[0] = true;
        }
        long renderStart = System.nanoTime();
        this.seconds = (renderStart - openedAt) / 1_000_000_000f;
        TerminalFonts.setSheetScale(scale);
        if (page != drawnPage) {
            drawnPage = page;
            pageSwitchAt = renderStart;
            transition.begin(this.seconds, page.ordinal(), prevDrawnPage.ordinal());
            prevDrawnPage = page;
        }
        float pageShift = transition.shiftY(this.seconds, 0);
        this.mouseX = (mouseX - originX) / scale;
        this.mouseY = (mouseY - originY) / scale;
        hits.clear();

        float mx = (this.mouseX / (float) TerminalTheme.W - 0.5f);
        float my = (this.mouseY / (float) TerminalTheme.H - 0.5f);
        menu.tx = -mx * 13f;
        menu.ty = -my * 8f;
        menu.px += (menu.tx - menu.px) * 0.10f;
        menu.py += (menu.ty - menu.py) * 0.10f;

        g.fill(0, 0, width, height, TerminalTheme.BACKDROP);
        g.pose().pushPose();
        try {
            g.pose().translate(originX, originY, 0);
            g.pose().scale(scale, scale, 1f);

            // 注意新页的纸底不能用不透明 PAPER，否则会把旧页死死盖住，所以它一样要洗。
            boolean crossfading = transition.crossfading(this.seconds);
            int prevPage = transition.previousPage();
            float fadeIn = transition.crossfade(this.seconds);
            if (crossfading && prevPage >= 0 && prevPage != page.ordinal()) {
                final Page oldPage = Page.values()[prevPage];
                this.hitOffsetY = 0f;
                // 旧页只是视觉残影，绝不登记命中：否则 0.5s 内旧页独有的按钮（如「开始扫描」）
                int crossfadeHits = hits.size();
                g.drawManaged(
                    () -> {
                        g.pose().pushPose();
                        try {
                            drawPageBody(g, oldPage);
                        } finally {
                            g.pose().popPose();
                        }
                    }
                );
                hits.subList(crossfadeHits, hits.size()).clear();
                g.drawManaged(() -> washPage(g, fadeIn));
                // 旧页的洗白必须落地，否则接着画的新页会与它同批排序混乱
                g.flush();
            }

            // 入场 5px 位移：命中框必须跟着同一层一起位移，否则过场期画面与可点范围差 0–5px。
            this.hitOffsetY = transition.shiftY(this.seconds, 0);
            g.drawManaged(
                () -> {
                    g.pose().pushPose();
                    try {
                        g.pose().translate(0f, hitOffsetY, 0f);
                        drawPaper(g);
                        TerminalFrame.draw(g, page, requiredCount());
                        navHits();
                    } finally {
                        g.pose().popPose();
                    }
                }
            );
            this.hitOffsetY = transition.shiftY(this.seconds, 3);
            g.drawManaged(
                () -> {
                    g.pose().pushPose();
                    try {
                        g.pose().translate(0f, hitOffsetY, 0f);
                        switch (page) {
                            case MAIN -> drawMain(g);
                            case OPTIONS -> TerminalOptions.draw(g, this);
                            case REPORT -> TerminalReport.draw(g, this);
                        }
                    } finally {
                        g.pose().popPose();
                    }
                }
            );
            this.hitOffsetY = 0f;
            if (crossfading) {
                // 必须先 flush，否则新页的纸底/色块与洗白层可能按 RenderType 重新排序，
                g.flush();
                g.drawManaged(() -> washPage(g, 1f - fadeIn));
            }
            if (transition.active(this.seconds)) {
                g.drawManaged(() -> transition.draw(g, this.seconds));
            }
            overlayHitStart = -1;
            if (layerOpen || tierOpen) {
                g.drawManaged(
                    () -> {
                        overlayHitStart = hits.size();
                        if (layerOpen) TerminalLayerPopup.draw(g, this);
                        if (tierOpen) TerminalTierPanel.draw(g, this);
                    }
                );
            }
            Target target = lockedTarget();
            // 准星/涟漪必须压在所有图层之上——档位面板里的方块图标是 renderItem 走 bufferSource
            g.flush();
            g.pose().pushPose();
            try {
                g.pose().translate(0f, 0f, 400f);
                g.drawManaged(
                    () -> reticle.draw(
                        g,
                        this.mouseX,
                        this.mouseY,
                        seconds,
                        target == null ? null : new TerminalReticle.Target(
                            target.x,
                            target.y,
                            target.w,
                            target.h,
                            target.label,
                            target.ink
                        )
                    )
                );
            } finally {
                g.pose().popPose();
            }
            g.flush();
        } finally {
            g.pose().popPose();
        }
        long elapsed = System.nanoTime() - renderStart;
        long now = System.nanoTime();
        if (elapsed >= 40_000_000L && now - lastPerfLogAt >= 3_000_000_000L) {
            lastPerfLogAt = now;
        }
    }

    private void drawPageBody(GuiGraphics g, Page p) {
        drawPaper(g);
        TerminalFrame.draw(g, p, requiredCount());
        switch (p) {
            case MAIN -> drawMain(g);
            case OPTIONS -> TerminalOptions.draw(g, this);
            case REPORT -> TerminalReport.draw(g, this);
        }
    }

    private static void drawPaper(GuiGraphics g) {
        TerminalDraw.rect(g, 0, 0, TerminalTheme.W, TerminalTheme.H, TerminalTheme.PAPER);
        // 贴图不可用就只剩纯色纸（宁可没颗粒，也不要花屏）
        if (TerminalGrain.usable()) TerminalGrain.drawPaper(g);
        g.flush();
    }

    private static void washPage(GuiGraphics g, float coverage) {
        if (coverage <= 0.002f) return;
        int a = Math.round(255f * Math.max(0f, Math.min(1f, coverage)));
        TerminalDraw.rect(g, 0, 0, TerminalTheme.W, TerminalTheme.H, (a << 24) | 0xEFF1EF);
    }

    private void navHits() {
        float x = 36;
        for (Page p : Page.values()) {
            float numW = TerminalFonts.mixedWidth(Fam.MONO, 6f, p.num, 0f);
            float nameW = TerminalFonts.mixedWidth(Fam.MONO, 7f, p.cn, 1.2f);
            final Page target = p;
            float tabW = numW + 5f + nameW + 8f;
            hit(
                x - 4,
                321,
                tabW,
                13,
                p.cn,
                () -> {
                    this.page = target;
                    this.tierOpen = false;
                    this.layerOpen = false;
                },
                true
            );
            x += numW + 5 + nameW + 26;
        }
    }

    private void drawMain(GuiGraphics g) {
        TerminalFonts.draw(g, Fam.SERIF_IT, 38f, "M", 196, 30, alpha(TerminalTheme.INK, 13));
        TerminalFonts.draw(g, Fam.SERIF_IT, 30f, "T", 352, 6, alpha(TerminalTheme.INK, 13));
        TerminalFonts.draw(g, Fam.SERIF, 26f, "A", 2, 250, alpha(TerminalTheme.INK, 26));
        TerminalFonts.draw(g, Fam.SERIF, 16f, "L", 14, 40, alpha(TerminalTheme.INK, 31));

        float cw = TerminalFonts.trackedWidth(Fam.MONO, 5.5f, "CONFIG", 1.8f);
        float cw06 = TerminalFonts.trackedWidth(Fam.MONO, 5.5f, "06", 1.8f);
        float redX = 42 + cw + 4;
        float redW = cw06 + 6;
        TerminalDraw.rect(g, 36, 44, redX + redW + 6 - 36, 10, TerminalTheme.INK);
        TerminalDraw.rect(g, redX, 44, redW, 10, TerminalTheme.RED);
        g.flush();
        TerminalFonts.drawTracked(g, Fam.MONO, 5.5f, "CONFIG", 42, 46, 1.8f, 0xFFFFFFFF);
        TerminalFonts.drawTracked(g, Fam.MONO, 5.5f, "06", redX + 3, 46, 1.8f, 0xFFFFFFFF);
        TerminalFonts.drawMixed(
            g, Fam.MONO, 6f, "06 / GTL MODULAR", 110, 46, 1.6f, TerminalTheme.INK_FAINT
        );

        TerminalDraw.rect(g, 36, 66, 2, 30, TerminalTheme.COBALT);
        TerminalFonts.drawMixedHeavy(
            g,
            Fam.CN,
            26f,
            TerminalFonts.clip(Fam.CN, 26f, machineName, 196f),
            46,
            64,
            2f,
            TerminalTheme.INK
        );
        TerminalFonts.draw(g, Fam.SERIF_IT, 13f, playerName, 46, 102, TerminalTheme.INK_SOFT);
        float sigW = TerminalFonts.width(Fam.SERIF_IT, 13f, playerName);
        TerminalFonts.drawMixed(
            g, Fam.MONO, 5f, "OPERATOR", 46 + sigW + 8, 108, 2f, TerminalTheme.INK_FAINT
        );
        TerminalDraw.hline(g, 36, 266, 126, TerminalTheme.RULE);

        String[] titles = { "拆除结构", "配置舱室", "选择档位" };
        boolean picked = tierPicked != null && !tierPicked.isEmpty();
        String tierSub = picked ? tierPicked + " · 已选" : TerminalTierPanel.totalTiers() + " 档可选 · 需扫描";
        tierSub = TerminalFonts.clip(Fam.MONO, 5.5f, tierSub, 60f);
        boolean dismantleOn = flags[6] != 0;
        String[] subs = {
            dismantleOn ? "已开启 · 点击关闭" : "点击开启 · 右击控制器", "8 类 · " + requiredCount() + " 必需", tierSub
        };
        for (int i = 0; i < 3; i++) {
            float x = 36 + i * 78;
            boolean hover = isHover(x, 136, 72, 36);
            boolean active = i == 0 && dismantleOn;
            TerminalDraw.outline(
                g, x, 136, 72, 36, hover || active ? TerminalTheme.COBALT : TerminalTheme.RULE
            );
            if (hover || active) TerminalDraw.rect(g, x, 136, 72, 36, 0x0D3A5BC2);
            TerminalFonts.drawMixed(g, Fam.CN, 7.5f, titles[i], x + 6, 143, 0f, TerminalTheme.INK);
            TerminalFonts.drawMixed(
                g,
                Fam.MONO,
                5.5f,
                subs[i],
                x + 6,
                159,
                0.6f,
                active || (i == 2 && picked) ? TerminalTheme.COBALT : TerminalTheme.INK_SOFT
            );
            TerminalFonts.draw(g, Fam.MONO, 9f, "›", x + 61, 150, TerminalTheme.COBALT);
            final int idx = i;
            hit(
                x,
                136,
                72,
                36,
                titles[i],
                () -> {
                    if (idx == 0) {
                        toggleDismantle();
                    } else if (idx == 1) page = Page.OPTIONS;
                    else tierOpen = true;
                },
                false
            );
        }

        echo(g, 36, 179);
        bind(
            g,
            36,
            190,
            "BIND 01 · AE NETWORK",
            "01",
            boundAe,
            "AE 网络 · " + (boundAe ? "已绑定" : "未绑定"),
            boundAe ? boundAeText : "点击绑定 / 打开子系统　›",
            false,
            null,
            true
        );
        bind(
            g,
            36,
            232,
            "BIND 02 · ECO SUBSYSTEM",
            "02",
            false,
            "ECO 子系统 · " + (boundEco ? "已绑定" : "未绑定"),
            boundEco ? "已连接" : "点击绑定 / 打开子系统　›",
            true,
            () -> {
                if (!preview && hand != null) {
                    GTLModularNetwork.CHANNEL.sendToServer(new OpenEcoSubsystemPacket(hand));
                    onClose();
                }
            }
        );

        if (!tierOpen) {
            g.pose().pushPose();
            try {
                g.pose().translate(menu.px, menu.py, 0);
                // 圆盘整体随视差平移，悬停判定必须跟着同一偏移量，否则高亮框与盘面错位。
                TerminalPlate.draw(
                    g, seconds, isHover(264 + menu.px, 26 + menu.py, 270, 270), flags
                );
            } finally {
                g.pose().popPose();
            }
        }
        // 圆盘文字必须在 SYSTEM 卡纸底之前落地；卡的第一笔是色块，flush 后顺序安全。
        g.flush();

        g.pose().pushPose();
        try {
            g.pose().translate(menu.px * 1.5f, menu.py * 1.5f, 0);
            systemCard(g, 300, 62);
        } finally {
            g.pose().popPose();
        }
    }

    private void echo(GuiGraphics g, float x, float y) {
        // 网页 .echo: letter-spacing .6px，字号6.5——所有段统一带字距，否则三组数值会逐段左移。
        final float ls = 0.6f;
        String pre = "上次扫描 · 可放置 ";
        float cx = x;
        TerminalFonts.drawMixed(g, Fam.MONO, 6.5f, pre, cx, y, ls, TerminalTheme.INK_SOFT);
        cx += TerminalFonts.mixedWidth(Fam.MONO, 6.5f, pre, ls);
        cx = echoValue(g, cx, y, String.valueOf(placeCount));
        TerminalFonts.drawMixed(g, Fam.MONO, 6.5f, " 冲突 ", cx, y, ls, TerminalTheme.INK_SOFT);
        cx += TerminalFonts.mixedWidth(Fam.MONO, 6.5f, " 冲突 ", ls);
        cx = echoValue(g, cx, y, String.valueOf(conflictCount));
        TerminalFonts.drawMixed(g, Fam.MONO, 6.5f, " 缺失 ", cx, y, ls, TerminalTheme.INK_SOFT);
        cx += TerminalFonts.mixedWidth(Fam.MONO, 6.5f, " 缺失 ", ls);
        cx = echoValue(g, cx, y, String.valueOf(missingCount));
        TerminalFonts.drawMixed(g, Fam.MONO, 6.5f, " 查看详情 ›", cx, y, ls, TerminalTheme.COBALT);
        float linkStart = cx;
        float linkW = TerminalFonts.mixedWidth(Fam.MONO, 6.5f, " 查看详情 ›", ls) + 2f;
        hit(linkStart, y - 2, linkW, 12, "查看详情", () -> page = Page.REPORT, false);
    }

    private float echoValue(GuiGraphics g, float x, float y, String v) {
        TerminalFonts.drawMixedHeavy(g, Fam.MONO, 6.5f, v, x, y, 0.6f, TerminalTheme.INK);
        return x + TerminalFonts.mixedWidth(Fam.MONO, 6.5f, v, 0.6f);
    }

    private void bind(
        GuiGraphics g,
        float x,
        float y,
        String title,
        String num,
        boolean on,
        String status,
        String coord,
        boolean action,
        Runnable click
    ) {
        bind(g, x, y, title, num, on, status, coord, action, click, false);
    }

    private void bind(
        GuiGraphics g,
        float x,
        float y,
        String title,
        String num,
        boolean on,
        String status,
        String coord,
        boolean action,
        Runnable click,
        boolean pulseOn
    ) {
        boolean hover = action && isHover(x, y, 230, 36);
        TerminalDraw.rect(g, x, y, 230, 36, 0xE6EFF1EF);
        TerminalDraw.outline(g, x, y, 230, 36, hover ? TerminalTheme.COBALT : 0x801F2427);
        TerminalDraw.rect(g, x, y, 230, 9, on || hover ? TerminalTheme.COBALT : TerminalTheme.INK);
        g.flush();
        TerminalFonts.drawMixed(g, Fam.MONO, 5f, title, x + 4, y + 1.5f, 1.2f, TerminalTheme.PAPER);
        TerminalFonts.drawRightMixed(g, Fam.MONO, 5f, num, x + 226, y + 1.5f, TerminalTheme.PAPER);
        g.pose().pushPose();
        g.pose().translate(x + 8.5f, y + 17.5f, 0);
        g.pose().mulPose(Axis.ZP.rotationDegrees(45f));
        if (on) {
            float pulse = 1f;
            if (pulseOn) {
                float cyc = (seconds % 3f) / 3f;
                pulse = 0.7f + 0.3f * (float) Math.cos(cyc * Math.PI * 2.0);
            }
            int a = Math.round(255f * Math.max(0.4f, Math.min(1f, pulse)));
            TerminalDraw.rect(g, -2.5f, -2.5f, 5, 5, (a << 24) | 0x3A5BC2);
        } else {
            TerminalDraw.outline(g, -2.5f, -2.5f, 5, 5, TerminalTheme.INK);
        }
        g.pose().popPose();
        TerminalFonts.drawMixed(
            g,
            Fam.CN,
            8f,
            TerminalFonts.clip(Fam.CN, 8f, status, 200f),
            x + 15,
            y + 12,
            0f,
            on ? TerminalTheme.INK : TerminalTheme.INK_SOFT
        );
        TerminalFonts.drawMixed(
            g,
            Fam.MONO,
            5.5f,
            TerminalFonts.clip(Fam.MONO, 5.5f, coord, 200f),
            x + 15,
            y + 23,
            0.4f,
            hover ? TerminalTheme.COBALT : TerminalTheme.INK_FAINT
        );
        if (action && click != null) hit(x, y, 230, 36, status, click, false);
    }

    private void systemCard(GuiGraphics g, float x, float y) {
        TerminalDraw.rect(g, x + 2, y + 2, 132, 46, 0x381F2427);
        TerminalDraw.rect(g, x, y, 132, 46, 0xF0EFF1EF);
        TerminalDraw.outline(g, x, y, 132, 46, TerminalTheme.INK);
        TerminalDraw.rect(g, x, y, 132, 9, TerminalTheme.INK);
        g.flush();
        TerminalFonts.drawMixed(
            g, Fam.MONO, 5f, "SYSTEM / 系统状态", x + 4, y + 1.5f, 1.2f, TerminalTheme.PAPER
        );
        TerminalFonts.drawMixed(g, Fam.MONO, 6f, "配置 ", x + 5, y + 12, 0f, TerminalTheme.INK);
        float cfgX = x + 5 + TerminalFonts.mixedWidth(Fam.MONO, 6f, "配置 ", 0f);
        TerminalFonts.drawMixed(
            g, Fam.MONO, 6f, placed + "/8", cfgX, y + 12, 0f, TerminalTheme.COBALT
        );
        float cfgW = TerminalFonts.mixedWidth(Fam.MONO, 6f, placed + "/8", 0f);
        TerminalFonts.drawMixed(
            g,
            Fam.MONO,
            6f,
            report == null ? " · 扫描未执行" : " · 已扫描",
            cfgX + cfgW,
            y + 12,
            0f,
            TerminalTheme.INK
        );

        float ox = menu.px * 1.5f, oy = menu.py * 1.5f;
        boolean goHover = isHover(x + 4 + ox, y + 19 + oy, 124, 12);
        if (goHover) TerminalDraw.rect(g, x + 4, y + 19, 124, 12, 0x123A5BC2);
        boolean dismantleOn = flags[6] != 0;
        String goLabel = placed >= 8 ? (dismantleOn ? "关闭拆解" : "拆除结构") : "完成配置";
        TerminalFonts.drawMixed(g, Fam.MONO, 6f, goLabel, x + 6, y + 21, 0f, TerminalTheme.COBALT);
        TerminalFonts.draw(g, Fam.MONO, 7f, "›", x + 122, y + 20, TerminalTheme.COBALT);
        hit(
            x + 4 + ox,
            y + 19 + oy,
            124,
            12,
            goLabel,
            () -> {
                if (placed >= 8) toggleDismantle();
                else page = Page.OPTIONS;
            },
            false
        );

        TerminalDraw.hline(g, x + 4, x + 128, y + 31, TerminalTheme.RULE);
        TerminalFonts.drawMixed(g, Fam.MONO, 6f, "结构层数", x + 6, y + 35, 0f, TerminalTheme.INK_SOFT);
        String read = String.format("%03d", repeat);
        TerminalFonts.drawMixed(g, Fam.MONO, 8f, read, x + 57, y + 34, 0f, TerminalTheme.COBALT);
        TerminalFonts.drawMixed(
            g, Fam.MONO, 5.5f, "/ 648", x + 85, y + 35, 0f, TerminalTheme.INK_FAINT
        );
        TerminalFonts.draw(g, Fam.MONO, 7f, "›", x + 122, y + 34, TerminalTheme.COBALT);
        hit(
            x + 4 + ox,
            y + 31 + oy,
            124,
            13,
            "结构层数",
            () -> {
                layerDraft = Math.max(1, repeat);
                layerOpen = true;
            },
            false
        );
    }

    public void hit(
        float x, float y, float w, float h, String label, Runnable action, boolean ink
    ) {
        hits.add(new Hit(x, y + hitOffsetY, w, h, label, ink, action));
    }

    private Target lockedTarget() {
        int start = (tierOpen || layerOpen) && overlayHitStart >= 0 ? overlayHitStart : 0;
        for (int i = hits.size() - 1; i >= start; i--) {
            Hit h = hits.get(i);
            if (contains(h)) return new Target(h.x, h.y, h.w, h.h, h.label, h.ink);
        }
        return null;
    }

    private boolean contains(Hit h) {
        return mouseX >= h.x && mouseX <= h.x + h.w && mouseY >= h.y && mouseY <= h.y + h.h;
    }

    public boolean isHover(float x, float y, float w, float h) {
        float oy = y + hitOffsetY;
        return mouseX >= x && mouseX <= x + w && mouseY >= oy && mouseY <= oy + h;
    }

    @Override
    public void removed() {
        restoreCursor();
        super.removed();
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (button != 0) return super.mouseClicked(mx, my, button);
        float x = (float) ((mx - originX) / scale);
        float y = (float) ((my - originY) / scale);
        int start = (tierOpen || layerOpen) && overlayHitStart >= 0 ? overlayHitStart : 0;
        for (int i = hits.size() - 1; i >= start; i--) {
            Hit h = hits.get(i);
            if (x >= h.x && x <= h.x + h.w && y >= h.y && y <= h.y + h.h) {
                reticle.click(x, y, h.label, h.ink);
                h.action.run();
                return true;
            }
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double delta) {
        if (page == Page.REPORT && !tierOpen && !layerOpen) {
            reportScroll = (int) Math.max(0, Math.min(maxScroll(), reportScroll - delta * 24));
            return true;
        }
        return super.mouseScrolled(mx, my, delta);
    }

    private int maxScroll() {
        float total = 0;
        for (int i = 0; i < reportRows.size(); i++) {
            if (!rowVisible(reportRows.get(i))) continue;
            total += 21 + (expanded[i] ? 48 : 0);
        }
        return (int) Math.max(0, total - TerminalReport.LIST_CLIP_H);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == 256) {
            if (tierOpen) {
                tierOpen = false;
                return true;
            }
            if (layerOpen) {
                layerOpen = false;
                return true;
            }
            onClose();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    public int onCount() {
        int n = 0;
        for (int f : flags) if (f != 0) n++;
        return n;
    }

    public int requiredCount() {
        int n = 0;
        for (int v : chamberRequired) if (v > 0) n++;
        return n;
    }

    /** 某类舱室是否必需；无扫描报告时按「可选」处理，避免拿网页原型假数据骗人。 */
    public boolean chamberRequired(int index) {
        return index >= 0 && index < chamberRequired.length && chamberRequired[index] > 0;
    }

    public void toggleFlag(int i) {
        flags[i] = flags[i] == 0 ? 1 : 0;
        sendSwitch(i, flags[i] != 0);
    }

    private void toggleDismantle() {
        boolean on = flags[6] == 0;
        flags[6] = on ? 1 : 0;
        sendSwitch(6, on);
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null && !preview) {
            mc.player.displayClientMessage(
                Component.literal(
                    on ? "§b[哦鲸鲸终端] 拆解模式已开启 · 请右击控制器拆除结构并回收方块；再点一次卡片关闭" : "§b[哦鲸鲸终端] 拆解模式已关闭 · 右击控制器恢复普通施工"
                ),
                true
            );
        }
    }

    private void sendSwitch(int i, boolean on) {
        if (preview || hand == null) return;
        Field f = switch (i) {
            case 0 -> Field.MIRROR;
            case 1 -> Field.REPLACE;
            case 2 -> Field.ABSOLUTE_REPLACE;
            case 3 -> Field.AE_MODE;
            case 4 -> Field.ORDER_MODE;
            case 5 -> Field.NO_CHAMBER;
            case 6 -> Field.DISMANTLE;
            default -> Field.MODULE_CHECK;
        };
        GTLModularNetwork.CHANNEL.sendToServer(
            new UltimateTerminalConfigPacket(hand, f, on ? 1 : 0, "")
        );
    }

    public void applyLayer() {
        repeat = Math.max(1, Math.min(TerminalLayerPopup.MAX, layerDraft));
        layerOpen = false;
        if (!preview && hand != null) {
            GTLModularNetwork.CHANNEL.sendToServer(
                new UltimateTerminalConfigPacket(hand, Field.REPEAT, repeat, "")
            );
        }
    }

    public void closeLayer() {
        layerOpen = false;
    }

    public void layerFromMouse() {
        float p = (mouseX - 310f) / 176f;
        p = Math.max(0f, Math.min(1f, p));
        layerDraft = Math.max(
            1,
            Math.min(
                TerminalLayerPopup.MAX,
                Math.round(1 + p * (TerminalLayerPopup.MAX - 1))
            )
        );
    }

    public void closeTier() {
        tierOpen = false;
    }

    public void applyTier(String fam, int tier) {
        family = fam;
        tierIndex = tier;
        tierName = TerminalTierPanel.nameForRaw(fam, tier);
        // 写回主界面第三卡副标（网页点完格子就改 .t2 文案再关面板）：否则面板一关，
        tierPicked = tierName;
        tierOpen = false;
        if (!preview && hand != null) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player != null) {
                mc.player.displayClientMessage(
                    Component.literal("§b[哦鲸鲸终端] 已选档位 · " + tierName), true
                );
            }
            GTLModularNetwork.CHANNEL.sendToServer(
                new UltimateTerminalConfigPacket(hand, Field.REPLACEMENT, tier, fam)
            );
        }
    }

    public void toggleRow(int i) {
        if (i >= 0 && i < expanded.length) {
            expanded[i] = !expanded[i];
            reportScroll = Math.min(reportScroll, maxScroll());
        }
    }

    public void copyReport() {
        StringBuilder sb = new StringBuilder();
        sb.append("Scan Report\n");
        for (ReportRow r : reportRows) {
            sb.append(r.category()).append('\t').append(r.name()).append('\t').append(r.count());
            if (!r.coords().isEmpty())
                sb.append('\t').append(TerminalReport.fmt(r.coords().get(0)));
            sb.append('\n');
        }
        TerminalReport.copyToClipboard(sb.toString());
    }

    public void toggleBoxes() {
        showBoxes = !showBoxes;
        if (!showBoxes || preview) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || reportRows.isEmpty()) return;
        List<ShanhaiStructureHighlightPacket.Marker> markers = new ArrayList<>();
        for (ReportRow row : reportRows) {
            if (!rowVisible(row)) continue;
            for (BlockPos pos : row.coords()) {
                if (markers.size() >= 4096) break;
                markers.add(new ShanhaiStructureHighlightPacket.Marker(pos, row.color()));
            }
        }
        if (!markers.isEmpty()) {
            ShanhaiStructureHighlightClient.highlightAsync(
                mc.level.dimension(), System.currentTimeMillis() + 30_000L, markers
            );
        }
    }

    private boolean rowVisible(ReportRow row) {
        if (filter <= 0) return true;
        List<String> cats = distinctCategories();
        int i = filter - 1;
        return i < cats.size() && cats.get(i).equals(row.category());
    }

    public String filterName() {
        if (filter <= 0) return "全部";
        List<String> cats = distinctCategories();
        int i = filter - 1;
        return i < cats.size() ? cats.get(i) : "全部";
    }

    public List<String> distinctCategories() {
        List<String> out = new ArrayList<>();
        for (ReportRow row : reportRows) {
            if (row.category() != null && !out.contains(row.category())) out.add(row.category());
        }
        return out;
    }

    public int countOf(String category) {
        int n = 0;
        for (ReportRow row : reportRows) {
            if (category != null && category.equals(row.category())) n++;
        }
        return n;
    }

    public void cycleFilter() {
        filter = (filter + 1) % (distinctCategories().size() + 1);
        reportScroll = Math.min(reportScroll, maxScroll());
    }

    public String targetText() {
        if (report != null) return "TARGET " + report.target().toShortString();
        return "TARGET 128,64,-37";
    }

    public long scanMs() {
        return report == null ? 0L : Math.max(0L, report.elapsedMs());
    }

    public String scanTarget() {
        return report == null ? "128,64,-37" : TerminalReport.fmt(report.target());
    }

    public void item(GuiGraphics g, Block block, int x, int y) {
        if (block == null) return;
        g.renderItem(new ItemStack(block), x, y);
    }

    /** 行高被压缩时按比例缩图标，避免 16×16 串到下一行。 */
    public void itemScaled(GuiGraphics g, Block block, int x, int y, float scale) {
        if (block == null) return;
        if (scale >= 0.999f) {
            g.renderItem(new ItemStack(block), x, y);
            return;
        }
        g.pose().pushPose();
        try {
            g.pose().translate(x, y, 0);
            g.pose().scale(scale, scale, 1f);
            g.renderItem(new ItemStack(block), 0, 0);
        } finally {
            g.pose().popPose();
        }
    }

    private static int alpha(int c, int a) {
        return (a << 24) | (c & 0x00FFFFFF);
    }
}
