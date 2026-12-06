package com.gtlmodular.client.gui.terminal.print;

import java.time.LocalTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.jetbrains.annotations.Nullable;

import com.gtlmodular.GTLModular;
import com.gtlmodular.client.ShanhaiTerminalReportClient;
import com.gtlmodular.client.gui.terminal.print.TerminalTheme.Fam;
import com.gtlmodular.common.item.ShanhaiUltimateTerminalConfig;
import com.gtlmodular.common.item.terminal.ShanhaiChamberClassifier;
import com.gtlmodular.common.item.terminal.ShanhaiTerminalReport;
import com.gtlmodular.network.GTLModularNetwork;
import com.gtlmodular.network.UltimateTerminalConfigPacket;
import com.gtlmodular.network.UltimateTerminalConfigPacket.Field;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;

import static com.gtlmodular.client.gui.terminal.print.TerminalV3Theme.*;

/**
 * 哦鲸鲸终端 · v4 全屏合并版。
 *
 * <p>1:1 复刻 {@code whale-terminal-ui/whale_terminal_fullscreen_v4.html}：
 * 1920×1080 逻辑画布按窗口等比缩放居中，暖灰纸底 + 48/160px 双层工程网格 + 荧光绿工业 HUD；
 * 启动暗幕（光刃切线硬裁 + 面板错峰落位）→ 左 8 开关导轨 / 中央留空舞台 / 右舱室与扫描报告 /
 * 可拖动结构层数浮窗 / 点击展开的 39 档替换部件面板。</p>
 *
 * <p>全部图形只用矩形、轴向线与文字（{@link TerminalDraw}），不用阴影、渐变、遮罩与切角；
 * 命中表在构造期静态预分配，绘制期不再分配对象。</p>
 */
public final class TerminalV3Screen extends Screen {

    /** 命中块：可变坐标（结构升级面板宽度随内容变化，命中框每帧重算）。 */
    private static final class Hit {
        float x;
        float y;
        float w;
        float h;
        private final Runnable action;

        Hit(float x, float y, float w, float h, Runnable action) {
            this.x = x;
            this.y = y;
            this.w = w;
            this.h = h;
            this.action = action;
        }

        Runnable action() {
            return action;
        }
    }

    // ────────────────────────────── 设计稿固定坐标（v4 实测值）
    private static final float RAIL_X = 24f;
    private static final float RAIL_Y = 150f;
    private static final float RAIL_W = 311f;
    private static final float RTRIGGER_Y = 188f;
    private static final float RTRIGGER_H = 109.2f;
    private static final float SW_Y0 = 301.2f;
    private static final float SW_H = 46.5f;
    private static final float SW_STEP = 50.5f;
    private static final float STAGE_X = 355f;
    private static final float STAGE_Y = 150f;
    private static final float STAGE_W = 1148f;
    private static final float STAGE_H = 834f;
    private static final float RIGHT_X = 1523f;
    private static final float RIGHT_W = 373f;
    private static final float PANEL_PAD = 17f;
    private static final float PANEL1_Y = 150f;
    private static final float PANEL1_H = 299f;
    private static final float PANEL2_Y = 463f;
    private static final float PANEL2_H = 521f;
    private static final float LAYER_X = 24f;
    private static final float LAYER_H = 90f;
    /** 浮窗默认贴在 8 个开关实际底边下方 14px。 */
    private static final float LAYER_Y = SW_Y0 + 7 * SW_STEP + SW_H + 14f;
    private static final float REPLACE_W = 735f;
    private static final float REPLACE_INNER_W = 733f;
    private static final float REPLACE_X = 561.5f;
    private static final float REPLACE_Y = 174f;
    private static final float REPLACE_GRID_X = 19f;
    private static final float OHD_H = 40f;
    /** 替换面板二级 UI 整体放大倍率（用户要求 +1/3），格宽按文字自适应。 */
    private static final float REPLACE_SCALE = 4f / 3f;
    private static final float FOOTER_Y = 1000f;
    // 浮窗只能待在「左栏右缘 ~ 右侧常驻栏左缘」之间，不许压住常驻 UI
    private static final float REPLACE_MIN_X = STAGE_X + 8f;
    private static final float REPLACE_MAX_X = RIGHT_X - 8f;
    private static final float REPLACE_MIN_Y = 158f;
    private static final float REPLACE_MAX_Y = 976f;

    private static final String BRAND_KICK = "WHALE TERMINAL";
    private static final String BRAND_SUB = "CONSTRUCTION & DEPLOYMENT UNIT";
    private static final String BOOT_KICK = "WHALE TERMINAL // COLD BOOT";
    private static final String BOOT_FOOT = "GTL MODULAR // ENCRYPTED LINK ESTABLISHED";
    private static final String[] SCAN_LABELS = {"冲突", "缺失", "耗时", "结构层数"};
    private static final String[] BOOT_PHASES = {
            "SEALED // 0x00_VERIFY", "SWEEP // 0x01_LIME_INVERT",
            "UNFOLD // 0x02_ASSEMBLY_UI", "READY // 0x03_LINK_ESTABLISHED"};

    private static String version;

    private final InteractionHand hand;
    private final boolean preview;
    private final float fixedT;
    private final boolean noBoot;

    // ────────────────────────────── 视口
    private float scale = 1f;
    private float originX;
    private float originY;
    private float mouseX;
    private float mouseY;
    private long openedAt;
    private float seconds;
    private boolean bootDone;
    /** 跳过启动的时刻（-1 = 没跳过）；跳过后未落位面板统一 0.18s 淡入。 */
    private float skipAt = -1f;

    // ────────────────────────────── 运行时数据（设计稿占位值，扫到报告即被真实值覆盖）
    private String playerName = "wangxiaoai";
    private String machineName = "待扫描目标";
    private String boundAeText = "OVERWORLD 128, 64, -37";
    private int placeCount = 96;
    private int conflictCount = 12;
    private int missingCount = 8;
    private long scanMs = 412L;
    private int layer = 1;
    private String layerText = "1";
    private boolean layerFocused;
    private final int[] flags = new int[8];
    private final boolean[] chamberOn = new boolean[8];
    private final int[] chamberRequired = new int[8];
    private int familyIndex = DEFAULT_FAMILY;
    private int tierDisplayIndex = DEFAULT_TIER;

    // ────────────────────────────── 文案缓存（只在数值变化时重算）
    private int lastSecond = -1;
    private String clockHhmm = "";
    private String clockSs = "";
    private String locText = "";
    private String boundSnapshot = "";
    private String scanPlace = "";
    private String scanConflict = "";
    private String scanMissing = "";
    private String scanTime = "";
    private String scanLayer = "";
    private String chamberBadge = "";
    private String operatorText = "wangxiaoai · OPERATOR";
    private final String[] scanValues = new String[4];
    private final float[] scanPct = new float[4];
    private final String brandSeqTail;
    private final String bootSubText;
    private boolean scanDirty = true;
    private boolean badgeDirty = true;

    // ────────────────────────────── 交互状态
    private boolean replaceOpen;
    private float replaceX = REPLACE_X;
    private float replaceY = REPLACE_Y;
    private float layerX = LAYER_X;
    private float layerY = LAYER_Y;
    private String dragging;
    private float dragStartX;
    private float dragStartY;
    private float dragBaseX;
    private float dragBaseY;
    private Hit hoverHit;

    // ────────────────────────────── 结构升级（扫描到可升级机器才出现）
    private boolean upgradeOpen;
    /** 本次登录扫过的控制器坐标；没扫过就不显示升级入口。 */
    private BlockPos upgradePos;
    /** 当前机器的升级状态；每帧现读（服务端同步回来后界面立刻跟上）。 */
    private TerminalUpgradePanel.State upgradeState;

    // ────────────────────────────── 完整报告页（聊天链接直接打开）
    private static final float REPORT_X = 24f;
    private static final float REPORT_Y = 150f;
    private static final float REPORT_W = W - 48f;
    private static final float REPORT_H = 834f;
    private static final float REPORT_PAD = 17f;
    private static final float REPORT_ROW_H = 34f;
    private static final float REPORT_BTN_H = 34f;
    private static final float REPORT_BTN_Y = REPORT_Y + REPORT_H - 46f;
    private static final float REPORT_COPY_W = 150f;
    private static final float REPORT_BOX_W = 170f;
    private static final float REPORT_FILTER_W = 250f;
    private static final float REPORT_CLOSE_W = 100f;
    private static final float REPORT_HEADER_CLOSE_W = 96f;

    /** 非空时整屏显示该报告；聊天链接走 {@link #TerminalV3Screen(ShanhaiTerminalReport)}。 */
    private @Nullable ShanhaiTerminalReport reportPage;
    private final List<ReportGroup> reportGroups = new ArrayList<>();
    private final List<ReportGroup> reportVisible = new ArrayList<>();
    private final List<String> reportCategories = new ArrayList<>();
    private int reportFilter = -1;
    private int reportScroll;
    private boolean[] reportExpanded = new boolean[0];
    private float reportListTop;
    private float reportListBottom;
    private String reportTitle = "";
    private String reportCounts = "";
    private String reportTarget = "";
    private String reportSummary = "";
    private String reportFilterText = "";
    private String reportNotice = "";
    private long reportNoticeUntil;

    /** 同类别 + 同材料合并成一行；坐标在展开后逐条列出。 */
    private static final class ReportGroup {
        final int index;
        final String category;
        final String name;
        final int color;
        final List<BlockPos> coords = new ArrayList<>();
        final ItemStack icon;
        final String detail;

        ReportGroup(int index, String category, String name, int color, ItemStack icon, String detail) {
            this.index = index;
            this.category = category;
            this.name = name;
            this.color = color;
            this.icon = icon;
            this.detail = detail;
        }
    }

    // ────────────────────────────── 命中表（构造期静态预分配）
    private final List<Hit> shellHits = new ArrayList<>();
    private final List<Hit> layerHits = new ArrayList<>();
    private final List<Hit> replaceHits = new ArrayList<>();
    /** 结构升级：左下角入口（全局坐标）+ 展开面板内的按钮（面板局部坐标）。 */
    private final List<Hit> upgradeHits = new ArrayList<>();
    private final Hit[] upgradeTierHits = new Hit[TerminalUpgradePanel.MAX_TIER - TerminalUpgradePanel.MIN_TIER + 1];
    private Hit upgradeEntryHit;
    private float upgradeEntryHitY = Float.NaN;
    private Hit upgradeCloseHit;
    private Hit triggerHit;
    private final Hit[] swHits = new Hit[8];
    private final Hit[] chHits = new Hit[8];
    private Hit layerHeadHit;
    private Hit stepMinusHit;
    private Hit stepPlusHit;
    private Hit inputHit;
    private Hit repHeadHit;
    private Hit repCloseHit;
    private Hit[] cellHits = new Hit[0];
    private int[] cellFamily = new int[0];
    private int[] cellTier = new int[0];
    private String[] cellLabels = new String[0];
    private float[] cellX = new float[0];
    private float[] cellY = new float[0];
    private float[] cellW = new float[0];
    private ItemStack[] cellIcons = new ItemStack[0];
    private final float[] famTop = new float[FAM_KEYS.length];
    private final int[] famCount = new int[FAM_KEYS.length];
    private float replaceHeight;
    private float repHomeX;
    private float repHomeY;
    private float repW = REPLACE_W;
    private float repInnerW = REPLACE_INNER_W;
    private float repPadX = REPLACE_GRID_X;
    private float closeWidth;

    private final Map<String, Float> widthCache = new HashMap<>();
    private final P painter;

    public TerminalV3Screen(InteractionHand hand, boolean preview) {
        this(hand, preview, null);
    }

    /** 聊天报告链接专用入口：新终端界面直接落在完整报告页，不再打开旧版三页终端。 */
    public TerminalV3Screen(@Nullable ShanhaiTerminalReport report) {
        this(null, false, report);
    }

    private TerminalV3Screen(InteractionHand hand, boolean preview, @Nullable ShanhaiTerminalReport report) {
        super(Component.literal("哦鲸鲸终端"));
        this.hand = hand;
        this.preview = preview;
        this.reportPage = report;
        this.painter = new P(null);
        this.brandSeqTail = " SYS.VER " + modVersion();
        this.bootSubText = "SIGNATURE VERIFY · v" + modVersion();
        this.fixedT = parseFloatProperty("gtlmodular.terminal.t", -1f);
        this.noBoot = Boolean.getBoolean("gtlmodular.terminal.noboot");
        for (int i = 0; i < flags.length; i++) {
            flags[i] = Integer.parseInt(SW[i][2]);
        }
        for (int i = 0; i < chamberOn.length; i++) {
            chamberOn[i] = "1".equals(CH[i][4]);
        }
        buildHits();
        if (Boolean.getBoolean("gtlmodular.terminal.open")) replaceOpen = true;
    }

    private static float parseFloatProperty(String key, float def) {
        try {
            String v = System.getProperty(key);
            return v == null ? def : Float.parseFloat(v);
        } catch (Throwable ignored) {
            return def;
        }
    }

    /** 真实模组版本号（读不到时回退到分支版本）。 */
    private static String modVersion() {
        if (version != null) return version;
        String v = "0.3.594";
        try {
            var opt = net.minecraftforge.fml.ModList.get().getModContainerById(GTLModular.MOD_ID);
            if (opt.isPresent()) v = opt.get().getModInfo().getVersion().toString();
        } catch (Throwable ignored) {
            // 读不到就用回退值
        }
        version = v;
        return v;
    }

    // ────────────────────────────── 命中表构建

    private void buildHits() {
        triggerHit = new Hit(RAIL_X, RTRIGGER_Y, RAIL_W, RTRIGGER_H, this::toggleReplace);
        shellHits.add(triggerHit);
        for (int i = 0; i < SW.length; i++) {
            final int k = i;
            swHits[i] = new Hit(RAIL_X, SW_Y0 + i * SW_STEP, RAIL_W, SW_H, () -> toggleFlag(k));
            shellHits.add(swHits[i]);
        }
        for (int i = 0; i < CH.length; i++) {
            final int k = i;
            chHits[i] = new Hit(RIGHT_X + PANEL_PAD, PANEL1_Y + 42f + i * 30f, RIGHT_W - 2f * PANEL_PAD, 30f,
                    () -> chamberOn[k] = !chamberOn[k]);
            shellHits.add(chHits[i]);
        }

        layerHeadHit = new Hit(0f, 0f, RAIL_W, 30f, () -> beginDrag("layer"));
        stepMinusHit = new Hit(83.5f, 45f, 30f, 30f, () -> setLayer(layer - 1));
        inputHit = new Hit(123.5f, 45f, 64f, 30f, () -> layerFocused = true);
        stepPlusHit = new Hit(197.5f, 45f, 30f, 30f, () -> setLayer(layer + 1));
        layerHits.add(layerHeadHit);
        layerHits.add(stepMinusHit);
        layerHits.add(inputHit);
        layerHits.add(stepPlusHit);

        // 替换面板：局部坐标（原点 = 面板左上角），整体 ×4/3；格宽按标签实测宽度自适应，
        // 一行放不下就换行，面板宽/高与命中框都由同一份布局算出来。
        final float s = REPLACE_SCALE;
        float headH = OHD_H * s;
        float cellFont = 11f * s;
        float cellH = 32f;
        float cellGap = 8f;
        float rowGap = 8f;
        float iconBox = 16f;
        float leftPad = 8f;
        float rightPad = 18f;
        float iconGap = 8f;
        repPadX = 20f * s;
        float availW = REPLACE_MAX_X - REPLACE_MIN_X;
        float contentMax = availW - 2f * repPadX - 6f;

        int total = 0;
        for (int f = 0; f < FAM_KEYS.length; f++) {
            famCount[f] = TerminalTierPanel.count(FAM_KEYS[f]);
            total += famCount[f];
        }
        cellHits = new Hit[total];
        cellFamily = new int[total];
        cellTier = new int[total];
        cellLabels = new String[total];
        cellX = new float[total];
        cellY = new float[total];
        cellW = new float[total];
        cellIcons = new ItemStack[total];

        float cy = headH + 18f * s;
        float contentW = 0f;
        int at = 0;
        for (int f = 0; f < FAM_KEYS.length; f++) {
            famTop[f] = cy;
            cy += 20f * s;
            List<String> names = TerminalTierPanel.names(FAM_KEYS[f]);
            float rx = 0f;
            for (int i = 0; i < famCount[f]; i++) {
                String label = i < names.size() ? names.get(i) : "?";
                cellLabels[at] = label;
                float cw = leftPad + iconBox + iconGap
                        + wm(Fam.SANS, cellFont, label, 0f) + rightPad;
                if (rx > 0f && rx + cw > contentMax) {
                    rx = 0f;
                    cy += cellH + rowGap;
                }
                // 统一左内边距：行首（含换行后的第二行、MAX 单独行）都从 repPadX 起算，
                // 不再贴着面板边框画（历史：这里少加 repPadX，最左一列压在边框线上）。
                cellX[at] = repPadX + rx;
                cellY[at] = cy;
                cellW[at] = cw;
                cellIcons[at] = TerminalTierPanel.icon(FAM_KEYS[f],
                        TerminalTierPanel.rawIndexForDisplay(FAM_KEYS[f], i));
                final int fam = f;
                final int tier = i;
                cellHits[at] = new Hit(rx, cy, cw, cellH, () -> pickTier(fam, tier));
                cellFamily[at] = f;
                cellTier[at] = i;
                replaceHits.add(cellHits[at]);
                rx += cw + cellGap;
                contentW = Math.max(contentW, rx - cellGap);
                at++;
            }
            cy += cellH + 20f * s;
        }
        repW = Math.min(availW, Math.max(720f, contentW + 2f * repPadX + 2f));
        repInnerW = repW - 2f;
        replaceHeight = cy + 12f * s;
        repHomeX = REPLACE_MIN_X + Math.max(0f, (availW - repW) * 0.5f);
        repHomeY = Math.max(REPLACE_MIN_Y, Math.min(REPLACE_MAX_Y - replaceHeight,
                (REPLACE_MIN_Y + REPLACE_MAX_Y - replaceHeight) * 0.5f));
        replaceX = repHomeX;
        replaceY = repHomeY;

        // 先登记标题条拖拽、后登记「× 收起」，逆序匹配时按钮优先。
        repHeadHit = new Hit(1f, 1f, repInnerW, headH, () -> beginDrag("replace"));
        replaceHits.add(0, repHeadHit);
        closeWidth = wm(Fam.SANS, 12f * s, "× 收起", 0f) + 20f * s;
        repCloseHit = new Hit(1f + repInnerW - 14f * s - closeWidth, 10f * s,
                closeWidth, 22f * s, this::closeReplace);
        replaceHits.add(repCloseHit);

        // 结构升级：入口卡用全局坐标（每帧按结构层数浮窗位置重算）；面板按钮用面板局部坐标。
        // 等级只有 1/2 两档，按钮数固定，构造期一次分配好，绘制期只改坐标不重新分配。
        upgradeEntryHit = new Hit(TerminalUpgradePanel.ENTRY_X, LAYER_Y + LAYER_H + TerminalUpgradePanel.ENTRY_GAP,
                TerminalUpgradePanel.ENTRY_W, TerminalUpgradePanel.ENTRY_H, this::toggleUpgrade);
        upgradeCloseHit = new Hit(0f, 0f, 0f, 0f, this::closeUpgrade);
        upgradeHits.add(upgradeCloseHit);
        for (int tier = TerminalUpgradePanel.MIN_TIER; tier <= TerminalUpgradePanel.MAX_TIER; tier++) {
            final int target = tier;
            Hit hit = new Hit(0f, 0f, 0f, 0f,
                    () -> TerminalUpgradePanel.act(upgradeState, target));
            upgradeTierHits[tier - TerminalUpgradePanel.MIN_TIER] = hit;
            upgradeHits.add(hit);
        }
    }

    /** 入口卡紧贴结构层数浮窗下沿；浮窗被拖动时入口跟着走。 */
    private void syncUpgradeEntryHit() {
        float y = layerY + LAYER_H + TerminalUpgradePanel.ENTRY_GAP;
        if (upgradeEntryHit == null || upgradeEntryHitY != y) {
            upgradeEntryHitY = y;
            upgradeEntryHit.y = y;
        }
    }

    /** 结构升级面板宽度随内容（机器名 / 材料名）变化，命中框每帧按当前宽度重算。 */
    private void syncUpgradeHits() {
        syncUpgradeEntryHit();
        if (upgradeState == null || upgradeCloseHit == null) return;
        float pw = TerminalUpgradePanel.panelWidth(upgradeState);
        upgradeCloseHit.x = TerminalUpgradePanel.closeX(pw);
        upgradeCloseHit.y = TerminalUpgradePanel.closeY();
        upgradeCloseHit.w = TerminalUpgradePanel.closeW();
        upgradeCloseHit.h = TerminalUpgradePanel.closeH();
        for (int tier = TerminalUpgradePanel.MIN_TIER; tier <= TerminalUpgradePanel.MAX_TIER; tier++) {
            Hit hit = upgradeTierHits[tier - TerminalUpgradePanel.MIN_TIER];
            if (hit == null) continue;
            hit.x = TerminalUpgradePanel.actionX(pw);
            hit.y = TerminalUpgradePanel.actionY(tier);
            hit.w = TerminalUpgradePanel.ACTION_W;
            hit.h = TerminalUpgradePanel.ACTION_H;
        }
    }

    private Hit find(List<Hit> list, float ox, float oy, float mx, float my) {
        for (int i = list.size() - 1; i >= 0; i--) {
            Hit h = list.get(i);
            if (mx >= h.x + ox && mx <= h.x + h.w + ox && my >= h.y + oy && my <= h.y + h.h + oy) return h;
        }
        return null;
    }

    /** 命中优先级：结构升级面板 → 入口 → 浮窗 → 替换面板 → 主界面。 */
    private Hit pick(float x, float y) {
        syncUpgradeHits();
        // 结构升级面板在最上层：展开时先判它，否则点面板会被下面的元素抢走。
        if (upgradeOpen && upgradeState != null) {
            Hit u = find(upgradeHits, TerminalUpgradePanel.panelX(upgradeState),
                    TerminalUpgradePanel.PANEL_Y, x, y);
            if (u != null) return u;
        }
        if (upgradeState != null && upgradeEntryHit != null
                && x >= upgradeEntryHit.x && x <= upgradeEntryHit.x + upgradeEntryHit.w
                && y >= upgradeEntryHit.y && y <= upgradeEntryHit.y + upgradeEntryHit.h) {
            return upgradeEntryHit;
        }
        Hit h = find(layerHits, layerX, layerY, x, y);
        if (h != null) return h;
        if (replaceOpen) {
            h = find(replaceHits, replaceX, replaceY, x, y);
            if (h != null) return h;
        }
        return find(shellHits, 0f, 0f, x, y);
    }

    // ────────────────────────────── 生命周期

    @Override
    protected void init() {
        super.init();
        this.scale = Math.min((float) width / W, (float) height / H);
        this.originX = Math.round((width - W * scale) * 0.5f);
        this.originY = Math.round((height - H * scale) * 0.5f);
        // 窗口 resize 会再次走 init()：启动序列只播一次，不能因为改窗口大小重播。
        if (this.openedAt == 0L) {
            this.openedAt = System.nanoTime();
            if (noBoot || reportPage != null) {
                // 报告链接直接展示内容，不播启动序列。
                this.openedAt -= 2_000_000_000L;
                bootDone = true;
                skipAt = 0f;
            }
        }
        this.bootDone = this.bootDone || seconds >= T_TOTAL;
        loadState();
    }

    private ItemStack heldStack() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return ItemStack.EMPTY;
        if (hand != null) {
            ItemStack s = mc.player.getItemInHand(hand);
            if (!s.isEmpty()) return s;
        }
        for (ItemStack s : mc.player.getInventory().items) {
            if (s.getItem() == com.gtlmodular.common.data.GTLModularItems.WHALE_TERMINAL.get()) return s;
        }
        return ItemStack.EMPTY;
    }

    private void loadState() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) {
            playerName = mc.player.getGameProfile().getName();
            operatorText = playerName + " · OPERATOR";
        }
        // 聊天链接报告：不依赖手持终端物品，直接把报告铺到新终端界面上。
        if (reportPage != null) {
            applyReport(reportPage);
            buildReportGroups(reportPage);
        }
        if (preview) return;
        ItemStack stack = heldStack();
        if (stack.isEmpty()) return;

        layer = Math.max(1, Math.min(648, ShanhaiUltimateTerminalConfig.getRepeatCount(stack)));
        layerText = String.valueOf(layer);
        flags[0] = ShanhaiUltimateTerminalConfig.isMirrored(stack) ? 1 : 0;
        flags[1] = ShanhaiUltimateTerminalConfig.isReplaceMode(stack) ? 1 : 0;
        flags[2] = ShanhaiUltimateTerminalConfig.isAbsoluteReplaceMode(stack) ? 1 : 0;
        flags[3] = ShanhaiUltimateTerminalConfig.isAeMode(stack) ? 1 : 0;
        flags[4] = ShanhaiUltimateTerminalConfig.isOrderMode(stack) ? 1 : 0;
        flags[5] = ShanhaiUltimateTerminalConfig.isNoChamberMode(stack) ? 1 : 0;
        flags[6] = ShanhaiUltimateTerminalConfig.isDismantleMode(stack) ? 1 : 0;
        flags[7] = ShanhaiUltimateTerminalConfig.isModuleCheckMode(stack) ? 1 : 0;

        String family = ShanhaiUltimateTerminalConfig.getReplacementFamily(stack);
        int raw = ShanhaiUltimateTerminalConfig.getReplacementTier(stack, family);
        for (int i = 0; i < FAM_KEYS.length; i++) {
            if (!FAM_KEYS[i].equals(family)) continue;
            familyIndex = i;
            tierDisplayIndex = clampDisplay(i, raw);
            break;
        }

        var ae = ShanhaiUltimateTerminalConfig.getBoundAe(stack);
        if (ae != null) boundAeText = ae.dimension().location() + " " + ae.pos().toShortString();

        // 主机名沿用「本次登录真扫过才算」的口径，避免重进游戏后挂着上次那台机器。
        machineName = "待扫描目标";
        upgradePos = null;
        var ctrl = ShanhaiUltimateTerminalConfig.getBoundController(stack);
        ShanhaiTerminalReport report = ShanhaiTerminalReportClient.latestScan();
        if (ctrl != null && mc.level != null && report != null
                && report.type() == ShanhaiTerminalReport.Type.SCAN
                && ctrl.pos().equals(report.target())) {
            // 只有本次登录真扫过的控制器才给升级入口，和机器名同一口径。
            upgradePos = ctrl.pos();
            var machine = com.gregtechceu.gtceu.api.machine.MetaMachine.getMachine(mc.level, ctrl.pos());
            if (machine instanceof com.gregtechceu.gtceu.api.machine.multiblock.MultiblockControllerMachine controller) {
                var def = controller.getDefinition();
                if (def != null) {
                    String name = def.asStack().getHoverName().getString();
                    machineName = name.replaceAll("§.", "");
                }
            }
        }
        applyReport(report);
        refreshUpgradeState();
    }

    /**
     * 重新读一次结构升级状态。
     *
     * <p>升级 / 降级由服务端执行，等级字段走 {@code @DescSynced} 同步回客户端；
     * 每帧现读一次，面板上的等级与材料进度不会停在点按钮之前。
     */
    private void refreshUpgradeState() {
        upgradeState = upgradePos == null
                ? null : TerminalUpgradePanel.read(upgradePos, machineName);
        // 机器没了 / 不是分级机器 ⇒ 面板必须跟着收起，否则会画一个空壳。
        if (upgradeState == null) upgradeOpen = false;
    }

    /** 配置里存的是 BlockMap 原始下标，界面格子上用的是展示序。 */
    private int clampDisplay(int fam, int raw) {
        int n = TerminalTierPanel.count(FAM_KEYS[fam]);
        if (n <= 0) return 0;
        String wanted = TerminalTierPanel.nameForRaw(FAM_KEYS[fam], raw);
        List<String> names = TerminalTierPanel.names(FAM_KEYS[fam]);
        int at = names.indexOf(wanted);
        return at >= 0 ? at : Math.max(0, Math.min(raw, n - 1));
    }

    private void applyReport(@Nullable ShanhaiTerminalReport r) {
        if (r == null) return;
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
        if (r.elapsedMs() > 0L) scanMs = r.elapsedMs();
        for (int i = 0; i < chamberOn.length; i++) {
            ShanhaiChamberClassifier.Type type = ShanhaiChamberClassifier.Type.values()[i];
            String label = Component.translatable(type.translationKey()).getString();
            int color = type.color() & 0xFFFFFF;
            boolean found = r.categories().stream()
                    .anyMatch(cat -> cat.label().getString().equals(label)
                            || (cat.color() & 0xFFFFFF) == color);
            chamberOn[i] = found;
        }
        machineNameIfScanned(r);
        scanDirty = true;
        badgeDirty = true;
    }

    private void machineNameIfScanned(ShanhaiTerminalReport r) {
        // loadState 已按「本次登录扫过」填过机器名；这里只补报告里的坐标（右栏与时钟用）。
        if (r.target() != null) {
            String coords = r.target().toShortString();
            if (boundAeText.indexOf(' ') >= 0) {
                boundAeText = boundAeText.substring(0, boundAeText.indexOf(' ') + 1) + coords;
            }
        }
    }

    // ────────────────────────────── 完整报告页

    private void buildReportGroups(ShanhaiTerminalReport r) {
        reportGroups.clear();
        reportCategories.clear();
        java.util.LinkedHashMap<Long, ReportGroup> grouped = new java.util.LinkedHashMap<>();
        List<ShanhaiTerminalReport.Category> cats = r.categories();
        List<Component> names = r.names();
        List<List<net.minecraft.world.item.Item>> icons = r.icons();
        List<Component> details = r.details();
        for (ShanhaiTerminalReport.Line line : r.lines()) {
            int ci = line.category();
            int ni = line.name();
            if (ci < 0 || ci >= cats.size() || ni < 0 || ni >= names.size()) continue;
            long key = ((long) ci << 32) | (ni & 0xFFFFFFFFL);
            ReportGroup group = grouped.get(key);
            if (group == null) {
                String category = stripColorCodes(cats.get(ci).label().getString());
                String name = TerminalFonts.clip(Fam.SANS, 12f,
                        stripColorCodes(names.get(ni).getString()), 610f);
                ItemStack icon = ItemStack.EMPTY;
                if (ni < icons.size() && !icons.get(ni).isEmpty()) {
                    icon = new ItemStack(icons.get(ni).get(0));
                }
                String detail = ni < details.size()
                        ? TerminalFonts.clip(Fam.SANS, 10f,
                        stripColorCodes(details.get(ni).getString()), 980f)
                        : "";
                group = new ReportGroup(reportGroups.size(), category, name,
                        cats.get(ci).color() & 0xFFFFFF, icon, detail);
                grouped.put(key, group);
                reportGroups.add(group);
                if (!reportCategories.contains(category)) reportCategories.add(category);
            }
            group.coords.add(line.pos());
        }
        reportExpanded = new boolean[reportGroups.size()];
        if (reportExpanded.length > 0) reportExpanded[0] = true;
        reportFilter = -1;
        reportScroll = 0;
        String type = r.type().name().toLowerCase(java.util.Locale.ROOT);
        reportTitle = Component.translatable(
                "gui.gtlmodular.whale_terminal.report.title_" + type).getString();
        int[] c = r.counts();
        reportCounts = switch (r.type()) {
            case SCAN -> Component.translatable("gui.gtlmodular.whale_terminal.report.counts_scan",
                    at(c, 0), at(c, 1), at(c, 2), at(c, 3), at(c, 4)).getString();
            case BUILD -> Component.translatable("gui.gtlmodular.whale_terminal.report.counts_build",
                    at(c, 0), at(c, 1), at(c, 2)).getString();
            case CRAFT -> Component.translatable("gui.gtlmodular.whale_terminal.report.counts_craft",
                    at(c, 0), at(c, 1), at(c, 2), at(c, 3)).getString();
            case MODULES -> Component.translatable("gui.gtlmodular.whale_terminal.report.counts_modules",
                    at(c, 0)).getString();
        };
        reportTarget = r.target().equals(BlockPos.ZERO) ? ""
                : Component.translatable("gui.gtlmodular.whale_terminal.report.target",
                fmtPos(r.target())).getString();
        reportSummary = TerminalFonts.clip(Fam.SANS, 11f,
                stripColorCodes(r.summary().getString()), REPORT_W - 34f);
        rebuildReportVisible();
    }

    private static int at(int[] values, int index) {
        return index >= 0 && index < values.length ? Math.max(0, values[index]) : 0;
    }

    private void rebuildReportVisible() {
        reportVisible.clear();
        for (ReportGroup group : reportGroups) {
            if (reportFilter < 0
                    || (reportFilter < reportCategories.size()
                    && reportCategories.get(reportFilter).equals(group.category))) {
                reportVisible.add(group);
            }
        }
        rebuildReportFilterText();
        reportScroll = Math.max(0, Math.min(reportScroll, maxReportScroll()));
    }

    private void rebuildReportFilterText() {
        if (reportFilter < 0 || reportFilter >= reportCategories.size()) {
            reportFilterText = Component.translatable(
                    "gui.gtlmodular.whale_terminal.report.filter_all",
                    reportPage == null ? 0 : reportPage.lines().size()).getString();
            return;
        }
        String category = reportCategories.get(reportFilter);
        int count = 0;
        for (ReportGroup group : reportGroups) {
            if (category.equals(group.category)) count += group.coords.size();
        }
        reportFilterText = Component.translatable(
                "gui.gtlmodular.whale_terminal.report.filter", category, count).getString();
    }

    private void cycleReportFilter() {
        reportFilter = reportCategories.isEmpty() ? -1
                : (reportFilter + 2) % (reportCategories.size() + 1) - 1;
        rebuildReportVisible();
    }

    private float reportGroupHeight(ReportGroup group) {
        float h = REPORT_ROW_H;
        if (reportExpanded[group.index]) {
            if (!group.detail.isEmpty()) h += 20f;
            h += Math.min(group.coords.size(), 64) * 18f;
        }
        return h;
    }

    private int maxReportScroll() {
        float total = 0f;
        for (ReportGroup group : reportVisible) total += reportGroupHeight(group);
        return Math.max(0, Math.round(total - (reportListBottom - reportListTop)));
    }

    private void drawReportPage(P p) {
        p.rect(0f, 0f, W, H, 0x66111214);

        float x = REPORT_X;
        float y = REPORT_Y;
        float w = REPORT_W;
        float h = REPORT_H;
        p.rect(x, y, w, h, CARD);
        p.outline(x, y, w, h, INK);
        cornerBrackets(p, x, y, w, h);

        p.rect(x + 1f, y + 1f, w - 2f, 56f, INK);
        p.tb(Fam.MONO, 10f, "REPORT // 完整报告", x + REPORT_PAD, y + 10f, 1.8f, LIME);
        p.tm(Fam.SANS, 19f, reportTitle, x + REPORT_PAD, y + 26f, 0f, INVERSE, true);
        reportButton(p, x + w - REPORT_PAD - REPORT_HEADER_CLOSE_W, y + 13f,
                REPORT_HEADER_CLOSE_W, 30f, "× 关闭", true);

        p.tm(Fam.SANS, 11f, reportCounts, x + REPORT_PAD, y + 66f, 0f, MUTE);
        if (!reportTarget.isEmpty()) {
            p.tm(Fam.MONO, 10f, reportTarget, x + REPORT_PAD, y + 84f, 0.6f, MUTE);
        }
        if (!reportSummary.isEmpty()) {
            p.tm(Fam.SANS, 11f, reportSummary, x + REPORT_PAD, y + 101f, 0f, INK);
        }

        reportListTop = y + 126f;
        reportListBottom = REPORT_BTN_Y - 12f;
        p.hline(x + REPORT_PAD, x + w - REPORT_PAD, reportListTop - 20f, LINE);
        p.t(Fam.MONO, 9f, "类别", x + 44f, reportListTop - 15f, 1.2f, MUTE);
        p.t(Fam.MONO, 9f, "材料 / 说明", x + 200f, reportListTop - 15f, 1.2f, MUTE);
        p.t(Fam.MONO, 9f, "数量", x + w - REPORT_PAD - 360f, reportListTop - 15f, 1.2f, MUTE);
        p.t(Fam.MONO, 9f, "坐标", x + w - REPORT_PAD - 330f, reportListTop - 15f, 1.2f, MUTE);
        p.hline(x + REPORT_PAD, x + w - REPORT_PAD, reportListTop - 2f, LINE);

        int sx1 = Math.round(originX + (x + REPORT_PAD) * scale);
        int sy1 = Math.round(originY + reportListTop * scale);
        int sx2 = Math.round(originX + (x + w - REPORT_PAD) * scale);
        int sy2 = Math.round(originY + reportListBottom * scale);
        p.g.enableScissor(sx1, sy1, sx2, sy2);
        float rowY = reportListTop - reportScroll;
        for (ReportGroup group : reportVisible) {
            float rowH = reportGroupHeight(group);
            if (rowY + rowH >= reportListTop && rowY <= reportListBottom) {
                drawReportRow(p, group, x, w, rowY);
            }
            rowY += rowH;
        }
        p.g.disableScissor();

        if (reportPage != null && reportPage.omitted() > 0) {
            p.tm(Fam.SANS, 10f, Component.translatable(
                    "gui.gtlmodular.whale_terminal.report.omitted", reportPage.omitted()).getString(),
                    x + REPORT_PAD, reportListBottom + 2f, 0f, MUTE);
        }

        float by = REPORT_BTN_Y;
        float bx = x + REPORT_PAD;
        reportButton(p, bx, by, REPORT_COPY_W, REPORT_BTN_H,
                Component.translatable("gui.gtlmodular.whale_terminal.report.copy_all").getString(), false);
        bx += REPORT_COPY_W + 10f;
        reportButton(p, bx, by, REPORT_BOX_W, REPORT_BTN_H,
                Component.translatable("gui.gtlmodular.whale_terminal.report.show_boxes").getString(), false);
        bx += REPORT_BOX_W + 10f;
        reportButton(p, bx, by, REPORT_FILTER_W, REPORT_BTN_H, reportFilterText, false);
        reportButton(p, x + w - REPORT_PAD - REPORT_CLOSE_W, by, REPORT_CLOSE_W, REPORT_BTN_H,
                Component.translatable("gui.gtlmodular.whale_terminal.close").getString(), true);

        if (!reportNotice.isEmpty() && System.currentTimeMillis() < reportNoticeUntil) {
            float nw = wm(Fam.SANS, 10f, reportNotice, 0f) + 20f;
            p.rect(x + REPORT_PAD, by - 28f, nw, 20f, INK);
            p.tm(Fam.SANS, 10f, reportNotice, x + REPORT_PAD + 10f, by - 23f, 0f, INVERSE);
        }
    }

    private void drawReportRow(P p, ReportGroup group, float x, float w, float y) {
        boolean hover = mouseX >= x + REPORT_PAD && mouseX < x + w - REPORT_PAD
                && mouseY >= y && mouseY < y + REPORT_ROW_H;
        if (hover) p.rect(x + REPORT_PAD, y, w - 2f * REPORT_PAD, REPORT_ROW_H, COBALT05);
        p.rect(x + REPORT_PAD, y + 8f, 3f, 18f, 0xFF000000 | group.color);

        boolean open = reportExpanded[group.index];
        p.t(Fam.MONO, 11f, open ? "−" : "+", x + 25f, y + 10f, 0f, INK);
        p.tm(Fam.SANS, 11f, group.category, x + 44f, y + 9f, 0f, MUTE);
        drawItemIcon(p, group.icon, x + 176f, y + 9f, 16f);
        p.tm(Fam.SANS, 12f, group.name, x + 200f, y + 8f, 0f, INK);
        String count = "×" + group.coords.size();
        p.tmr(Fam.MONO, 11f, count, x + w - REPORT_PAD - 360f, y + 9f, 0f, INK, true);
        String coord = open && !group.coords.isEmpty() ? fmtPos(group.coords.get(0)) : "—";
        p.t(Fam.MONO, 9f, coord, x + w - REPORT_PAD - 330f, y + 10f, 0.4f, MUTE);

        float yy = y + REPORT_ROW_H;
        if (open) {
            if (!group.detail.isEmpty()) {
                p.tm(Fam.SANS, 10f, group.detail, x + 200f, yy + 2f, 0f, MUTE);
                yy += 20f;
            }
            for (int i = 0; i < group.coords.size() && i < 64; i++) {
                p.hline(x + 200f, x + 206f, yy + 7f, LINE24);
                p.vline(x + 200f, yy + 7f, yy + 14f, LINE24);
                p.t(Fam.MONO, 9f, fmtPos(group.coords.get(i)), x + 212f, yy + 3f, 0.4f, MUTE);
                yy += 18f;
            }
        }
        p.hline(x + REPORT_PAD, x + w - REPORT_PAD, y + REPORT_ROW_H - 1f, LINE2);
    }

    private void reportButton(P p, float x, float y, float w, float h, String label, boolean fill) {
        boolean hover = mouseX >= x && mouseX <= x + w && mouseY >= y && mouseY <= y + h;
        if (fill) {
            p.rect(x, y, w, h, INK);
            p.outline(x, y, w, h, hover ? LIME : INK);
        } else {
            p.rect(x, y, w, h, hover ? LIME16 : PAPER);
            p.outline(x, y, w, h, hover ? COBALT : INK);
        }
        p.tcb(Fam.SANS, 11f, label, x + w * 0.5f, y + (h - 13f) * 0.5f + 1f,
                0f, fill ? INVERSE : INK);
    }

    private static String fmtPos(BlockPos pos) {
        return pos.getX() + ", " + pos.getY() + ", " + pos.getZ();
    }

    private static String stripColorCodes(String s) {
        if (s == null || s.indexOf('§') < 0) return s == null ? "" : s;
        StringBuilder sb = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char ch = s.charAt(i);
            if (ch == '§' && i + 1 < s.length()) {
                i++;
                continue;
            }
            sb.append(ch);
        }
        return sb.toString();
    }

    private void setReportNotice(String text) {
        reportNotice = text;
        reportNoticeUntil = System.currentTimeMillis() + 2500L;
    }

    private void copyReport() {
        StringBuilder sb = new StringBuilder();
        int count = 0;
        for (ReportGroup group : reportVisible) {
            for (BlockPos pos : group.coords) {
                if (sb.length() > 0) sb.append('\n');
                sb.append(fmtPos(pos));
                count++;
            }
        }
        Minecraft.getInstance().keyboardHandler.setClipboard(sb.toString());
        setReportNotice(Component.translatable(
                "gui.gtlmodular.whale_terminal.report.copied", count).getString());
    }

    private void showReportBoxes() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        List<com.gtlmodular.network.ShanhaiStructureHighlightPacket.Marker> markers = new ArrayList<>();
        for (ReportGroup group : reportVisible) {
            for (BlockPos pos : group.coords) {
                if (markers.size() >= 4096) break;
                if (pos.equals(BlockPos.ZERO)) continue;
                markers.add(new com.gtlmodular.network.ShanhaiStructureHighlightPacket.Marker(
                        pos, group.color));
            }
        }
        if (markers.isEmpty()) {
            setReportNotice(Component.translatable(
                    "gui.gtlmodular.whale_terminal.report.boxes_none").getString());
            return;
        }
        com.gtlmodular.client.ShanhaiStructureHighlightClient.highlightAsync(
                mc.level.dimension(), System.currentTimeMillis() + 30_000L, markers);
        setReportNotice(Component.translatable(
                "gui.gtlmodular.whale_terminal.report.boxes_shown", markers.size(), 30).getString());
    }

    /** 报告页优先接管点击：整页是模态，不再落到下面的终端控件。 */
    private void clickReport(float x, float y) {
        if (inRect(x, y, REPORT_X + REPORT_W - REPORT_PAD - REPORT_HEADER_CLOSE_W,
                REPORT_Y + 13f, REPORT_HEADER_CLOSE_W, 30f)) {
            onClose();
            return;
        }
        float by = REPORT_BTN_Y;
        float bx = REPORT_X + REPORT_PAD;
        if (inRect(x, y, bx, by, REPORT_COPY_W, REPORT_BTN_H)) {
            copyReport();
            return;
        }
        bx += REPORT_COPY_W + 10f;
        if (inRect(x, y, bx, by, REPORT_BOX_W, REPORT_BTN_H)) {
            showReportBoxes();
            return;
        }
        bx += REPORT_BOX_W + 10f;
        if (inRect(x, y, bx, by, REPORT_FILTER_W, REPORT_BTN_H)) {
            cycleReportFilter();
            return;
        }
        if (inRect(x, y, REPORT_X + REPORT_W - REPORT_PAD - REPORT_CLOSE_W,
                by, REPORT_CLOSE_W, REPORT_BTN_H)) {
            onClose();
            return;
        }
        if (y < reportListTop || y >= reportListBottom
                || x < REPORT_X + REPORT_PAD || x > REPORT_X + REPORT_W - REPORT_PAD) {
            return;
        }
        float rowY = reportListTop - reportScroll;
        for (ReportGroup group : reportVisible) {
            float rowH = reportGroupHeight(group);
            if (y >= rowY && y < rowY + REPORT_ROW_H) {
                reportExpanded[group.index] = !reportExpanded[group.index];
                reportScroll = Math.max(0, Math.min(reportScroll, maxReportScroll()));
                return;
            }
            rowY += rowH;
        }
    }

    private static boolean inRect(float x, float y, float rx, float ry, float rw, float rh) {
        return x >= rx && x <= rx + rw && y >= ry && y <= ry + rh;
    }

    // ────────────────────────────── 绘制

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        if (fixedT >= 0f) {
            seconds = fixedT;
            bootDone = false;
        } else {
            seconds = (System.nanoTime() - openedAt) / 1_000_000_000f;
            if (seconds >= T_TOTAL) bootDone = true;
        }
        TerminalFonts.setSheetScale(scale);
        this.mouseX = (mouseX - originX) / scale;
        this.mouseY = (mouseY - originY) / scale;
        // 升级/降级由服务端执行后同步回来，这里每帧现读，面板不会停在点按钮之前的状态。
        if (upgradePos != null) refreshUpgradeState();
        hoverHit = bootDone ? pick(this.mouseX, this.mouseY) : null;
        refreshTexts();
        painter.g = g;

        g.fill(0, 0, width, height, VOID);
        g.pose().pushPose();
        g.pose().translate(originX, originY, 0f);
        g.pose().scale(scale, scale, 1f);
        try {
            g.drawManaged(this::drawShell);
            // 弹层压在全部底图之上（HTML .opened z-index:15 / .layerFloat z-index:18）
            g.flush();
            g.drawManaged(this::drawOverlays);
            if (!bootDone) {
                g.flush();
                g.drawManaged(() -> drawBoot(painter));
            }
        } finally {
            g.pose().popPose();
        }
    }

    private void refreshTexts() {
        if (scanDirty) {
            scanPlace = String.valueOf(placeCount);
            scanConflict = String.valueOf(conflictCount);
            scanMissing = String.valueOf(missingCount);
            scanTime = scanMs + "ms";
            scanLayer = String.format("%03d", layer);
            scanValues[0] = scanConflict;
            scanValues[1] = scanMissing;
            scanValues[2] = scanTime;
            scanValues[3] = scanLayer;
            scanPct[0] = pct(conflictCount, 100);
            scanPct[1] = pct(missingCount, 100);
            scanPct[2] = scanMs > 0 ? 1f : 0f;
            scanPct[3] = Math.min(1f, 0.3f + layer / 648f * 0.7f);
            scanDirty = false;
        }
        if (badgeDirty) {
            chamberBadge = "8 TYPES · " + requiredCount() + " REQUIRED";
            badgeDirty = false;
        }
        LocalTime now = LocalTime.now();
        int sec = now.getSecond();
        if (sec != lastSecond) {
            lastSecond = sec;
            clockHhmm = String.format("%02d:%02d", now.getHour(), now.getMinute());
            clockSs = String.format("%02d", sec);
        }
        if (!boundAeText.equals(boundSnapshot)) {
            boundSnapshot = boundAeText;
            locText = locationPrefix() + " ";
        }
    }

    /** 主界面：网格 / 危险条 / 角标 / 厂牌 / 时钟 / 三栏 / 底栏。 */
    private void drawShell() {
        P p = painter;
        p.a = 1f;

        // 底纸 + 48px 细网格 + 160px 粗网格（SVG pattern 的等价物，每帧 82 条线）
        p.rect(0, 0, W, H, PAPER);
        for (float x = 0; x < W; x += 48f) p.vline(x, 0, H, GRID48);
        for (float y = 0; y < H; y += 48f) p.hline(0, W, y, GRID48);
        for (float x = 0; x < W; x += 160f) p.vline(x, 0, H, GRID160);
        for (float y = 0; y < H; y += 160f) p.hline(0, W, y, GRID160);
        // ★ 纸底与网格必须独立成批：drawManaged 把 gui(色块) 与 guiTextured(文字)
        // 攒到批末统一出队，两套缓冲顺序不保证。底纸若与文字同批、晚于文字出队，
        // 就会把整屏文字盖掉（色块/网格/进度条还在，只剩字全没）——历史
        // 90233984 修过同类问题，这里照做：底纸落完立刻 flush。
        painter.g.flush();

        // 顶栏红白危险条纹已按用户要求移除（不再绘制）。
        p.a = reveal(R_CORNER);
        drawCorners(p);
        p.a = reveal(R_BRAND);
        drawBrand(p);
        p.a = reveal(R_CLOCK);
        drawClock(p);
        p.a = reveal(R_RAILHD);
        drawRailHead(p);
        p.a = reveal(R_RTRIGGER);
        drawReplaceTrigger(p);
        for (int i = 0; i < SW.length; i++) {
            p.a = reveal(R_SW + i * REVEAL_STEP);
            drawSwitch(p, i);
        }
        for (int i = 0; i < 2; i++) {
            p.a = reveal(R_PANEL + i * REVEAL_STEP);
            drawRightPanel(p, i);
        }
        p.a = reveal(R_FOOTER);
        drawFooter(p);
        p.a = 1f;
    }

    /** 弹层：中央替换部件面板 + 左下结构层数浮窗 + 结构升级入口/面板。 */
    private void drawOverlays() {
        P p = painter;
        p.a = 1f;
        if (reportPage != null) {
            drawReportPage(p);
            return;
        }
        if (replaceOpen) drawReplacePanel(p);
        if (upgradeOpen && upgradeState != null) {
            TerminalUpgradePanel.drawPanel(p, upgradeState);
        }
        p.a = reveal(R_LAYER);
        drawLayerFloat(p);
        // 结构升级入口：扫到可升级机器才出现，紧贴结构层数浮窗下方（顺序：结构层数 → 结构升级）。
        if (upgradeState != null) {
            syncUpgradeEntryHit();
            TerminalUpgradePanel.drawEntry(p, upgradeState, upgradeOpen,
                    hoverHit == upgradeEntryHit, upgradeEntryHit.y);
        }
        p.a = 1f;
    }

    private float reveal(float at) {
        if (seconds >= at) return 1f;
        if (skipAt >= 0f) return Math.max(0f, Math.min(1f, (seconds - skipAt) / REVEAL_FADE));
        return 0f;
    }

    private void drawCorners(P p) {
        // 视口四角 bracket：16px 臂、2px 粗、偏移 12px
        p.rect(12f, 12f, 16f, 2f, INK);
        p.rect(12f, 12f, 2f, 16f, INK);
        p.rect(W - 28f, 12f, 16f, 2f, INK);
        p.rect(W - 14f, 12f, 2f, 16f, INK);
        p.rect(12f, H - 14f, 16f, 2f, INK);
        p.rect(12f, H - 28f, 2f, 16f, INK);
        p.rect(W - 28f, H - 14f, 16f, 2f, INK);
        p.rect(W - 14f, H - 28f, 2f, 16f, INK);
    }

    /** 面板四角 bracket：10px 臂、2px 粗、内缩 6px。 */
    private void cornerBrackets(P p, float x, float y, float w, float h) {
        float bx = x + 6f;
        float by = y + 6f;
        float ex = x + w - 6f;
        float ey = y + h - 6f;
        p.rect(bx, by, 10f, 2f, INK);
        p.rect(bx, by, 2f, 10f, INK);
        p.rect(ex - 10f, by, 10f, 2f, INK);
        p.rect(ex - 2f, by, 2f, 10f, INK);
        p.rect(bx, ey - 2f, 10f, 2f, INK);
        p.rect(bx, ey - 10f, 2f, 10f, INK);
        p.rect(ex - 10f, ey - 2f, 10f, 2f, INK);
        p.rect(ex - 2f, ey - 10f, 2f, 10f, INK);
    }

    /** 硬边投影：右、下各一条 3px 实体矩形（不用 box-shadow）。 */
    private void hardShadow(P p, float x, float y, float w, float h) {
        p.rect(x + w + 1f, y + 4f, 3f, h, SH);
        p.rect(x + 4f, y + h + 1f, w, 3f, SH);
    }

    private void drawBrand(P p) {
        float x = 24f;
        float kickW = wt(Fam.MONO, 10f, BRAND_KICK, 1.8f);
        p.tb(Fam.MONO, 10f, BRAND_KICK, x, 20f, 1.8f, INK);
        float sx = x + kickW + 10f;
        p.t(Fam.MONO, 10f, "GTL MODULAR ", sx, 20f, 1.8f, MUTE);
        sx += wt(Fam.MONO, 10f, "GTL MODULAR ", 1.8f) + 1.8f;
        p.t(Fam.MONO, 10f, "//", sx, 20f, 1.8f, INK);
        sx += wt(Fam.MONO, 10f, "//", 1.8f) + 1.8f;
        p.t(Fam.MONO, 10f, brandSeqTail, sx, 20f, 1.8f, MUTE);

        p.tm(Fam.DISPLAY, 28f, "哦鲸鲸终端", x, 40f, -0.56f, INK, true);
        p.t(Fam.MONO, 10f, BRAND_SUB, x, 74f, 1.6f, MUTE);

        float y = 98f;
        float h = 36f;
        String kick = "TARGET / 扫描目标";
        float kickW2 = wm(Fam.MONO, 10f, kick, 1.4f) + 24f;
        p.rect(x, y, kickW2, h, INK);
        p.tm(Fam.MONO, 10f, kick, x + 12f, 110f, 1.4f, INVERSE, true);
        float vw = 640f - kickW2;
        p.rect(x + kickW2, y, vw, h, CARD);
        p.hline(x + kickW2, x + 640f, y, LINE);
        p.hline(x + kickW2, x + 640f, y + h - 1f, LINE);
        p.vline(x + 640f - 1f, y, y + h, LINE);
        p.tm(Fam.SANS, 17f, machineName, x + kickW2 + 12f, 105f, 0f, INK, true);
        p.t(Fam.MONO, 10f, operatorText, x + 640f - 12f, 110f, 0f, MUTE, true);
    }

    private void drawClock(P p) {
        float right = W - 24f;
        float ssW = wt(Fam.MONO, 13.5f, clockSs, 0f);
        p.t(Fam.MONO, 13.5f, clockSs, right, 56f, 0f, ORANGE_DEEP, true);
        p.t(Fam.DISPLAY_LIGHT, 56f, clockHhmm, right - ssW - 4f, 20f, -2f, INK, true);
        float suffixW = wt(Fam.MONO, 10f, "// ONLINE", 0.8f);
        p.t(Fam.MONO, 10f, locText, right - suffixW, 79.5f, 0.8f, MUTE, true);
        p.t(Fam.MONO, 10f, "// ONLINE", right, 79.5f, 0.8f, ORANGE_DEEP, true);
    }

    private String locationPrefix() {
        String dim = "OVERWORLD";
        String coords = "128, 64, -372";
        int sp = boundAeText.indexOf(' ');
        if (sp > 0) {
            dim = boundAeText.substring(0, sp);
            coords = boundAeText.substring(sp + 1);
        }
        int colon = dim.lastIndexOf(':');
        if (colon >= 0) dim = dim.substring(colon + 1);
        return dim.toUpperCase() + " @ " + coords;
    }

    private void drawRailHead(P p) {
        p.tb(Fam.MONO, 10f, "CONTROL // 08 SWITCHES", RAIL_X, 151f, 1.8f, INK);
        float tagW = wt(Fam.MONO, 9f, "READY", 1.08f) + 14f;
        float tx = RAIL_X + RAIL_W - tagW;
        p.rect(tx, 150f, tagW, 14f, LIME);
        p.t(Fam.MONO, 9f, "READY", tx + 7f, 152f, 1.08f, INK);
        p.hline(RAIL_X, RAIL_X + RAIL_W, 174f, LINE);
    }

    private void drawReplaceTrigger(P p) {
        float x = RAIL_X;
        float y = RTRIGGER_Y;
        float w = RAIL_W;
        float h = RTRIGGER_H;
        p.rect(x, y, w, h, CARD);
        p.outline(x, y, w, h, hoverHit == triggerHit ? COBALT : INK);
        hardShadow(p, x, y, w, h);
        p.tm(Fam.MONO, 10f, "REPLACE // 替换部件", x + 15f, 201f, 1.4f, MUTE);
        p.tm(Fam.DISPLAY, 22f, "替换部件", x + 15f, 219f, 0f, INK, true);
        String cta = "点击展开 ▶";
        float ctaW = wm(Fam.SANS, 11f, cta, 0.88f) + 24f;
        p.rect(x + 15f, 253f, ctaW, 31f, INK);
        p.rect(x + 15f, 281f, ctaW, 3f, LIME);
        p.tm(Fam.SANS, 11f, cta, x + 27f, 262f, 0.88f, INVERSE);
    }

    private void drawSwitch(P p, int i) {
        float x = RAIL_X;
        float y = SW_Y0 + i * SW_STEP;
        float w = RAIL_W;
        float h = SW_H;
        boolean on = flags[i] != 0;
        boolean hov = hoverHit == swHits[i];
        p.rect(x, y, w, h, CARD);
        p.outline(x, y, w, h, LINE12);
        if (hov) {
            p.hline(x, x + w, y, COBALT);
            p.vline(x, y, y + h, COBALT);
            p.vline(x + w - 1f, y, y + h, COBALT);
        }
        if (on) p.rect(x, y + h - 3f, w, 3f, LIME);

        p.t(Fam.MONO, 10f, SW_IDX[i], x + 13f, y + 16.2f, 0f, on ? INK : MUTE);
        float nx = x + 41f;
        p.tm(Fam.SANS, 14f, SW[i][0], nx, y + 8f, 0f, INK, true);
        p.t(Fam.MONO, 9f, SW[i][1], nx, y + 24.8f, 0.9f, MUTE);

        float leverX = x + 216f;
        float leverY = y + 19.7f;
        p.rect(leverX, leverY, 44f, 5f, 0x1F111214);
        // OFF 用「白芯 + 墨描边」的实体旋钮，避免 13×13 纯黑块被误认成没画出来的图标
        p.rect(on ? leverX + 31f : leverX, leverY - 4f, 13f, 13f, on ? LIME : PAPER);
        p.outline(on ? leverX + 31f : leverX, leverY - 4f, 13f, 13f, INK);
        p.t(Fam.MONO, 10f, on ? "ON" : "OFF", x + w - 13f, y + 16.2f, 1f, on ? INK : MUTE, true);
    }

    private void drawRightPanel(P p, int idx) {
        float x = RIGHT_X;
        float w = RIGHT_W;
        float y = idx == 0 ? PANEL1_Y : PANEL2_Y;
        float h = idx == 0 ? PANEL1_H : PANEL2_H;
        p.rect(x, y, w, h, CARD);
        p.outline(x, y, w, h, LINE24);
        cornerBrackets(p, x, y, w, h);

        float px = x + PANEL_PAD;
        float py = y + PANEL_PAD;
        String head = idx == 0 ? "CHAMBERS // 成型所需舱室" : "SCAN // 扫描报告";
        p.tm(Fam.MONO, 10f, head, px, py + 1f, 1.8f, INK, true);
        String badge = idx == 0 ? chamberBadge : "VERIFY · OK";
        float bw = wt(Fam.MONO, 9f, badge, 1.08f) + 14f;
        float bx = x + w - PANEL_PAD - bw;
        p.rect(bx, py, bw, 14f, idx == 0 ? INK : LIME);
        p.t(Fam.MONO, 9f, badge, bx + 7f, py + 2f, 1.08f, idx == 0 ? INVERSE : INK);
        p.hline(px, x + w - PANEL_PAD, py + 25f, LINE);

        if (idx == 0) {
            drawChamberRows(p, x, w, y);
        } else {
            drawScanPanel(p, x, w, y, h, px, py);
        }
    }

    private void drawChamberRows(P p, float x, float w, float y) {
        for (int i = 0; i < CH.length; i++) {
            float ry = y + 42f + i * 30f;
            boolean req = "必需".equals(CH[i][2]);
            boolean on = chamberOn[i];
            if (hoverHit == chHits[i]) p.rect(x + PANEL_PAD, ry, w - 2f * PANEL_PAD, 30f, COBALT05);
            p.rect(x + PANEL_PAD, ry + 10f, 9f, 9f, chamberColor(i));
            p.outline(x + PANEL_PAD, ry + 10f, 9f, 9f, INK);
            p.tm(Fam.SANS, 12f, CH[i][0], x + 35f, ry + 6.5f, 0f, req ? INK : MUTE, req);
            p.t(Fam.MONO, 10f, CH[i][1], x + 134f, ry + 8.5f, 0f, MUTE);
            p.tm(Fam.SANS, 10f, CH[i][2], x + 281f, ry + 8.5f, 0f, req ? INK : MUTE);
            p.tmr(Fam.SANS, 10f, on ? "已放" : "缺失", x + w - PANEL_PAD, ry + 8.5f, 0f, on ? COBALT : MUTE, on);
            p.hline(x + PANEL_PAD, x + w - PANEL_PAD, ry + 29f, LINE2);
        }
    }

    private void drawScanPanel(P p, float x, float w, float y, float h, float px, float py) {
        // 主指标：可放置
        float kpiY = py + 25f + 14f;
        p.tb(Fam.DISPLAY, 64f, scanPlace, px, kpiY, -1.92f, INK);
        p.tmr(Fam.MONO, 10f, "可放置", x + w - PANEL_PAD, kpiY + 26f, 1.8f, INK, true);
        p.t(Fam.MONO, 10f, "PLACEABLE", x + w - PANEL_PAD, kpiY + 43f, 1.8f, MUTE, true);
        p.hline(px, x + w - PANEL_PAD, kpiY + 70f, LINE);

        // 4 条次级指标：在剩余高度内均匀分布，带底部分隔线
        float rowsTop = kpiY + 70f + 4f;
        float rowsBottom = y + h - PANEL_PAD - 12f - 14f;
        float rowH = 38f;
        float lastH = 37f;
        float gap = (rowsBottom - rowsTop - 3f * rowH - lastH) / 3f;
        float ry = rowsTop;
        for (int i = 0; i < 4; i++) {
            p.tm(Fam.MONO, 10f, SCAN_LABELS[i], px, ry + 12.5f, 1f, MUTE);
            float barX = px + 106f;
            float barW = 163f;
            float barY = ry + 15f;
            p.rect(barX, barY, barW, 7f, 0x1F111214);
            float fill = barW * scanPct[i];
            p.rect(barX, barY, Math.max(0f, fill - 6f), 7f, INK);
            if (fill > 0f) p.rect(barX + Math.max(0f, fill - 6f), barY, Math.min(6f, fill), 7f, LIME);
            p.t(Fam.MONO, 11f, scanValues[i], x + w - PANEL_PAD, ry + 12f, 0f, INK, true);
            if (i < 3) p.hline(px, x + w - PANEL_PAD, ry + rowH - 1f, LINE2);
            ry += rowH + gap;
        }

        // 底部刻度尺：28 根，每 5 根主刻度
        float rulerY = y + h - PANEL_PAD - 12f;
        for (int i = 0; i < 28; i++) {
            boolean maj = i % 5 == 0;
            p.rect(px + i * 12f, rulerY + (maj ? 1f : 7f), 1f, maj ? 11f : 5f, maj ? INK : RULER_MINOR);
        }
    }

    private static float pct(int v, int base) {
        return Math.max(0f, Math.min(1f, v / (float) base));
    }

    private int requiredCount() {
        int n = 0;
        for (int v : chamberRequired) if (v > 0) n++;
        return n == 0 ? 6 : n;
    }

    private void drawLayerFloat(P p) {
        float x = layerX;
        float y = layerY;
        float w = RAIL_W;
        float h = LAYER_H;
        p.rect(x, y, w, h, CARD);
        p.outline(x, y, w, h, INK);
        hardShadow(p, x, y, w, h);
        p.rect(x + 1f, y + 1f, w - 2f, 30f, INK);
        p.tm(Fam.MONO, 10f, "STRUCTURE // 结构层数", x + 13f, y + 10f, 1.8f, INVERSE, true);
        p.t(Fam.MONO, 9f, "DRAG ⋮⋮", x + w - 13f, y + 10.5f, 0.9f, 0x80F2F0EB, true);

        float cy = y + 45f;
        stepButton(p, x + 83.5f, cy, "−", stepMinusHit);
        p.rect(x + 123.5f, cy, 64f, 30f, PAPER);
        p.outline(x + 123.5f, cy, 64f, 30f, INK);
        if (layerFocused) p.rect(x + 123.5f, cy + 27f, 64f, 3f, LIME);
        if (!layerText.isEmpty()) {
            p.t(Fam.MONO, 15f, layerText,
                    x + 123.5f + 32f - wt(Fam.MONO, 15f, layerText, 0f) / 2f, cy + 7f, 0f, COBALT);
        }
        stepButton(p, x + 197.5f, cy, "+", stepPlusHit);
    }

    private void stepButton(P p, float x, float y, String label, Hit hit) {
        p.rect(x, y, 30f, 30f, hoverHit == hit ? LIME : PAPER);
        p.outline(x, y, 30f, 30f, INK);
        p.t(Fam.MONO, 16f, label, x + 15f - wt(Fam.MONO, 16f, label, 0f) / 2f, y + 5f, 0f, INK);
    }

    private void toggleReplace() {
        if (replaceOpen) closeReplace();
        else replaceOpen = true;
    }

    /** 原型 closeReplace：收起并把面板位置复位。 */
    private void closeReplace() {
        replaceOpen = false;
        replaceX = repHomeX;
        replaceY = repHomeY;
    }

    private void toggleUpgrade() {
        upgradeOpen = !upgradeOpen;
        // 两个面板互斥：结构升级展开时收起替换面板，避免叠在一起。
        if (upgradeOpen) closeReplace();
    }

    private void closeUpgrade() {
        upgradeOpen = false;
    }

    private boolean insideReplacePanel(float x, float y) {
        return x >= replaceX && x <= replaceX + repW
                && y >= replaceY && y <= replaceY + replaceHeight;
    }

    private void drawReplacePanel(P p) {
        float x = replaceX;
        float y = replaceY;
        float h = replaceHeight;
        final float s = REPLACE_SCALE;
        float headH = OHD_H * s;
        float cellFont = 11f * s;
        float cellH = 32f;
        float iconBox = 16f;
        float leftPad = 8f;
        float iconGap = 8f;
        p.rect(x, y, repW, h, CARD);
        p.outline(x, y, repW, h, INK);
        hardShadow(p, x, y, repW, h);
        p.rect(x + 1f, y + 1f, repInnerW, headH, INK);
        p.tm(Fam.MONO, 10f * s, "REPLACE // 替换部件", x + 15f * s, y + 15f * s, 1.8f, INVERSE, true);
        float cx = x + 1f + repInnerW - 14f * s - closeWidth;
        p.rect(cx, y + 10f * s, closeWidth, 22f * s, INK);
        p.outline(cx, y + 10f * s, closeWidth, 22f * s, INVERSE);
        p.tm(Fam.SANS, 12f * s, "× 收起", cx + 10f * s, y + 14f * s, 0f, INVERSE);

        float famX = x + repPadX;
        int at = 0;
        for (int f = 0; f < FAM_KEYS.length; f++) {
            float fy = y + famTop[f];
            p.tm(Fam.SANS, 11f * s, FAM_CN[f], famX, fy, 0f, INK, true);
            p.hline(famX, x + repW - repPadX, fy + 17f * s, LINE);
            for (int i = 0; i < famCount[f]; i++) {
                float cxp = x + cellX[at];
                float cyp = y + cellY[at];
                float cw = cellW[at];
                boolean sel = f == familyIndex && i == tierDisplayIndex;
                boolean hov = hoverHit == cellHits[at];
                p.rect(cxp, cyp, cw, cellH, sel ? LIME16 : PAPER);
                p.outline(cxp, cyp, cw, cellH, sel ? LIME : (hov ? COBALT : LINE));
                drawItemIcon(p, cellIcons[at], cxp + leftPad, cyp + (cellH - iconBox) * 0.5f, iconBox);
                p.tm(Fam.SANS, cellFont, cellLabels[at],
                        cxp + leftPad + iconBox + iconGap,
                        cyp + Math.max(0f, (cellH - cellFont * 1.16f) * 0.5f), 0f, INK);
                at++;
            }
        }
    }

    /** 真实物品图标；取不到图标时画空心占位框，绝不再画黑块。 */
    private void drawItemIcon(P p, ItemStack stack, float x, float y, float box) {
        p.g.flush();
        if (stack == null || stack.isEmpty()) {
            p.rect(x, y, box, box, PAPER);
            p.outline(x, y, box, box, LINE);
        } else {
            // 物品图标保持 16px 原生分辨率居中，避免 4/3 非整数缩放把贴图采样糊
            float ix = x + (box - 16f) * 0.5f;
            float iy = y + (box - 16f) * 0.5f;
            p.g.renderItem(stack, Math.round(ix), Math.round(iy));
        }
        p.g.flush();
    }


    private void pickTier(int fam, int tier) {
        familyIndex = fam;
        tierDisplayIndex = tier;
        if (preview || hand == null) return;
        String key = FAM_KEYS[fam];
        int raw = TerminalTierPanel.rawIndexForDisplay(key, tier);
        GTLModularNetwork.CHANNEL.sendToServer(
                new UltimateTerminalConfigPacket(hand, Field.REPLACEMENT, raw, key));
    }

    private void drawFooter(P p) {
        p.hline(24f, W - 24f, FOOTER_Y, LINE);
        // 左侧 60 根刻度尺，底对齐
        for (int i = 0; i < 60; i++) {
            boolean maj = i % 5 == 0;
            p.rect(24f + i * 12f, maj ? 1045f : 1051f, 1f, maj ? 11f : 5f, maj ? INK : RULER_MINOR);
        }
        float y = 1043f;
        float x = W - 24f;
        float readyW = wt(Fam.MONO, 10f, "SYS READY", 1f);
        x -= readyW + 1f;
        p.t(Fam.MONO, 10f, "SYS READY", x, y, 1f, MUTE);
        x -= 12f + wt(Fam.MONO, 10f, "//", 1f) + 1f;
        p.t(Fam.MONO, 10f, "//", x, y, 1f, MUTE);
        x -= 12f + wt(Fam.MONO, 10f, "BOOT ONLINE", 1f) + 1f;
        p.t(Fam.MONO, 10f, "BOOT ONLINE", x, y, 1f, MUTE);
        x -= 12f + 8f;
        p.rect(x, 1045f, 8f, 8f, LIME);
        p.outline(x, 1045f, 8f, 8f, INK);
    }

    // ────────────────────────────── 启动序列

    private void drawBoot(P p) {
        float s = seconds;
        float raw = s <= T_WIPE_START ? 0f
                : s >= T_WIPE_END ? 1f
                : (s - T_WIPE_START) / (T_WIPE_END - T_WIPE_START);
        float wipe = easeInOut(raw);
        float left = wipe * W;

        p.a = 1f;
        if (left < W) {
            // 暗幕只保留切线右侧：scissor 用屏幕坐标（applyScissor 不乘 pose）
            int sx1 = Math.round(originX + left * scale);
            int sy1 = Math.round(originY);
            int sx2 = Math.round(originX + W * scale);
            int sy2 = Math.round(originY + H * scale);
            p.g.enableScissor(sx1, sy1, sx2, sy2);
            try {
                p.rect(0, 0, W, H, VOID);
                for (float x = 0; x < W; x += 32f) p.vline(x, 0, H, VOID_GRID);
                for (float y = 0; y < H; y += 32f) p.hline(0, W, y, VOID_GRID);
                for (float x = 0; x < W; x += 160f) p.vline(x, 0, H, VOID_GRID2);
                for (float y = 0; y < H; y += 160f) p.hline(0, W, y, VOID_GRID2);

                float cx = W * 0.5f;
                p.tc(Fam.MONO, 11f, BOOT_KICK, cx, 371f, 2.64f, LIME);
                p.tcb(Fam.DISPLAY, 38f, "哦鲸鲸终端", cx, 398f, -0.76f, INVERSE);
                p.tc(Fam.MONO, 10f, bootSubText, cx, 460f, 1.8f, MUTE);
                String phase = s < T_UNLOCK ? BOOT_PHASES[0]
                        : s < T_ASSEMBLE ? BOOT_PHASES[1]
                        : s < T_ASSEMBLE_END ? BOOT_PHASES[2]
                        : BOOT_PHASES[3];
                p.tc(Fam.MONO, 12f, phase, cx, 512f, 2.4f, LIME);
                for (int i = 0; i < BAR_WIDTHS.length; i++) {
                    float by = 560f + i * 9f;
                    boolean lit = s >= 0.03f + i * 0.035f;
                    p.rect(cx - BAR_WIDTHS[i] / 2f, by, BAR_WIDTHS[i], 3f, lit ? BAR_ON : BAR_OFF);
                }
                p.t(Fam.MONO, 9f, BOOT_FOOT, 24f, 1048f, 1.44f, MUTE);
            } finally {
                p.g.disableScissor();
            }
        }

        // 光刃紧贴切线，带 9px 拖尾（在裁切区之外）
        if (s >= T_BLADE && s <= T_WIPE_END) {
            float bx = left - 3f;
            p.rect(bx - 9f, 0f, 9f, H, BLADE_TRAIL);
            p.rect(bx, 0f, 3f, H, LIME);
        }
    }

    private static float easeInOut(float t) {
        return t < 0.5f ? 2f * t * t : 1f - (float) Math.pow(-2f * t + 2f, 2) / 2f;
    }

    private void beginDrag(String what) {
        dragging = what;
        dragStartX = mouseX;
        dragStartY = mouseY;
        dragBaseX = "replace".equals(what) ? replaceX : layerX;
        dragBaseY = "replace".equals(what) ? replaceY : layerY;
    }

    private void skipBoot() {
        if (bootDone) return;
        bootDone = true;
        skipAt = seconds;
    }

    // ────────────────────────────── 输入

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (button != 0) return super.mouseClicked(mx, my, button);
        float x = (float) ((mx - originX) / scale);
        float y = (float) ((my - originY) / scale);
        if (!bootDone) {
            // 暗幕还没擦完时点击 = 跳过；擦完后不再吞点击，直接透传给本次命中的元素。
            boolean stillVeiled = seconds < T_WIPE_END;
            skipBoot();
            if (stillVeiled) return true;
        }
        if (reportPage != null) {
            clickReport(x, y);
            return true;
        }
        // HTML document click：点面板外（且不是展开入口）自动收起；命中元素自己的处理器照常执行。
        boolean closeOutside = replaceOpen && !insideReplacePanel(x, y)
                && !(x >= RAIL_X && x <= RAIL_X + RAIL_W
                && y >= RTRIGGER_Y && y <= RTRIGGER_Y + RTRIGGER_H);
        // 结构升级面板同理：点面板外、且不是入口卡本身，就收起。
        syncUpgradeEntryHit();
        boolean closeUpgradeOutside = upgradeOpen && !insideUpgradePanel(x, y)
                && !(upgradeEntryHit != null
                && x >= upgradeEntryHit.x && x <= upgradeEntryHit.x + upgradeEntryHit.w
                && y >= upgradeEntryHit.y && y <= upgradeEntryHit.y + upgradeEntryHit.h);
        Hit h = pick(x, y);
        if (h != null) {
            if (h != inputHit) layerFocused = false;
            h.action().run();
        } else {
            layerFocused = false;
        }
        if (closeOutside) closeReplace();
        if (closeUpgradeOutside) closeUpgrade();
        return h != null;
    }

    /** 展开的结构升级面板是否覆盖指定逻辑坐标。 */
    private boolean insideUpgradePanel(float x, float y) {
        if (upgradeState == null) return false;
        float px = TerminalUpgradePanel.panelX(upgradeState);
        float py = TerminalUpgradePanel.PANEL_Y;
        return x >= px && x <= px + TerminalUpgradePanel.panelWidth(upgradeState)
                && y >= py && y <= py + TerminalUpgradePanel.panelHeight(upgradeState);
    }

    @Override
    public void mouseMoved(double mx, double my) {
        if (dragging == null) {
            super.mouseMoved(mx, my);
            return;
        }
        float x = (float) ((mx - originX) / scale);
        float y = (float) ((my - originY) / scale);
        boolean rep = "replace".equals(dragging);
        float w = rep ? repW : RAIL_W;
        float h = rep ? replaceHeight : LAYER_H;
        float nx = rep
                ? Math.max(REPLACE_MIN_X, Math.min(REPLACE_MAX_X - w, dragBaseX + x - dragStartX))
                : Math.max(0f, Math.min(W - w, dragBaseX + x - dragStartX));
        float ny = rep
                ? Math.max(REPLACE_MIN_Y, Math.min(REPLACE_MAX_Y - h, dragBaseY + y - dragStartY))
                : Math.max(0f, Math.min(H - h, dragBaseY + y - dragStartY));
        if (rep) {
            replaceX = nx;
            replaceY = ny;
            return;
        }
        layerX = nx;
        layerY = ny;
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        dragging = null;
        return super.mouseReleased(mx, my, button);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double delta) {
        if (reportPage != null) {
            reportScroll = (int) Math.max(0, Math.min(maxReportScroll(),
                    reportScroll - delta * REPORT_ROW_H));
            return true;
        }
        if (replaceOpen) return false;
        float x = (float) ((mx - originX) / scale);
        float y = (float) ((my - originY) / scale);
        if (x >= layerX + 123.5f && x <= layerX + 187.5f && y >= layerY + 45f && y <= layerY + 75f) {
            setLayer(layer + (delta > 0 ? 1 : -1));
            return true;
        }
        return false;
    }

    @Override
    public boolean charTyped(char c, int modifiers) {
        if (layerFocused && c >= '0' && c <= '9') {
            if (layerText.length() < 4) layerText += c;
            if (!layerText.isEmpty()) {
                int v = parseLayerText();
                int clamped = clampLayer(v);
                if (clamped != v) layerText = String.valueOf(clamped);
                applyLayer(clamped);
            }
            return true;
        }
        return super.charTyped(c, modifiers);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (reportPage != null && keyCode == 256) {
            onClose();
            return true;
        }
        if (!bootDone && (keyCode == 256 || keyCode == 257)) {
            // 原型只响应 Esc / Enter 跳过启动，且不触发其它按键逻辑
            skipBoot();
            return true;
        }
        if (keyCode == 259 && layerFocused) {
            if (!layerText.isEmpty()) layerText = layerText.substring(0, layerText.length() - 1);
            if (!layerText.isEmpty()) applyLayer(clampLayer(parseLayerText()));
            return true;
        }
        if (keyCode == 256) {
            if (upgradeOpen) {
                closeUpgrade();
                return true;
            }
            if (replaceOpen) {
                closeReplace();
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

    private int parseLayerText() {
        try {
            return Integer.parseInt(layerText);
        } catch (NumberFormatException ignored) {
            return layer;
        }
    }

    private static int clampLayer(int v) {
        return Math.max(1, Math.min(648, v));
    }

    private void setLayer(int v) {
        int c = clampLayer(v);
        layerText = String.valueOf(c);
        applyLayer(c);
    }

    private void applyLayer(int v) {
        if (v == layer) return;
        layer = v;
        scanDirty = true;
        if (!preview && hand != null) {
            GTLModularNetwork.CHANNEL.sendToServer(
                    new UltimateTerminalConfigPacket(hand, Field.REPEAT, layer, ""));
        }
    }

    private void toggleFlag(int i) {
        flags[i] = flags[i] == 0 ? 1 : 0;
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
        GTLModularNetwork.CHANNEL.sendToServer(new UltimateTerminalConfigPacket(hand, f, flags[i], ""));
    }

    // ────────────────────────────── 宽度缓存

    /** 纯 ASCII / drawTracked 路径的宽度（CJK 走 Fam.CN）。 */
    private float wt(Fam fam, float size, String s, float tracking) {
        return cached("t" + fam.ordinal() + '|' + size + '|' + tracking + '|' + s,
                () -> TerminalFonts.trackedWidth(fam, size, s, tracking));
    }

    /** 混排路径的宽度（CJK 走 SANS）。 */
    private float wm(Fam fam, float size, String s, float tracking) {
        return cached("m" + fam.ordinal() + '|' + size + '|' + tracking + '|' + s,
                () -> TerminalFonts.mixedWidth(fam, size, s, tracking, Fam.SANS));
    }

    private float cached(String key, java.util.function.Supplier<Float> calc) {
        Float v = widthCache.get(key);
        if (v == null) {
            if (widthCache.size() > 1024) widthCache.clear();
            v = calc.get();
            widthCache.put(key, v);
        }
        return v;
    }

    // ────────────────────────────── 通用图元（alpha 统一在此应用）

    /** 通用图元（alpha 统一在此应用）。包内可见：{@link TerminalUpgradePanel} 复用同一套绘制。 */
    final class P {
        GuiGraphics g;
        float a = 1f;

        P(GuiGraphics g) {
            this.g = g;
        }

        /**
         * 1.20.1 的 GuiGraphics 里两套绘制方式不对称：{@code fill}(色块/线) 走 BufferSource，
         * 到 flush 才出队；{@code blit}(文字贴图) 走 Tesselator <b>立即</b>绘制。
         * 所以同一批里文字会先落屏，随后排队的卡片底色再整批盖上去 —— 表现就是「卡片还在、字全没了」。
         * 画任何文字前先把已排队的色块落盘。
         */
        private void flushBeforeText() {
            g.flush();
        }

        int col(int c) {
            if (a >= 0.999f) return c;
            int alpha = Math.round(((c >>> 24) & 0xFF) * Math.max(0f, Math.min(1f, a)));
            return (alpha << 24) | (c & 0x00FFFFFF);
        }

        void rect(float x, float y, float w, float h, int c) {
            if (a <= 0f || w <= 0f || h <= 0f) return;
            TerminalDraw.rect(g, x, y, w, h, col(c));
        }

        void hline(float x1, float x2, float y, int c) {
            if (a <= 0f) return;
            TerminalDraw.hline(g, x1, x2, y, col(c));
        }

        void vline(float x, float y1, float y2, int c) {
            if (a <= 0f) return;
            TerminalDraw.vline(g, x, y1, y2, col(c));
        }

        void outline(float x, float y, float w, float h, int c) {
            if (a <= 0f) return;
            TerminalDraw.outline(g, x, y, w, h, col(c));
        }

        void line(float x1, float y1, float x2, float y2, float t, int c) {
            if (a <= 0f) return;
            TerminalDraw.line(g, x1, y1, x2, y2, t, col(c));
        }

        void poly(float[] pts, int c) {
            if (a <= 0f) return;
            TerminalDraw.polygon(g, pts, col(c));
        }

        void t(Fam fam, float size, String s, float x, float y, float tracking, int c) {
            t(fam, size, s, x, y, tracking, c, false);
        }

        void t(Fam fam, float size, String s, float x, float y, float tracking, int c, boolean right) {
            if (a <= 0f || s == null || s.isEmpty()) return;
            // CSS 右对齐含尾部字距：字形起点 = 右边界 - 宽度 - tracking
            float px = right ? x - wt(fam, size, s, tracking) - tracking : x;
            flushBeforeText();
            TerminalFonts.drawTracked(g, fam, size, s, px, y, tracking, col(c));
        }

        void tm(Fam fam, float size, String s, float x, float y, float tracking, int c) {
            tm(fam, size, s, x, y, tracking, c, false);
        }

        void tm(Fam fam, float size, String s, float x, float y, float tracking, int c, boolean bold) {
            if (a <= 0f || s == null || s.isEmpty()) return;
            flushBeforeText();
            if (bold) {
                TerminalFonts.drawMixedHeavy(g, fam, size, s, x, y, tracking, col(c), Fam.SANS);
            } else {
                TerminalFonts.drawMixed(g, fam, size, s, x, y, tracking, col(c), Fam.SANS);
            }
        }

        /** 混排右对齐（含尾部字距补偿）。 */
        void tmr(Fam fam, float size, String s, float right, float y, float tracking, int c, boolean bold) {
            if (a <= 0f || s == null || s.isEmpty()) return;
            float px = right - wm(fam, size, s, tracking) - tracking;
            flushBeforeText();
            if (bold) {
                TerminalFonts.drawMixedHeavy(g, fam, size, s, px, y, tracking, col(c), Fam.SANS);
            } else {
                TerminalFonts.drawMixed(g, fam, size, s, px, y, tracking, col(c), Fam.SANS);
            }
        }

        /** 粗体左对齐（.kickb / 大数字）。 */
        void tb(Fam fam, float size, String s, float x, float y, float tracking, int c) {
            if (a <= 0f || s == null || s.isEmpty()) return;
            flushBeforeText();
            TerminalFonts.drawMixedHeavy(g, fam, size, s, x, y, tracking, col(c), Fam.SANS);
        }

        /** 以 cx 为水平中心绘制（CSS 居中含尾部字距）。 */
        void tc(Fam fam, float size, String s, float cx, float y, float tracking, int c) {
            if (a <= 0f || s == null || s.isEmpty()) return;
            float px = cx - (wt(fam, size, s, tracking) + tracking) / 2f;
            flushBeforeText();
            TerminalFonts.drawTracked(g, fam, size, s, px, y, tracking, col(c));
        }

        /** 粗体居中。 */
        void tcb(Fam fam, float size, String s, float cx, float y, float tracking, int c) {
            if (a <= 0f || s == null || s.isEmpty()) return;
            float px = cx - (wm(fam, size, s, tracking) + tracking) / 2f;
            flushBeforeText();
            TerminalFonts.drawMixedHeavy(g, fam, size, s, px, y, tracking, col(c), Fam.SANS);
        }
    }
}
