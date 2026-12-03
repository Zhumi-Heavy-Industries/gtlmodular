package com.gtlmodular.client.gui.terminal.print;

import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

import org.jetbrains.annotations.Nullable;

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
 * 哦鲸鲸终端 · v3 全屏合并版。
 *
 * <p>严格复刻 {@code whale-terminal-ui/whale_terminal_fullscreen_v3.html}：
 * 1920×1080 逻辑画布按窗口等比缩放居中，暖灰纸底 + 48/12px 工程网格 + 荧光绿工业 HUD；
 * 启动暗幕（光刃擦除 + 面板错峰落位）→ 左 8 开关导轨 / 中央留空舞台 / 右舱室与扫描报告 /
 * 可拖动结构层数浮窗 / 点击展开的 39 档替换部件面板。</p>
 *
 * <p>与旧 print 三页屏完全独立：这里没有页签、没有纸面颗粒、没有准星，也不复用它的绘制代码。
 * 只共用字体烘焙与档位数据源，以及写入物品配置的网络包。</p>
 */
public final class TerminalV3Screen extends Screen {

    private record Hit(float x, float y, float w, float h, Runnable action) {}

    // ────────────────────────────── 设计稿固定坐标
    private static final float RAIL_X = 24f;
    private static final float RAIL_Y = 150f;
    private static final float RAIL_W = 311f;
    private static final float RAIL_H = 834f;
    private static final float RTRIGGER_Y = 185f;
    private static final float RTRIGGER_H = 99f;
    private static final float SW_Y0 = 298f;
    private static final float SW_H = 48f;
    private static final float SW_STEP = 53f;
    private static final float STAGE_X = 355f;
    private static final float STAGE_Y = 150f;
    private static final float STAGE_W = 1148f;
    private static final float STAGE_H = 834f;
    private static final float RIGHT_X = 1523f;
    private static final float PANEL1_H = 294f;
    private static final float PANEL2_Y = 458f;
    private static final float LAYER_X = 24f;
    private static final float LAYER_Y = 772f;
    private static final float LAYER_H = 88f;
    private static final float REPLACE_W = 733f;
    private static final float REPLACE_X = 562.5f;
    private static final float REPLACE_Y = 174f;
    private static final float CELL_W = 112f;
    private static final float CELL_H = 28f;
    private static final float CELL_GAP = 5f;
    private static final float CELL_GRID_X = 18f;
    private static final float FOOTER_Y = 1000f;

    private final InteractionHand hand;
    private final boolean preview;

    // ────────────────────────────── 视口
    private float scale = 1f;
    private float originX;
    private float originY;
    private float mouseX;
    private float mouseY;
    private long openedAt;
    private float seconds;
    private boolean bootDone;

    // ────────────────────────────── 运行时数据（设计稿占位值，扫到报告即被真实值覆盖）
    private String playerName = "wangxiaoai";
    private String machineName = "待扫描目标";
    private String boundAeText = "OVERWORLD 128, 64, -37";
    private int placeCount = 96;
    private int conflictCount = 12;
    private int missingCount = 8;
    private long scanMs = 412L;
    private int layer = 1;
    private final int[] flags = new int[8];
    private final boolean[] chamberOn = new boolean[8];
    private final int[] chamberRequired = new int[8];
    private int familyIndex = DEFAULT_FAMILY;
    private int tierDisplayIndex = DEFAULT_TIER;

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
    private final List<Hit> hits = new ArrayList<>();
    private final P painter;

    public TerminalV3Screen(InteractionHand hand, boolean preview) {
        super(Component.literal("哦鲸鲸终端"));
        this.hand = hand;
        this.preview = preview;
        this.painter = new P(null);
        for (int i = 0; i < flags.length; i++) {
            flags[i] = Integer.parseInt(SW[i][2]);
        }
        for (int i = 0; i < chamberOn.length; i++) {
            chamberOn[i] = "1".equals(CH[i][4]);
        }
    }

    // ────────────────────────────── 生命周期

    @Override
    protected void init() {
        super.init();
        this.scale = Math.min((float) width / W, (float) height / H);
        this.originX = Math.round((width - W * scale) * 0.5f);
        this.originY = Math.round((height - H * scale) * 0.5f);
        // 窗口 resize 会再次走 init()：启动序列只播一次，不能因为改窗口大小重播。
        if (this.openedAt == 0L) this.openedAt = System.nanoTime();
        this.bootDone = seconds >= T_TOTAL;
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
        if (mc.player != null) playerName = mc.player.getGameProfile().getName();
        if (preview) return;
        ItemStack stack = heldStack();
        if (stack.isEmpty()) return;

        layer = Math.max(1, Math.min(648, ShanhaiUltimateTerminalConfig.getRepeatCount(stack)));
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
        var ctrl = ShanhaiUltimateTerminalConfig.getBoundController(stack);
        ShanhaiTerminalReport report = ShanhaiTerminalReportClient.latestScan();
        if (ctrl != null && mc.level != null && report != null
                && report.type() == ShanhaiTerminalReport.Type.SCAN
                && ctrl.pos().equals(report.target())) {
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

    // ────────────────────────────── 绘制

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        seconds = (System.nanoTime() - openedAt) / 1_000_000_000f;
        if (seconds >= T_TOTAL) bootDone = true;
        TerminalFonts.setSheetScale(scale);
        this.mouseX = (mouseX - originX) / scale;
        this.mouseY = (mouseY - originY) / scale;
        hits.clear();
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

    /** 主界面：网格 / 危险条 / 角标 / 厂牌 / 时钟 / 三栏 / 底栏。 */
    private void drawShell() {
        P p = painter;
        p.a = 1f;

        // 底纸 + 双层工程网格（.grid 48px / .grid2 12px 带径向遮罩，Java 端用更淡的全局网格等效）
        p.rect(0, 0, W, H, PAPER);
        for (float x = 0; x <= W; x += 48f) p.vline(x, 0, H, LINE2);
        for (float y = 0; y <= H; y += 48f) p.hline(0, W, y, LINE2);
        for (float x = 0; x <= W; x += 12f) p.vline(x, 0, H, 0x08111214);
        for (float y = 0; y <= H; y += 12f) p.hline(0, W, y, 0x08111214);

        p.a = reveal(R_DANGER);
        drawDanger(p);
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
        p.a = 1f;
        drawFooter(p);
    }

    /** 弹层：中央替换部件面板 + 左下结构层数浮窗。 */
    private void drawOverlays() {
        P p = painter;
        p.a = 1f;
        if (replaceOpen) drawReplacePanel(p);
        p.a = reveal(R_LAYER);
        drawLayerFloat(p);
        p.a = 1f;
    }

    private float reveal(float at) {
        if (bootDone) return 1f;
        if (seconds < at) return 0f;
        return Math.min(1f, (seconds - at) / REVEAL_FADE);
    }

    private void drawDanger(P p) {
        // repeating-linear-gradient(45deg, crimson 0 10px, transparent 10px 22px)
        for (float x = -24f; x < W + 24f; x += 22f) {
            p.line(x + 3f, 0f, x, 3f, 3f, CRIMSON);
        }
    }

    private void drawCorners(P p) {
        float[][] c = {{14, 14, 1, 1}, {W - 14, 14, -1, 1},
                {14, H - 14, 1, -1}, {W - 14, H - 14, -1, -1}};
        for (float[] q : c) {
            p.hline(q[0], q[0] + 22f * q[2], q[1], INK);
            p.vline(q[0], q[1], q[1] + 22f * q[3], INK);
        }
    }

    private void drawBrand(P p) {
        float x = 24f;
        p.tm(Fam.MONO, 11f, "RHINE LAB // GTL MODULAR // SYS.VER 0.3.532", x, 20f, 1.98f, MUTE);
        p.tm(Fam.DISPLAY, 32f, "哦鲸鲸终端", x, 38f, -0.64f, INK, true);

        p.tm(Fam.MONO, 10f, "WHALE TERMINAL // CONSTRUCTION & DEPLOYMENT UNIT",
                x, 74f, 1.6f, MUTE);

        float y = 100f;
        float kickW = p.w(Fam.MONO, 10f, "TARGET / 扫描目标", 1.4f) + 24f;
        p.rect(x, y, kickW, 30f, INK);
        p.tm(Fam.MONO, 10f, "TARGET / 扫描目标", x + 12f, y + 9f, 1.4f, INVERSE);
        p.rect(x + kickW, y, 640f - kickW, 30f, CARD);
        p.outline(x + kickW, y, 640f - kickW, 30f, LINE);
        p.vline(x + kickW, y, y + 30f, LINE);
        p.tm(Fam.SANS, 17f, machineName, x + kickW + 12f, y + 5f, 0f, INK);
        String operator = playerName + " · OPERATOR";
        float opW = p.w(Fam.MONO, 10f, operator, 0f);
        p.tm(Fam.MONO, 10f, operator, x + 640f - 12f - opW, y + 10f, 0f, MUTE);
    }

    private void drawClock(P p) {
        LocalTime now = LocalTime.now();
        String hhmm = String.format("%02d:%02d", now.getHour(), now.getMinute());
        String ss = String.format("%02d", now.getSecond());
        float right = W - 24f;
        float ssW = TerminalFonts.width(Fam.MONO, 13.5f, ss);
        p.t(Fam.MONO, 13.5f, ss, right - ssW, 58f, 0f, ORANGE_DEEP);
        float clockW = TerminalFonts.width(Fam.DISPLAY_LIGHT, 58f, hhmm) - 2f * (hhmm.length() - 1);
        p.t(Fam.DISPLAY_LIGHT, 58f, hhmm, right - ssW - 4f - clockW, 20f, -2f, INK);

        String loc = locationPrefix();
        float suffixW = p.w(Fam.MONO, 10f, "// ONLINE", 0.8f);
        p.t(Fam.MONO, 10f, loc, right - suffixW, 79f, 0.8f, MUTE, true);
        p.t(Fam.MONO, 10f, "// ONLINE", right, 79f, 0.8f, ORANGE_DEEP, true);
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
        p.t(Fam.MONO, 10f, "CONTROL // 08 SWITCHES", RAIL_X, RAIL_Y, 1.8f, INK);
        float tagW = p.w(Fam.MONO, 9f, "READY", 1.08f) + 14f;
        float tx = RAIL_X + RAIL_W - tagW;
        p.rect(tx, RAIL_Y - 1f, tagW, 14f, LIME);
        p.t(Fam.MONO, 9f, "READY", tx + 7f, RAIL_Y + 2f, 1.08f, INK);
        p.hline(RAIL_X, RAIL_X + RAIL_W, RAIL_Y + 21f, LINE);
    }

    private void drawReplaceTrigger(P p) {
        float x = RAIL_X, y = RTRIGGER_Y, w = RAIL_W, h = RTRIGGER_H;
        clipBox(p, x, y, w, h, CARD, replaceOpen ? COBALT : LINE24);
        p.tm(Fam.MONO, 10f, "REPLACE // 替换部件", x + 14f, y + 12f, 1.4f, MUTE);
        p.tm(Fam.SANS, 22f, "替换部件", x + 14f, y + 28f, 0f, INK, true);
        String cta = "点击展开 ▶";
        float ctaW = p.w(Fam.SANS, 11f, cta, 0.88f) + 24f;
        p.rect(x + 14f, y + 64f, ctaW, 26f, INK);
        p.rect(x + 14f, y + 87f, ctaW, 3f, LIME);
        p.tm(Fam.SANS, 11f, cta, x + 26f, y + 72f, 0.88f, INVERSE);
        p.hit(x, y, w, h, () -> replaceOpen = !replaceOpen);
    }

    private void drawSwitch(P p, int i) {
        float x = RAIL_X, y = SW_Y0 + i * SW_STEP, w = RAIL_W;
        boolean on = flags[i] != 0;
        p.rect(x, y, w, SW_H, CARD);
        p.outline(x, y, w, SW_H, LINE12);
        if (on) p.rect(x, y + SW_H - 3f, w, 3f, LIME);

        p.t(Fam.MONO, 10f, String.format("%02d", i + 1), x + 12f, y + 12f, 0f, MUTE);
        float nx = x + 40f;
        p.tm(Fam.SANS, 14f, SW[i][0], nx, y + 9f, 0f, INK, true);
        p.t(Fam.MONO, 9f, SW[i][1], nx, y + 28f, 0.9f, MUTE);

        float leverX = x + w - 12f - 28f - 10f - 44f;
        float leverY = y + 20f;
        p.rect(leverX, leverY, 44f, 5f, 0x1F111214);
        p.rect(on ? leverX + 31f : leverX, leverY - 4f, 13f, 13f, on ? LIME : INK);
        p.t(Fam.MONO, 10f, on ? "ON" : "OFF", x + w - 12f, y + 12f, 1f,
                on ? INK : MUTE, true);
        p.hit(x, y, w, SW_H, () -> toggleFlag(i));
    }

    private void drawRightPanel(P p, int idx) {
        float x = RIGHT_X, y = idx == 0 ? RAIL_Y : PANEL2_Y;
        float w = RIGHT_W;
        float h = idx == 0 ? PANEL1_H : (984f - PANEL2_Y);
        p.rect(x, y, w, h, CARD);
        clipBorder(p, x, y, w, h, 14f, LINE12);

        String head = idx == 0 ? "CHAMBERS // 成型所需舱室" : "SCAN // 扫描报告";
        p.tm(Fam.MONO, 10f, head, x + 16f, y + 16f, 1.8f, INK, true);
        String badge = idx == 0 ? "8 TYPES · " + requiredCount() + " REQUIRED" : "VERIFY · OK";
        float bw = p.w(Fam.MONO, 9f, badge, 1.08f) + 14f;
        float bx = x + w - 16f - bw;
        p.rect(bx, y + 14f, bw, 14f, idx == 0 ? INK : LIME);
        p.t(Fam.MONO, 9f, badge, bx + 7f, y + 17f, 1.08f, idx == 0 ? INVERSE : INK);
        p.hline(x + 16f, x + w - 16f, y + 38f, LINE);

        if (idx == 0) {
            for (int i = 0; i < CH.length; i++) {
                float ry = y + 39f + i * 30f;
                float cx = x + 20f;
                // .sq 旋转 45° 的 9×9 方块
                p.poly(new float[]{cx, ry, cx + 5f, ry + 5f, cx, ry + 10f, cx - 5f, ry + 5f},
                        chamberColor(i));
                p.tm(Fam.SANS, 12f, CH[i][0], x + 36f, ry - 1f, 0f, INK);
                p.t(Fam.MONO, 10f, CH[i][1], x + 130f, ry, 0f, MUTE);
                p.tm(Fam.SANS, 10f, CH[i][2], x + 258f, ry, 0f, MUTE);
                boolean on = chamberOn[i];
                p.tm(Fam.SANS, 10f, on ? "已放" : "缺失", x + w - 16f - 34f, ry, 0f,
                        on ? COBALT : MUTE, on);
                p.hline(x + 16f, x + w - 16f, ry + 29f, LINE2);
                final int k = i;
                p.hit(x + 16f, ry, w - 32f, 30f, () -> chamberOn[k] = !chamberOn[k]);
            }
        } else {
            String[] labels = {"可放置", "冲突", "缺失", "耗时", "结构层数"};
            String[] values = {String.valueOf(placeCount), String.valueOf(conflictCount),
                    String.valueOf(missingCount), scanMs + "ms", String.format("%03d", layer)};
            float[] pct = {pct(placeCount, 100), pct(conflictCount, 100), pct(missingCount, 100),
                    scanMs > 0 ? 1f : 0f, Math.min(1f, 0.3f + layer / 648f * 0.7f)};
            for (int i = 0; i < labels.length; i++) {
                float ry = y + 51f + i * 31f;
                p.tm(Fam.SANS, 10f, labels[i], x + 16f, ry, 1f, MUTE);
                float barX = x + 122f;
                float barW = 165f;
                p.rect(barX, ry + 3f, barW, 5f, 0x1F111214);
                float fill = barW * pct[i];
                p.rect(barX, ry + 3f, Math.max(0f, fill - 6f), 5f, INK);
                if (fill > 0f) p.rect(barX + Math.max(0f, fill - 6f), ry + 3f, Math.min(6f, fill), 5f, LIME);
                p.t(Fam.MONO, 11f, values[i], x + w - 16f, ry - 1f, 0f, INK, true);
            }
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
        float x = layerX, y = layerY, w = RAIL_W;
        p.rect(x + 2f, y + 3f, w, LAYER_H, SHADOW);
        p.rect(x, y, w, LAYER_H, CARD);
        p.outline(x, y, w, LAYER_H, INK);
        p.rect(x, y, w, 30f, INK);
        p.tm(Fam.MONO, 10f, "STRUCTURE // 结构层数", x + 12f, y + 9f, 1.8f, INVERSE, true);
        p.t(Fam.MONO, 9f, "DRAG ⋮⋮", x + w - 12f, y + 10f, 0.9f, 0x80F2F0EB, true);
        p.hit(x, y, w, 30f, () -> beginDrag("layer"));

        float cy = y + 44f;
        stepButton(p, x + 83.5f, cy, "−", -1);
        p.rect(x + 123.5f, cy, 64f, 30f, PAPER);
        p.outline(x + 123.5f, cy, 64f, 30f, INK);
        p.t(Fam.MONO, 15f, String.valueOf(layer),
                x + 123.5f + 32f - TerminalFonts.width(Fam.MONO, 15f, String.valueOf(layer)) / 2f,
                cy + 7f, 0f, COBALT);
        stepButton(p, x + 197.5f, cy, "+", 1);
    }

    private void stepButton(P p, float x, float y, String label, int delta) {
        p.rect(x, y, 30f, 30f, PAPER);
        p.outline(x, y, 30f, 30f, INK);
        p.t(Fam.MONO, 16f, label, x + 15f - TerminalFonts.width(Fam.MONO, 16f, label) / 2f,
                y + 6f, 0f, INK);
        p.hit(x, y, 30f, 30f, () -> setLayer(layer + delta));
    }

    private void setLayer(int v) {
        layer = Math.max(1, Math.min(648, v));
        if (!preview && hand != null) {
            GTLModularNetwork.CHANNEL.sendToServer(
                    new UltimateTerminalConfigPacket(hand, Field.REPEAT, layer, ""));
        }
    }

    /** 展开面板是否覆盖了指定逻辑坐标（含拖拽后的位置）。 */
    private boolean insideReplacePanel(float x, float y) {
        return x >= replaceX && x <= replaceX + REPLACE_W
                && y >= replaceY && y <= replaceY + replacePanelHeight();
    }

    private void drawReplacePanel(P p) {
        float x = replaceX, y = replaceY;
        float height = replacePanelHeight();
        p.rect(x, y, REPLACE_W, height, CARD);
        clipBorder(p, x, y, REPLACE_W, height, 14f, INK);
        p.rect(x, y, REPLACE_W, 30f, INK);
        p.tm(Fam.MONO, 10f, "REPLACE // 替换部件", x + 14f, y + 9f, 1.8f, INVERSE, true);
        String close = "× 收起";
        float cw = p.w(Fam.SANS, 12f, close, 0f) + 20f;
        p.rect(x + REPLACE_W - 14f - cw, y + 6f, cw, 18f, INK);
        p.outline(x + REPLACE_W - 14f - cw, y + 6f, cw, 18f, INVERSE);
        p.tm(Fam.SANS, 12f, close, x + REPLACE_W - 14f - cw + 10f, y + 9f, 0f, INVERSE);
        // 命中表逆序匹配：先登记标题条拖拽，后登记「× 收起」，否则按钮点不到。
        p.hit(x, y, REPLACE_W, 30f, () -> beginDrag("replace"));
        p.hit(x + REPLACE_W - 14f - cw, y + 6f, cw, 18f, () -> replaceOpen = false);

        float cy = y + 44f;
        for (int f = 0; f < FAM_KEYS.length; f++) {
            String key = FAM_KEYS[f];
            int n = TerminalTierPanel.count(key);
            p.tm(Fam.SANS, 11f, FAM_CN[f], x + CELL_GRID_X, cy, 0f, INK, true);
            p.hline(x + CELL_GRID_X, x + REPLACE_W - 18f, cy + 16f, LINE);
            float gy = cy + 23f;
            List<String> names = TerminalTierPanel.names(key);
            for (int i = 0; i < n; i++) {
                int col = i % 6, row = i / 6;
                float cx = x + CELL_GRID_X + col * (CELL_W + CELL_GAP);
                float yy = gy + row * (CELL_H + CELL_GAP);
                boolean sel = f == familyIndex && i == tierDisplayIndex;
                p.rect(cx, yy, CELL_W, CELL_H, sel ? LIME16 : PAPER);
                p.outline(cx, yy, CELL_W, CELL_H, sel ? LIME : LINE);
                drawCube(p, cx + 7f, yy + 7f);
                String label = i < names.size() ? names.get(i) : "?";
                p.tm(Fam.SANS, 11f, TerminalFonts.clip(Fam.SANS, 11f, label, CELL_W - 26f),
                        cx + 26f, yy + 7f, 0f, INK);
                final int fam = f, tier = i;
                p.hit(cx, yy, CELL_W, CELL_H, () -> pickTier(fam, tier));
            }
            int rows = Math.max(1, (n + 5) / 6);
            cy += 23f + rows * CELL_H + (rows - 1) * CELL_GAP + 12f;
        }
    }

    private float replacePanelHeight() {
        float total = 30f + 14f;
        for (String key : FAM_KEYS) {
            int n = TerminalTierPanel.count(key);
            int rows = Math.max(1, (n + 5) / 6);
            total += 23f + rows * CELL_H + (rows - 1) * CELL_GAP + 12f;
        }
        return total + 16f;
    }

    /** 设计稿 cell 里的 14×14 等距立方体（三面 + 深墨描边）。 */
    private void drawCube(P p, float x, float y) {
        p.poly(new float[]{x + 7f, y, x + 14f, y + 4f, x + 7f, y + 8f, x, y + 4f}, INVERSE);
        p.poly(new float[]{x, y + 4f, x + 7f, y + 8f, x + 7f, y + 14f, x, y + 10f}, FAINT);
        p.poly(new float[]{x + 14f, y + 4f, x + 7f, y + 8f, x + 7f, y + 14f, x + 14f, y + 10f}, 0xFFA8A59F);
        float[][] edges = {
                {x + 7f, y, x + 14f, y + 4f}, {x + 14f, y + 4f, x + 7f, y + 8f},
                {x + 7f, y + 8f, x, y + 4f}, {x, y + 4f, x + 7f, y},
                {x, y + 4f, x + 7f, y + 8f}, {x + 7f, y + 8f, x + 7f, y + 14f},
                {x + 7f, y + 8f, x + 14f, y + 4f}, {x + 14f, y + 4f, x + 14f, y + 10f},
                {x + 14f, y + 10f, x + 7f, y + 14f}, {x + 7f, y + 14f, x, y + 10f},
                {x, y + 10f, x, y + 4f},
        };
        for (float[] e : edges) p.line(e[0], e[1], e[2], e[3], 0.7f, INK);
    }

    private void pickTier(int fam, int tier) {
        familyIndex = fam;
        tierDisplayIndex = tier;
        replaceOpen = false;
        if (!preview && hand != null) {
            String key = FAM_KEYS[fam];
            int raw = TerminalTierPanel.rawIndexForDisplay(key, tier);
            GTLModularNetwork.CHANNEL.sendToServer(
                    new UltimateTerminalConfigPacket(hand, Field.REPLACEMENT, raw, key));
            Minecraft mc = Minecraft.getInstance();
            if (mc.player != null) {
                mc.player.displayClientMessage(Component.literal("§b[哦鲸鲸终端] 已选档位 · "
                        + TerminalTierPanel.name(key, tier)), true);
            }
        }
    }

    private void drawFooter(P p) {
        p.a = reveal(R_FOOTER);
        p.hline(24f, W - 24f, FOOTER_Y, LINE);
        float y = FOOTER_Y + 12f;
        float x = W - 24f;
        String ready = "SYS READY";
        x -= p.w(Fam.MONO, 10f, ready, 1f);
        p.t(Fam.MONO, 10f, ready, x, y, 1f, MUTE);
        x -= 12f + p.w(Fam.MONO, 10f, "//", 1f);
        p.t(Fam.MONO, 10f, "//", x, y, 1f, MUTE);
        x -= 12f + p.w(Fam.MONO, 10f, "BOOT ONLINE", 1f);
        p.t(Fam.MONO, 10f, "BOOT ONLINE", x, y, 1f, MUTE);
        x -= 12f + 8f;
        p.rect(x, y + 1f, 8f, 8f, LIME);
        p.outline(x, y + 1f, 8f, 8f, INK);
    }

    // ────────────────────────────── 启动序列

    private void drawBoot(P p) {
        float s = seconds;
        float wipe = s <= T_WIPE_START ? 0f
                : s >= T_WIPE_END ? 1f
                : (s - T_WIPE_START) / (T_WIPE_END - T_WIPE_START);
        float left = wipe * W;

        // 暗幕（HTML clip-path: inset(0 0 0 p%)，即左边已揭开、右边仍是暗幕）
        p.a = 1f;
        if (left < W) {
            p.rect(left, 0, W - left, H, VOID);
            for (float x = ((int) left / 32 + 1) * 32f; x < W; x += 32f) {
                p.vline(x, 0, H, VOID_GRID);
            }
            for (float y = 0; y < H; y += 32f) p.hline(Math.max(left, 0), W, y, VOID_GRID);
            for (float x = ((int) left / 160 + 1) * 160f; x < W; x += 160f) {
                p.vline(x, 0, H, VOID_GRID2);
            }
            for (float y = 0; y < H; y += 160f) p.hline(Math.max(left, 0), W, y, VOID_GRID2);
        }

        // 光刃：-4% → 102%，双层 glow
        if (s >= T_BLADE && s <= T_WIPE_END) {
            float bx = -W * 0.04f + W * 1.06f * wipe;
            p.rect(bx - 22f, 0, 46f, H, 0x1FB9E432);
            p.rect(bx - 6f, 0, 14f, H, 0x66B9E432);
            p.rect(bx - 1.5f, 0, 3f, H, LIME);
        }

        // 中央厂牌 / 相位 / 条码墙（暗幕揭开过半即被裁掉）
        float coreAlpha = Math.max(0f, 1f - wipe * 2.1f);
        if (coreAlpha > 0.01f) {
            p.a = coreAlpha;
            float cx = W * 0.5f;
            p.tc(Fam.MONO, 11f, "RHINE LAB // OBSIDIAN INVERSION", cx, H * 0.47f - 96f, 2.64f, LIME);
            p.tm(Fam.DISPLAY, 38f, "哦鲸鲸终端",
                    cx - p.w(Fam.DISPLAY, 38f, "哦鲸鲸终端", 0f) / 2f,
                    H * 0.47f - 70f, 0f, INVERSE, true);
            p.tc(Fam.MONO, 10f, "COLD BOOT SEQUENCE · SIGNATURE VERIFY · v0.3.532",
                    cx, H * 0.47f - 20f, 1.8f, MUTE);
            String phase = s < T_UNLOCK ? "SEALED // 0x00_VERIFY"
                    : s < T_ASSEMBLE ? "SWEEP // 0x01_LIME_INVERT"
                    : s < T_ASSEMBLE_END ? "UNFOLD // 0x02_ASSEMBLY_UI"
                    : "READY // 0x03_LINK_ESTABLISHED";
            p.tc(Fam.MONO, 12f, phase, cx, H * 0.47f + 20f, 2.4f, LIME);
            for (int i = 0; i < BAR_WIDTHS.length; i++) {
                float by = H * 0.47f + 60f + i * 9f;
                boolean lit = s >= 0.03f + i * 0.035f;
                p.rect(cx - BAR_WIDTHS[i] / 2f, by, BAR_WIDTHS[i], 3f, lit ? BAR_ON : BAR_OFF);
            }
        }
        p.a = 1f;
        p.t(Fam.MONO, 9f, "RHINE SYSTEMS // ENCRYPTED LINK ESTABLISHED", 24f, H - 22f, 1.44f, MUTE);
    }

    private void beginDrag(String what) {
        dragging = what;
        dragStartX = mouseX;
        dragStartY = mouseY;
        dragBaseX = "replace".equals(what) ? replaceX : layerX;
        dragBaseY = "replace".equals(what) ? replaceY : layerY;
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
            bootDone = true;
            if (stillVeiled) return true;
        }
        // HTML document click：点面板外（且不是展开入口）自动收起；命中元素自己的处理器照常执行。
        boolean closeOutside = replaceOpen && !insideReplacePanel(x, y)
                && !(x >= RAIL_X && x <= RAIL_X + RAIL_W
                && y >= RTRIGGER_Y && y <= RTRIGGER_Y + RTRIGGER_H);
        for (int i = hits.size() - 1; i >= 0; i--) {
            Hit h = hits.get(i);
            if (x >= h.x && x <= h.x + h.w && y >= h.y && y <= h.y + h.h) {
                h.action.run();
                if (closeOutside) replaceOpen = false;
                return true;
            }
        }
        if (closeOutside) replaceOpen = false;
        return false;
    }

    @Override
    public void mouseMoved(double mx, double my) {
        if (dragging == null) {
            super.mouseMoved(mx, my);
            return;
        }
        float x = (float) ((mx - originX) / scale);
        float y = (float) ((my - originY) / scale);
        float w = "replace".equals(dragging) ? REPLACE_W : RAIL_W;
        float h = "replace".equals(dragging) ? replacePanelHeight() : LAYER_H;
        float nx = Math.max(0f, Math.min(W - w, dragBaseX + x - dragStartX));
        float ny = Math.max(0f, Math.min(H - h, dragBaseY + y - dragStartY));
        if ("replace".equals(dragging)) {
            replaceX = nx;
            replaceY = ny;
        } else {
            layerX = nx;
            layerY = ny;
        }
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        dragging = null;
        return super.mouseReleased(mx, my, button);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double delta) {
        if (replaceOpen) return false;
        float x = (float) ((mx - originX) / scale);
        float y = (float) ((my - originY) / scale);
        if (x >= layerX + 123.5f && x <= layerX + 187.5f && y >= layerY + 44f && y <= layerY + 74f) {
            setLayer(layer + (delta > 0 ? 1 : -1));
            return true;
        }
        return false;
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (!bootDone) {
            boolean stillVeiled = seconds < T_WIPE_END;
            bootDone = true;
            if (stillVeiled) return true;
        }
        if (keyCode == 256) {
            if (replaceOpen) {
                replaceOpen = false;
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
        if (i == 6) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player != null) {
                mc.player.displayClientMessage(Component.literal(flags[i] == 1
                        ? "§b[哦鲸鲸终端] 拆解模式已开启 · 请右击控制器拆除结构并回收方块"
                        : "§b[哦鲸鲸终端] 拆解模式已关闭 · 右击控制器恢复普通施工"), true);
            }
        }
    }

    // ────────────────────────────── 通用图元（alpha 统一在此应用）

    private final class P {
        GuiGraphics g;
        float a = 1f;

        P(GuiGraphics g) {
            this.g = g;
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
            float px = right ? x - TerminalFonts.trackedWidth(fam, size, s, tracking) : x;
            TerminalFonts.drawTracked(g, fam, size, s, px, y, tracking, col(c));
        }

        /** 以 cx 为水平中心绘制（启动幕 .boot-core text-align:center）。 */
        void tc(Fam fam, float size, String s, float cx, float y, float tracking, int c) {
            if (a <= 0f || s == null || s.isEmpty()) return;
            float w = TerminalFonts.trackedWidth(fam, size, s, tracking);
            TerminalFonts.drawTracked(g, fam, size, s, cx - w / 2f, y, tracking, col(c));
        }

        void tm(Fam fam, float size, String s, float x, float y, float tracking, int c) {
            tm(fam, size, s, x, y, tracking, c, false);
        }

        void tm(Fam fam, float size, String s, float x, float y, float tracking, int c, boolean bold) {
            if (a <= 0f || s == null || s.isEmpty()) return;
            if (bold) {
                TerminalFonts.drawMixedHeavy(g, fam, size, s, x, y, tracking, col(c), Fam.SANS);
            } else {
                TerminalFonts.drawMixed(g, fam, size, s, x, y, tracking, col(c), Fam.SANS);
            }
        }

        void th(Fam fam, float size, String s, float x, float y, int c) {
            if (a <= 0f) return;
            TerminalFonts.drawHeavy(g, fam, size, s, x, y, col(c));
        }

        float w(Fam fam, float size, String s, float tracking) {
            return TerminalFonts.mixedWidth(fam, size, s, tracking, Fam.SANS);
        }

        void hit(float x, float y, float w, float h, Runnable action) {
            if (a <= 0f) return;
            hits.add(new Hit(x, y, w, h, action));
        }
    }

    /** CSS clip-path 切角：14px 0 / 100% 0 / 100% calc(100%-14px) / calc(100%-14px) 100% / 0 100% / 0 14px。 */
    private static void clipBox(P p, float x, float y, float w, float h,
                                int fill, int border) {
        p.poly(new float[]{x + 14f, y, x + w, y, x + w, y + h - 14f,
                x + w - 14f, y + h, x, y + h, x, y + 14f}, fill);
        clipBorder(p, x, y, w, h, 14f, border);
    }

    private static void clipBorder(P p, float x, float y, float w, float h,
                                   float cut, int border) {
        float[][] pts = {
                {x + cut, y}, {x + w, y}, {x + w, y + h - cut},
                {x + w - cut, y + h}, {x, y + h}, {x, y + cut},
        };
        for (int i = 0; i < pts.length; i++) {
            float[] a = pts[i], b = pts[(i + 1) % pts.length];
            p.line(a[0], a[1], b[0], b[1], 1f, border);
        }
    }
}
