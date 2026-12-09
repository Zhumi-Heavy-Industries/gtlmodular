package com.gtlmodular.client.gui.terminal.print;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Supplier;

import org.jetbrains.annotations.Nullable;

import com.gtlmodular.GTLModular;
import com.gtlmodular.client.ShanhaiStructureHighlightClient;
import com.gtlmodular.client.ShanhaiTerminalReportClient;
import com.gtlmodular.client.gui.terminal.TerminalPreviewOpener;
import com.gtlmodular.common.compat.structuretier.IStructureTierMachine;
import com.gtlmodular.common.compat.structuretier.StructureTierTrait;
import com.gtlmodular.common.compat.structuretier.TierCost;
import com.gtlmodular.common.item.ShanhaiUltimateTerminalConfig;
import com.gtlmodular.common.item.terminal.ShanhaiChamberClassifier;
import com.gtlmodular.common.item.terminal.ShanhaiTerminalReport;
import com.gtlmodular.network.GTLModularNetwork;
import com.gtlmodular.network.ShanhaiStructureHighlightPacket;
import com.gtlmodular.network.StructureUpgradeActionPacket;
import com.gtlmodular.network.UltimateTerminalConfigPacket;
import com.gtlmodular.network.UltimateTerminalConfigPacket.Field;
import com.lowdragmc.lowdraglib.gui.texture.ColorBorderTexture;
import com.lowdragmc.lowdraglib.gui.texture.ColorRectTexture;
import com.lowdragmc.lowdraglib.gui.texture.GuiTextureGroup;
import com.lowdragmc.lowdraglib.gui.texture.IGuiTexture;
import com.lowdragmc.lowdraglib.gui.texture.ItemStackTexture;
import com.lowdragmc.lowdraglib.gui.texture.TextTexture;
import com.lowdragmc.lowdraglib.gui.widget.ButtonWidget;
import com.lowdragmc.lowdraglib.gui.widget.DraggableScrollableWidgetGroup;
import com.lowdragmc.lowdraglib.gui.widget.ImageWidget;
import com.lowdragmc.lowdraglib.gui.widget.LabelWidget;
import com.lowdragmc.lowdraglib.gui.widget.ProgressWidget;
import com.lowdragmc.lowdraglib.gui.widget.SwitchWidget;
import com.lowdragmc.lowdraglib.gui.widget.Widget;
import com.lowdragmc.lowdraglib.gui.widget.WidgetGroup;

import com.mojang.blaze3d.systems.RenderSystem;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.fml.ModList;

/**
 * 哦鲸鲸终端 · LDLib 控件树版（新布局 + 旧终端视觉）。
 *
 * <p>控件全部由 LDLib 现成控件承载：{@link SwitchWidget}、{@link ButtonWidget}、
 * {@link LabelWidget}、{@link ImageWidget}、{@link ProgressWidget}、
 * {@link DraggableScrollableWidgetGroup}；只有层数输入用原版 {@link EditBox}
 * （LDLib 的 TextFieldWidget 依赖 ModularUI 容器聚焦，纯客户端宿主会 NPE）。</p>
 *
 * <p>服务端逻辑与网络协议沿用旧版：8 开关 / 层数 / 替换档位 / 结构升级分别发
 * {@code UltimateTerminalConfigPacket} 与 {@code StructureUpgradeActionPacket}。</p>
 */
public final class TerminalV3Screen extends Screen {

    // ────────────────────────────── 设计画布（宽度收到 1/3，高度不变，主内容单栏滚动）
    private static final int W = 266;
    private static final int H = 356;
    private static final int MAX_REPEAT = 648;

    private static final String[] FLAG_KEYS = {
            "gui.gtlmodular.whale_terminal.mirror",
            "gui.gtlmodular.whale_terminal.replace",
            "gui.gtlmodular.whale_terminal.absolute_replace",
            "gui.gtlmodular.whale_terminal.ae_mode",
            "gui.gtlmodular.whale_terminal.order_mode",
            "gui.gtlmodular.whale_terminal.no_chamber",
            "gui.gtlmodular.whale_terminal.dismantle",
            "gui.gtlmodular.whale_terminal.module_check",
    };

    private static final String[] FLAG_DESC_KEYS = {
            "gui.gtlmodular.whale_terminal.mirror.desc",
            "gui.gtlmodular.whale_terminal.replace.desc",
            "gui.gtlmodular.whale_terminal.absolute_replace.desc",
            "gui.gtlmodular.whale_terminal.ae_mode.desc",
            "gui.gtlmodular.whale_terminal.order_mode.desc",
            "gui.gtlmodular.whale_terminal.no_chamber.desc",
            "gui.gtlmodular.whale_terminal.dismantle.desc",
            "gui.gtlmodular.whale_terminal.module_check.desc",
    };

    private static final boolean[] CHAMBER_REQUIRED = {true, true, true, true, false, false, true, false};

    private static String version;

    // ── 主题：亮色 = 旧终端纸底，暗色 = 同构深色；两套都保持高对比
    private enum Theme {
        LIGHT("亮色",
                0xFFE7E5E1, 0xFFF6F5F2, 0xFFE2E0DC,
                0xFF111214, 0xFF6F6C66, 0xFF9B9790, 0x3D111214,
                0xFFB9E432, 0xFFFF7B00, 0xFFB81C1C, 0xFF3A5BC2,
                0xFFFFFFFF, 0xFFE2E0DC),
        DARK("暗色",
                0xFF141517, 0xFF1E2022, 0xFF26282B,
                0xFFF2F0EB, 0xFFA6A29A, 0xFF6E6A63, 0x40F2F0EB,
                0xFFB9E432, 0xFFFF9A3C, 0xFFFF6B6B, 0xFF7C9BFF,
                0xFF101112, 0xFF2A2C2F);

        final String label;
        final int bg;
        final int panel;
        final int head;
        final int text;
        final int dim;
        final int faint;
        final int line;
        final int accent;
        final int warn;
        final int danger;
        final int info;
        final int field;
        final int btn;

        Theme(String label, int bg, int panel, int head, int text, int dim, int faint, int line,
              int accent, int warn, int danger, int info, int field, int btn) {
            this.label = label;
            this.bg = bg;
            this.panel = panel;
            this.head = head;
            this.text = text;
            this.dim = dim;
            this.faint = faint;
            this.line = line;
            this.accent = accent;
            this.warn = warn;
            this.danger = danger;
            this.info = info;
            this.field = field;
            this.btn = btn;
        }

        Theme next() {
            return this == LIGHT ? DARK : LIGHT;
        }
    }

    private static Theme theme = Theme.LIGHT;

    private final InteractionHand hand;
    private final boolean preview;
    private final @Nullable ShanhaiTerminalReport chatReport;

    // ── 视口
    private float scale = 1f;
    private int originX;
    private int originY;

    // ── 控件树
    private WidgetGroup root;
    private WidgetGroup mainPage;
    private DraggableScrollableWidgetGroup mainScroll;
    private WidgetGroup replaceDialog;
    private WidgetGroup replaceGridHolder;
    private DraggableScrollableWidgetGroup replaceScroll;
    private WidgetGroup upgradeDialog;
    private WidgetGroup upgradeBody;
    private WidgetGroup reportGroup;
    private DraggableScrollableWidgetGroup reportList;
    private ButtonWidget upgradeEntry;
    private ButtonWidget reportButton;
    private ButtonWidget[] familyButtons;
    private EditBox layerBox;
    private boolean syncingLayer;

    // ── 终端配置（客户端镜像）
    private final int[] flags = new int[8];
    private int layer = 1;
    private int familyIndex = 3;
    private int tierDisplayIndex = 8;
    private String machineName = "待扫描目标";
    private String boundAeText = "";
    private String playerName = "";
    private boolean hasBoundEco;
    private BlockPos upgradePos;
    private UpgradeState upgradeState;
    private String upgradeSig = "";

    // ── 扫描摘要
    private int conflictCount;
    private int missingCount;
    private int placeCount;
    private long scanMs;
    private final int[] chamberRequired = new int[8];
    private final boolean[] chamberOn = new boolean[8];
    private int chamberNeeded;

    // ── 完整报告
    private final List<ReportGroup> reportGroups = new ArrayList<>();
    private final List<String> reportCategories = new ArrayList<>();
    private final Set<Integer> reportExpanded = new HashSet<>();
    private int reportFilter = -1;
    private String reportTitle = "";
    private String reportCounts = "";
    private String reportTarget = "";
    private String reportSummary = "";
    private int reportOmitted;
    private String reportNotice = "";
    private long reportNoticeUntil;

    private record UpgradeState(BlockPos pos, int activeTier, int unlockedTier,
                                int minTier, int maxTier, boolean nextFree,
                                List<TierCost> costs, long[] paid) {
        boolean maxed() {
            return unlockedTier >= maxTier;
        }

        boolean pendingBuild() {
            return unlockedTier > activeTier;
        }
    }

    private static final class ClickShield extends Widget {
        ClickShield(int x, int y, int w, int h) {
            super(x, y, w, h);
        }

        @Override
        public boolean mouseClicked(double mouseX, double mouseY, int button) {
            return isMouseOverElement(mouseX, mouseY);
        }
    }

    private static final class ReportGroup {
        final int index;
        final String category;
        final String name;
        final int color;
        final ItemStack icon;
        final String detail;
        final List<BlockPos> coords = new ArrayList<>();

        ReportGroup(int index, String category, String name, int color, ItemStack icon, String detail) {
            this.index = index;
            this.category = category;
            this.name = name;
            this.color = color;
            this.icon = icon;
            this.detail = detail;
        }
    }

    public TerminalV3Screen(InteractionHand hand, boolean preview) {
        this(hand, preview, null);
    }

    /** 聊天报告链接专用入口：直接在完整报告页打开。 */
    public TerminalV3Screen(@Nullable ShanhaiTerminalReport report) {
        this(null, false, report);
    }

    private TerminalV3Screen(InteractionHand hand, boolean preview, @Nullable ShanhaiTerminalReport report) {
        super(Component.literal("哦鲸鲸终端"));
        this.hand = hand;
        this.preview = preview;
        this.chatReport = report;
        for (int i = 0; i < flags.length; i++) {
            flags[i] = Integer.parseInt(TerminalV3Theme.SW[i][2]);
        }
        for (int i = 0; i < chamberOn.length; i++) {
            chamberOn[i] = "1".equals(TerminalV3Theme.CH[i][4]);
        }
    }

    // ────────────────────────────── 生命周期

    @Override
    protected void init() {
        super.init();
        scale = Math.min(1f, Math.min((width - 8f) / W, (height - 8f) / H));
        originX = Math.round((width - W * scale) * 0.5f);
        originY = Math.round((height - H * scale) * 0.5f);
        loadState();
        if (chatReport != null) {
            buildReportModel(chatReport);
        }
        buildUi();
    }

    @Override
    public void tick() {
        super.tick();
        refreshUpgradeState();
        syncLayerBox();
    }

    private void loadState() {
        layer = 1;
        familyIndex = TerminalV3Theme.DEFAULT_FAMILY;
        tierDisplayIndex = TerminalV3Theme.DEFAULT_TIER;
        machineName = preview ? "预览目标" : "待扫描目标";
        boundAeText = "";
        hasBoundEco = false;
        playerName = Minecraft.getInstance().player == null
                ? "guest" : Minecraft.getInstance().player.getGameProfile().getName();

        if (preview || hand == null) {
            return;
        }
        ItemStack stack = heldStack();
        if (stack.isEmpty()) return;

        layer = Math.max(1, Math.min(MAX_REPEAT, ShanhaiUltimateTerminalConfig.getRepeatCount(stack)));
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
        for (int i = 0; i < TerminalV3Theme.FAM_KEYS.length; i++) {
            if (!TerminalV3Theme.FAM_KEYS[i].equals(family)) continue;
            familyIndex = i;
            tierDisplayIndex = clampDisplay(i, raw);
            break;
        }

        var ae = ShanhaiUltimateTerminalConfig.getBoundAe(stack);
        if (ae != null) boundAeText = ae.dimension().location() + " " + ae.pos().toShortString();
        hasBoundEco = ShanhaiUltimateTerminalConfig.getBoundEco(stack) != null;

        upgradePos = null;
        var ctrl = ShanhaiUltimateTerminalConfig.getBoundController(stack);
        ShanhaiTerminalReport report = ShanhaiTerminalReportClient.latestScan();
        if (ctrl != null && Minecraft.getInstance().level != null && report != null
                && report.type() == ShanhaiTerminalReport.Type.SCAN
                && ctrl.pos().equals(report.target())) {
            upgradePos = ctrl.pos();
            var machine = com.gregtechceu.gtceu.api.machine.MetaMachine.getMachine(
                    Minecraft.getInstance().level, ctrl.pos());
            if (machine instanceof com.gregtechceu.gtceu.api.machine.multiblock.MultiblockControllerMachine controller) {
                var def = controller.getDefinition();
                if (def != null) {
                    machineName = def.asStack().getHoverName().getString().replaceAll("§.", "");
                }
            }
        }
        applyReport(report);
        refreshUpgradeState();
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
        chamberNeeded = 0;
        for (int i = 0; i < chamberOn.length; i++) {
            ShanhaiChamberClassifier.Type type = ShanhaiChamberClassifier.Type.values()[i];
            String label = Component.translatable(type.translationKey()).getString();
            int color = type.color() & 0xFFFFFF;
            chamberOn[i] = r.categories().stream()
                    .anyMatch(cat -> cat.label().getString().equals(label)
                            || (cat.color() & 0xFFFFFF) == color);
            if (chamberRequired[i] > 0) chamberNeeded++;
        }
        if (chamberNeeded == 0) {
            chamberNeeded = 6;
        }
    }

    private void refreshUpgradeState() {
        upgradeState = upgradePos == null ? null : readUpgrade(upgradePos);
        if (upgradeEntry != null) upgradeEntry.setVisible(upgradeState != null);
        if (upgradeState == null && upgradeDialog != null && upgradeDialog.isVisible()) {
            upgradeDialog.setVisible(false);
        }
        if (upgradeDialog != null && upgradeDialog.isVisible()) {
            String sig = upgradeSignature();
            if (!sig.equals(upgradeSig)) {
                upgradeSig = sig;
                buildUpgradeBody();
            }
        }
    }

    private UpgradeState readUpgrade(BlockPos pos) {
        Minecraft mc = Minecraft.getInstance();
        if (pos == null || mc.level == null) return null;
        if (!(com.gregtechceu.gtceu.api.machine.MetaMachine.getMachine(mc.level, pos)
                instanceof IStructureTierMachine machine)) return null;
        StructureTierTrait trait = machine.getStructureTierTrait();
        if (trait == null) return null;
        List<TierCost> costs = trait.nextCosts();
        long[] paid = new long[costs.size()];
        for (int i = 0; i < costs.size(); i++) paid[i] = trait.paid(i);
        return new UpgradeState(pos, trait.getStructureTier(), trait.getUnlockedTier(),
                trait.getMinTier(), trait.getMaxTier(), trait.isNextFree(), costs, paid);
    }

    private String upgradeSignature() {
        if (upgradeState == null) return "";
        StringBuilder sb = new StringBuilder()
                .append(upgradeState.pos().hashCode()).append('/')
                .append(upgradeState.activeTier()).append('/')
                .append(upgradeState.unlockedTier()).append('/')
                .append(upgradeState.nextFree());
        for (long p : upgradeState.paid()) sb.append('/').append(p);
        return sb.toString();
    }

    // ────────────────────────────── 控件树

    private void buildUi() {
        root = new WidgetGroup(0, 0, W, H);
        root.setClientSideWidget();
        layerBox = null;

        if (chatReport == null) {
            buildMainPage();
        } else {
            buildReportPage(true);
        }
        buildReplaceDialog();
        buildUpgradeDialog();
        if (chatReport == null) {
            buildReportPage(false);
        }
        if (replaceDialog != null) replaceDialog.setVisible(false);
        if (upgradeDialog != null) upgradeDialog.setVisible(false);
    }

    private void buildMainPage() {
        mainPage = new WidgetGroup(0, 0, W, H);
        root.addWidget(mainPage);
        mainPage.addWidget(fill(0, 0, W, H, theme.bg));
        mainPage.addWidget(fill(0, 0, W, 2, theme.accent));

        // ── 标题条：独占一行
        mainPage.addWidget(fill(0, 2, W, 24, theme.head));
        mainPage.addWidget(fill(0, 25, W, 1, theme.line));
        mainPage.addWidget(fill(8, 8, 3, 10, theme.accent));
        mainPage.addWidget(text(15, 7, Component.translatable("gui.gtlmodular.whale_terminal.title").getString(),
                theme.text));
        mainPage.addWidget(button(W - 74, 6, 36, 13, theme.label, this::switchTheme));
        mainPage.addWidget(button(W - 34, 6, 20, 13, "×", this::onClose));

        // ── 副标题独立一行，不再压住标题与目标信息
        mainPage.addWidget(text(8, 30, () -> fit("GTL MODULAR // 建造与部署终端", W - 16), theme.faint));
        mainPage.addWidget(fill(8, 42, W - 16, 1, theme.line));

        // ── 主内容：单栏纵向滚动
        mainScroll = new DraggableScrollableWidgetGroup(4, 46, W - 8, 194);
        mainScroll.setDraggable(false).setScrollable(true).setYScrollBarWidth(4)
                .setYBarStyle(new ColorRectTexture(theme.line), new ColorRectTexture(theme.accent));
        mainPage.addWidget(mainScroll);

        int cw = W - 8;       // 滚动区宽度
        int right = W - 22;   // 右侧对齐基准（给滚动条留出空间）

        // 目标信息
        mainScroll.addWidget(text(6, 0, "目标机器", theme.dim));
        mainScroll.addWidget(text(58, 0, () -> fit(machineName, right - 58), theme.text));
        mainScroll.addWidget(text(6, 12, "绑定 AE", theme.dim));
        mainScroll.addWidget(text(58, 12, () -> fit(boundAeText.isEmpty() ? "未绑定" : boundAeText, right - 58),
                boundAeText.isEmpty() ? theme.faint : theme.info));
        mainScroll.addWidget(text(6, 24, "操作员", theme.dim));
        mainScroll.addWidget(text(58, 24, () -> fit(playerName, right - 58), theme.dim));
        mainScroll.addWidget(text(6, 36, "版本", theme.dim));
        mainScroll.addWidget(text(58, 36, () -> fit("v" + modVersion() + " · 接口"
                + (hasBoundEco ? "已绑定" : "未绑定"), right - 58), hasBoundEco ? theme.accent : theme.faint));
        mainScroll.addWidget(fill(6, 49, cw - 12, 1, theme.line));

        // 控制开关
        section(mainScroll, 6, 55, cw - 12, "控制开关 / SWITCHES");
        for (int i = 0; i < 8; i++) {
            final int fi = i;
            int y = 70 + i * 16;
            mainScroll.addWidget(text(6, y + 3, TerminalV3Theme.SW_IDX[i], theme.faint));
            mainScroll.addWidget(text(20, y + 2,
                    () -> fit(Component.translatable(FLAG_KEYS[fi]).getString(), right - 70), theme.text));
            mainScroll.addWidget(flagSwitch(i, right - 46, y, 46, 12));
        }
        mainScroll.addWidget(fill(6, 200, cw - 12, 1, theme.line));

        // 成型舱室
        section(mainScroll, 6, 206, cw - 12, "成型舱室 / CHAMBERS");
        mainScroll.addWidget(text(right - 48, 206, () -> chamberNeeded + " 必需", theme.warn));
        for (int i = 0; i < 8; i++) {
            final int idx = i;
            int y = 220 + i * 16;
            ShanhaiChamberClassifier.Type type = ShanhaiChamberClassifier.Type.values()[i];
            mainScroll.addWidget(fill(6, y + 4, 6, 6, 0xFF000000 | (type.color() & 0xFFFFFF)));
            mainScroll.addWidget(text(16, y + 2,
                    () -> fit(Component.translatable(type.translationKey()).getString(), 112), theme.text));
            mainScroll.addWidget(text(134, y + 2, CHAMBER_REQUIRED[i] ? "必需" : "可选",
                    CHAMBER_REQUIRED[i] ? theme.dim : theme.faint));
            mainScroll.addWidget(text(172, y + 2, () -> chamberRequired[idx] > 0 ? "×" + chamberRequired[idx] : "—",
                    theme.faint));
            mainScroll.addWidget(text(right - 44, y + 2, () -> chamberStateText(idx), chamberStateColor(idx)));
        }
        mainScroll.addWidget(fill(6, 350, cw - 12, 1, theme.line));

        // 扫描报告
        section(mainScroll, 6, 356, cw - 12, "扫描报告 / SCAN");
        mainScroll.addWidget(text(6, 372, () -> "可放置  " + placeCount,
                placeCount > 0 ? theme.accent : theme.warn));
        String[] scanNames = {"冲突", "缺失", "耗时", "层数"};
        for (int i = 0; i < 4; i++) {
            final int idx = i;
            int y = 386 + i * 15;
            mainScroll.addWidget(text(6, y + 1, scanNames[i], theme.dim));
            mainScroll.addWidget(new ProgressWidget(() -> scanRatio(idx), 40, y + 3, 118, 5)
                    .setProgressTexture(new ColorRectTexture(theme.line), new ColorRectTexture(scanColor(idx))));
            mainScroll.addWidget(text(166, y + 1, () -> scanValueText(idx), theme.text));
        }
        mainScroll.addWidget(text(6, 450, "数据来自最近一次扫描", theme.faint));
        mainScroll.addWidget(text(6, 462, "报告可筛选 / 复制 / 高亮", theme.faint));
        mainScroll.computeMax();

        // ── 固定底栏：层数与入口按钮（不随滚动，输入框坐标稳定）
        mainPage.addWidget(fill(0, 240, W, 1, theme.line));
        mainPage.addWidget(text(8, 247, "结构层数", theme.dim));
        mainPage.addWidget(box(60, 243, 46, 16, theme.field, theme.line));
        if (Minecraft.getInstance().player != null) {
            layerBox = new EditBox(font, 64, 245, 38, 12, Component.empty());
            layerBox.setBordered(false);
            layerBox.setMaxLength(3);
            layerBox.setFilter(s -> s.matches("\\d{0,3}"));
            layerBox.setValue(String.valueOf(layer));
            layerBox.setResponder(this::onLayerTyped);
            layerBox.setTextColor(theme.text);
            layerBox.setCanLoseFocus(true);
        }
        mainPage.addWidget(button(108, 243, 16, 16, "−", () -> setLayer(layer - 1)));
        mainPage.addWidget(button(126, 243, 16, 16, "+", () -> setLayer(layer + 1)));
        mainPage.addWidget(text(148, 247, "1 ~ " + MAX_REPEAT, theme.faint));

        mainPage.addWidget(button(8, 264, 120, 16, () -> fit(replaceEntryLabel(), 114), this::openReplace));
        mainPage.addWidget(button(134, 264, 120, 16, "核心预览", this::openPreview));
        upgradeEntry = button(8, 284, W - 16, 16, () -> fit(upgradeEntryLabel(), W - 26), this::openUpgrade);
        upgradeEntry.setVisible(upgradeState != null);
        mainPage.addWidget(upgradeEntry);
        reportButton = button(8, 304, W - 16, 16, "完整报告 ▸", this::openReportFromLatest);
        mainPage.addWidget(reportButton);

        mainPage.addWidget(text(8, 327, "左键扫描 · 潜行右击施工", theme.faint));
        mainPage.addWidget(text(8, 339, "聊天报告链接可点开", theme.faint));
    }

    private SwitchWidget flagSwitch(int index, int x, int y, int w, int h) {
        SwitchWidget sw = new SwitchWidget(x, y, w, h, (clickData, pressed) -> {
            flags[index] = pressed ? 1 : 0;
            sendFlag(index);
        });
        sw.setClientSideWidget();
        sw.setSupplier(() -> flags[index] != 0);
        sw.setTexture(
                new GuiTextureGroup(new ColorRectTexture(theme.btn), new ColorBorderTexture(1, theme.line),
                        new TextTexture("关").setColor(theme.dim).setDropShadow(false)),
                new GuiTextureGroup(new ColorRectTexture(theme.accent), new ColorBorderTexture(1, theme.accent),
                        new TextTexture("开").setColor(0xFF111214).setDropShadow(false)));
        sw.setHoverBorderTexture(1, theme.accent);
        sw.setHoverTooltips(Component.translatable(FLAG_DESC_KEYS[index]));
        return sw;
    }

    private String chamberStateText(int i) {
        if (chamberRequired[i] > 0) return chamberOn[i] ? "已放" : "缺失";
        return chamberOn[i] ? "已检测" : "未要求";
    }

    private int chamberStateColor(int i) {
        if (chamberRequired[i] > 0) return chamberOn[i] ? theme.accent : theme.danger;
        return chamberOn[i] ? theme.dim : theme.faint;
    }

    private String scanValueText(int i) {
        return switch (i) {
            case 0 -> String.valueOf(conflictCount);
            case 1 -> String.valueOf(missingCount);
            case 2 -> scanMs + " ms";
            default -> String.valueOf(layer);
        };
    }

    private int scanColor(int i) {
        return switch (i) {
            case 0 -> theme.danger;
            case 1 -> theme.warn;
            case 2 -> theme.info;
            default -> theme.accent;
        };
    }

    private double scanRatio(int index) {
        double total = Math.max(1d, conflictCount + missingCount + placeCount);
        return switch (index) {
            case 0 -> Math.min(1d, conflictCount / total);
            case 1 -> Math.min(1d, missingCount / total);
            case 2 -> Math.min(1d, scanMs / 1000d);
            default -> Math.min(1d, layer / (double) MAX_REPEAT);
        };
    }

    // ────────────────────────────── 替换部件面板

    private String replaceEntryLabel() {
        String key = TerminalV3Theme.FAM_KEYS[familyIndex];
        List<String> names = TerminalTierPanel.names(key);
        String tier = tierDisplayIndex >= 0 && tierDisplayIndex < names.size()
                ? names.get(tierDisplayIndex) : "?";
        return "替换 " + fit(tier, 50);
    }

    private void buildReplaceDialog() {
        replaceDialog = new WidgetGroup(0, 0, W, H);
        replaceDialog.setVisible(false);
        root.addWidget(replaceDialog);
        replaceDialog.addWidget(fill(0, 0, W, H, 0xCC000000));
        // 遮罩必须最先加：组内点击反向遍历，后加的可交互控件优先命中
        replaceDialog.addWidget(new ClickShield(8, 8, W - 16, H - 16));

        // 不透明底板 + 边框，下层内容不透出；四周留出遮罩，点外面收起
        panel(replaceDialog, 8, 8, W - 16, H - 16);
        replaceDialog.addWidget(fill(10, 10, W - 20, 16, theme.head));
        replaceDialog.addWidget(text(14, 13, "REPLACE // 替换部件", theme.text));
        replaceDialog.addWidget(button(W - 60, 11, 48, 14, "× 收起", this::closeReplace));

        familyButtons = new ButtonWidget[TerminalV3Theme.FAM_KEYS.length];
        for (int i = 0; i < TerminalV3Theme.FAM_KEYS.length; i++) {
            final int fam = i;
            ButtonWidget b = button(12 + i * 60, 30, 58, 16, TerminalV3Theme.FAM_CN[i], () -> selectFamily(fam));
            familyButtons[i] = b;
            replaceDialog.addWidget(b);
        }
        replaceGridHolder = new WidgetGroup(0, 0, W, H);
        replaceDialog.addWidget(replaceGridHolder);
        refreshFamilyButtons();
        buildReplaceGrid();
    }

    private void selectFamily(int fam) {
        familyIndex = fam;
        tierDisplayIndex = Math.min(tierDisplayIndex, Math.max(0, TerminalTierPanel.count(TerminalV3Theme.FAM_KEYS[fam]) - 1));
        refreshFamilyButtons();
        buildReplaceGrid();
    }

    private void refreshFamilyButtons() {
        if (familyButtons == null) return;
        for (int i = 0; i < familyButtons.length; i++) {
            boolean sel = i == familyIndex;
            ButtonWidget b = familyButtons[i];
            b.setButtonTexture(new GuiTextureGroup(
                    new ColorRectTexture(sel ? theme.accent : theme.btn),
                    new ColorBorderTexture(1, sel ? theme.accent : theme.line),
                    new TextTexture(TerminalV3Theme.FAM_CN[i]).setColor(sel ? 0xFF111214 : theme.text)
                            .setDropShadow(false)));
        }
    }

    private void buildReplaceGrid() {
        if (replaceDialog == null) return;
        replaceGridHolder.clearAllWidgets();
        replaceGridHolder.addWidget(box(10, 52, W - 20, H - 60, theme.panel, theme.line));
        DraggableScrollableWidgetGroup scroll = new DraggableScrollableWidgetGroup(12, 54, W - 24, H - 64);
        scroll.setDraggable(false).setScrollable(true).setYScrollBarWidth(4)
                .setYBarStyle(new ColorRectTexture(theme.line), new ColorRectTexture(theme.accent));
        replaceScroll = scroll;
        replaceGridHolder.addWidget(scroll);

        String key = TerminalV3Theme.FAM_KEYS[familyIndex];
        List<String> names = TerminalTierPanel.names(key);
        int n = TerminalTierPanel.count(key);
        int cols = 3;
        int cw = 74, ch = 18, gapX = 6, gapY = 3;
        for (int i = 0; i < n; i++) {
            final int tier = i;
            int col = i % cols;
            int row = i / cols;
            int x = col * (cw + gapX);
            int y = row * (ch + gapY);
            String label = i < names.size() ? names.get(i) : "?";
            boolean sel = i == tierDisplayIndex;
            ButtonWidget cell = new ButtonWidget(x, y, cw, ch, click -> pickTier(familyIndex, tier));
            cell.setButtonTexture(new GuiTextureGroup(
                    new ColorRectTexture(sel ? theme.accent : theme.btn),
                    new ColorBorderTexture(1, sel ? theme.accent : theme.line)));
            cell.setHoverBorderTexture(1, theme.accent);
            scroll.addWidget(cell);
            scroll.addWidget(text(x + 18, y + 5, fit(label, 52), sel ? 0xFF111214 : theme.text));

            ItemStack icon = TerminalTierPanel.icon(key, TerminalTierPanel.rawIndexForDisplay(key, i));
            if (!icon.isEmpty()) {
                scroll.addWidget(new ImageWidget(x + 2, y + 2, 14, 14, new ItemStackTexture(icon)));
            }
        }
        scroll.computeMax();
    }

    private void pickTier(int fam, int tier) {
        familyIndex = fam;
        tierDisplayIndex = tier;
        if (!preview && hand != null) {
            String key = TerminalV3Theme.FAM_KEYS[fam];
            int raw = TerminalTierPanel.rawIndexForDisplay(key, tier);
            GTLModularNetwork.CHANNEL.sendToServer(
                    new UltimateTerminalConfigPacket(hand, Field.REPLACEMENT, raw, key));
        }
        closeReplace();
    }

    private void openReplace() {
        blurLayerBox();
        replaceDialog.setVisible(true);
        buildReplaceGrid();
    }

    private void closeReplace() {
        if (replaceDialog != null) replaceDialog.setVisible(false);
    }

    // ────────────────────────────── 结构升级面板

    private void buildUpgradeDialog() {
        upgradeDialog = new WidgetGroup(0, 0, W, H);
        upgradeDialog.setVisible(false);
        root.addWidget(upgradeDialog);
        upgradeDialog.addWidget(fill(0, 0, W, H, 0xCC000000));
        upgradeDialog.addWidget(new ClickShield(8, 8, W - 16, H - 16));

        panel(upgradeDialog, 8, 8, W - 16, H - 16);
        upgradeDialog.addWidget(fill(10, 10, W - 20, 16, theme.head));
        upgradeDialog.addWidget(text(14, 13, "UPGRADE // 结构升级", theme.text));
        upgradeDialog.addWidget(button(W - 60, 11, 48, 14, "× 收起", this::closeUpgrade));

        upgradeBody = new WidgetGroup(0, 0, W, H);
        upgradeDialog.addWidget(upgradeBody);
    }

    private void openUpgrade() {
        if (upgradeState == null) return;
        blurLayerBox();
        upgradeDialog.setVisible(true);
        upgradeSig = "__force__";
        buildUpgradeBody();
    }

    private void closeUpgrade() {
        if (upgradeDialog != null) upgradeDialog.setVisible(false);
    }

    private void buildUpgradeBody() {
        if (upgradeBody == null) return;
        upgradeBody.clearAllWidgets();
        UpgradeState st = upgradeState;
        if (st == null) return;

        int px = 14;
        int right = W - 18;
        upgradeBody.addWidget(text(px, 30, () -> fit(machineName, right - px), theme.text));
        upgradeBody.addWidget(text(px, 42, () -> fit(statusText(st), right - px), theme.dim));

        int rows = st.maxTier() - st.minTier() + 1;
        for (int tier = st.minTier(); tier <= st.maxTier(); tier++) {
            int y = 58 + (tier - st.minTier()) * 20;
            final int target = tier;
            upgradeBody.addWidget(text(px, y + 4, "T" + tier + " 结构", theme.text));
            upgradeBody.addWidget(text(px + 56, y + 4, () -> fit(tierStateText(st, target), 100), theme.dim));
            boolean clickable = tierClickable(st, tier);
            ButtonWidget b = button(W - 82, y, 64, 16, tierActionText(st, tier), () -> actTier(target));
            if (!clickable) {
                b.setButtonTexture(new GuiTextureGroup(new ColorRectTexture(theme.btn),
                        new ColorBorderTexture(1, theme.line),
                        new TextTexture(tierActionText(st, tier)).setColor(theme.faint).setDropShadow(false)));
            } else if (tier > st.unlockedTier()) {
                b.setButtonTexture(new GuiTextureGroup(new ColorRectTexture(theme.accent),
                        new ColorBorderTexture(1, theme.accent),
                        new TextTexture(tierActionText(st, tier)).setColor(0xFF111214).setDropShadow(false)));
            }
            upgradeBody.addWidget(b);
        }

        int ySep = 58 + rows * 20 + 4;
        upgradeBody.addWidget(fill(px, ySep, right - px, 1, theme.line));
        upgradeBody.addWidget(text(px, ySep + 6, "提交材料", theme.dim));

        if (st.maxed()) {
            upgradeBody.addWidget(text(px, ySep + 24, "结构已满级 · 无需操作", theme.accent));
        } else if (st.nextFree() || st.costs().isEmpty()) {
            upgradeBody.addWidget(text(px, ySep + 24, "直接升级 · 不需要提交材料", theme.accent));
        } else {
            for (int i = 0; i < st.costs().size() && i < 4; i++) {
                TierCost cost = st.costs().get(i);
                int y = ySep + 24 + i * 20;
                ItemStack icon = cost.displayStack();
                if (!icon.isEmpty()) {
                    upgradeBody.addWidget(new ImageWidget(px, y, 16, 16, new ItemStackTexture(icon)));
                }
                long need = cost.getAmount();
                long paid = i < st.paid().length ? st.paid()[i] : 0L;
                String name = costName(cost);
                upgradeBody.addWidget(text(px + 20, y + 4, () -> fit(name, 118),
                        cost.isResolvable() ? theme.text : theme.danger));
                upgradeBody.addWidget(text(W - 94, y + 4, paid + " / " + need,
                        paid >= need ? theme.accent : theme.text));
            }
        }

        String foot = st.maxed() ? "结构已满级"
                : st.pendingBuild() ? "已解锁 · 请搭齐二级结构"
                : "点击升级 / 选回按钮切换结构等级";
        upgradeBody.addWidget(text(px, 334, () -> fit(foot, right - px),
                st.pendingBuild() ? theme.warn : theme.faint));
    }

    private static String statusText(UpgradeState st) {
        return "当前 T" + st.activeTier() + " · 已解锁 T" + st.unlockedTier() + " / 上限 T" + st.maxTier();
    }

    private static boolean tierClickable(UpgradeState st, int tier) {
        return st != null && tier != st.activeTier() && tier <= st.unlockedTier() + 1
                && tier >= st.minTier() && tier <= st.maxTier();
    }

    private static String tierStateText(UpgradeState st, int tier) {
        if (tier == st.activeTier()) return "当前生效";
        if (tier <= st.unlockedTier()) return "已解锁 · 可选回";
        if (tier == st.unlockedTier() + 1) return "未解锁 · 可升级";
        return "锁定";
    }

    private static String tierActionText(UpgradeState st, int tier) {
        if (tier == st.activeTier()) return "当前";
        if (tier <= st.unlockedTier()) return "选回 T" + tier;
        if (tier == st.unlockedTier() + 1) return "升级 T" + tier;
        return "锁定";
    }

    private void actTier(int targetTier) {
        UpgradeState st = upgradeState;
        if (st == null || !tierClickable(st, targetTier)) return;
        StructureUpgradeActionPacket.Action action = targetTier > st.unlockedTier()
                ? StructureUpgradeActionPacket.Action.UPGRADE
                : StructureUpgradeActionPacket.Action.DOWNGRADE;
        GTLModularNetwork.CHANNEL.sendToServer(new StructureUpgradeActionPacket(st.pos(), action));
    }

    private String upgradeEntryLabel() {
        UpgradeState st = upgradeState;
        if (st == null) return "结构升级";
        return st.maxed() ? "结构升级 MAX" : "结构升级 T" + st.unlockedTier();
    }

    private static String costName(TierCost cost) {
        ItemStack icon = cost.displayStack();
        return icon.isEmpty() ? cost.getItemId() : icon.getHoverName().getString();
    }

    // ────────────────────────────── 完整报告页

    private void buildReportPage(boolean standalone) {
        reportGroup = new WidgetGroup(0, 0, W, H);
        reportGroup.setVisible(standalone);
        root.addWidget(reportGroup);

        reportGroup.addWidget(fill(0, 0, W, H, 0xCC000000));
        panel(reportGroup, 8, 8, W - 16, H - 16);
        reportGroup.addWidget(fill(10, 10, W - 20, 16, theme.head));
        reportGroup.addWidget(new ClickShield(8, 8, W - 16, H - 16));

        reportGroup.addWidget(text(14, 13, "REPORT // 完整报告", theme.text));
        reportGroup.addWidget(button(W - 104, 11, 40, 14, theme.label, this::switchTheme));
        reportGroup.addWidget(button(W - 60, 11, 48, 14, "× 关闭", this::closeReport));

        reportGroup.addWidget(text(12, 28, () -> fit(reportTitle, W - 24), theme.dim));
        reportGroup.addWidget(text(12, 40, () -> fit(reportCounts, W - 24), theme.dim));
        reportGroup.addWidget(text(12, 51, () -> fit(reportTarget, W - 24), theme.info));
        reportGroup.addWidget(text(12, 62, () -> fit(reportSummary, W - 24), theme.faint));

        reportList = new DraggableScrollableWidgetGroup(10, 74, W - 20, 200);
        reportList.setDraggable(false).setScrollable(true).setYScrollBarWidth(4)
                .setYBarStyle(new ColorRectTexture(theme.line), new ColorRectTexture(theme.accent));
        reportList.setBackground(new ColorRectTexture(theme.panel));
        reportGroup.addWidget(reportList);

        reportGroup.addWidget(text(12, 278, () -> fit(noticeText(), W - 24), theme.warn));

        int by = 292;
        reportGroup.addWidget(button(10, by, 60, 18, "复制全部", this::copyReport));
        reportGroup.addWidget(button(74, by, 64, 18, "高亮显示", this::showReportBoxes));
        reportGroup.addWidget(button(142, by, W - 152, 18,
                () -> fit(filterText(), W - 158), this::cycleReportFilter));
        reportGroup.addWidget(button(10, by + 20, 60, 18, "关闭", this::closeReport));

        buildReportRows();
    }

    private void openReportFromLatest() {
        ShanhaiTerminalReport report = ShanhaiTerminalReportClient.latestScan();
        if (report == null) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player != null) {
                mc.player.displayClientMessage(Component.literal("尚未扫描 · 无报告可显示"), true);
            }
            return;
        }
        blurLayerBox();
        buildReportModel(report);
        reportGroup.setVisible(true);
        buildReportRows();
    }

    private void closeReport() {
        if (chatReport != null) {
            onClose();
            return;
        }
        if (reportGroup != null) reportGroup.setVisible(false);
    }

    private void buildReportModel(ShanhaiTerminalReport r) {
        reportGroups.clear();
        reportCategories.clear();
        reportExpanded.clear();
        LinkedHashMap<Long, ReportGroup> grouped = new LinkedHashMap<>();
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
                String name = fit(stripColorCodes(names.get(ni).getString()), 280);
                ItemStack icon = ItemStack.EMPTY;
                if (ni < icons.size() && !icons.get(ni).isEmpty()) icon = new ItemStack(icons.get(ni).get(0));
                String detail = ni < details.size()
                        ? fit(stripColorCodes(details.get(ni).getString()), 330) : "";
                group = new ReportGroup(reportGroups.size(), category, name,
                        cats.get(ci).color() & 0xFFFFFF, icon, detail);
                grouped.put(key, group);
                reportGroups.add(group);
                if (!reportCategories.contains(category)) reportCategories.add(category);
            }
            group.coords.add(line.pos());
        }
        if (!reportGroups.isEmpty()) reportExpanded.add(reportGroups.get(0).index);
        reportFilter = -1;
        String type = r.type().name().toLowerCase(Locale.ROOT);
        reportTitle = Component.translatable("gui.gtlmodular.whale_terminal.report.title_" + type).getString();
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
        reportSummary = fit(stripColorCodes(r.summary().getString()), 356);
        reportOmitted = r.omitted();
        if (reportList != null) reportList.setScrollYOffset(0);
    }

    private void buildReportRows() {
        if (reportList == null) return;
        int keepScroll = reportList.getScrollYOffset();
        reportList.clearAllWidgets();
        List<ReportGroup> visible = visibleGroups();
        int rowW = reportList.getSize().width - 10;
        int y = 0;
        for (ReportGroup group : visible) {
            final int index = group.index;
            boolean open = reportExpanded.contains(index);
            String label = (open ? "− " : "+ ") + group.category + " · " + group.name + " ×" + group.coords.size();
            ButtonWidget row = new ButtonWidget(0, y, rowW, 18, click -> {
                if (!reportExpanded.remove(index)) reportExpanded.add(index);
                buildReportRows();
            });
            row.setButtonTexture(new GuiTextureGroup(new ColorRectTexture(theme.btn),
                    new ColorBorderTexture(1, theme.line)));
            row.setHoverBorderTexture(1, theme.accent);
            reportList.addWidget(row);
            reportList.addWidget(fill(0, y + 1, 2, 16, 0xFF000000 | group.color));
            reportList.addWidget(text(24, y + 5, fit(label, rowW - 34), theme.text));
            if (!group.icon.isEmpty()) {
                reportList.addWidget(new ImageWidget(6, y + 1, 16, 16, new ItemStackTexture(group.icon)));
            }
            y += 20;
            if (open) {
                if (!group.detail.isEmpty()) {
                    reportList.addWidget(text(24, y + 2, fit(group.detail, rowW - 40), theme.dim));
                    y += 12;
                }
                int shown = Math.min(group.coords.size(), 64);
                for (int i = 0; i < shown; i++) {
                    reportList.addWidget(text(32, y + 2, fmtPos(group.coords.get(i)), theme.faint));
                    y += 12;
                }
                if (group.coords.size() > shown) {
                    reportList.addWidget(text(32, y + 2,
                            "… 另有 " + (group.coords.size() - shown) + " 个坐标", theme.faint));
                    y += 12;
                }
            }
            y += 2;
        }
        if (visible.isEmpty()) {
            reportList.addWidget(text(10, 6,
                    Component.translatable("gui.gtlmodular.whale_terminal.report.empty").getString(), theme.faint));
        }
        if (reportOmitted > 0) {
            reportList.addWidget(text(10, y + 4,
                    Component.translatable("gui.gtlmodular.whale_terminal.report.omitted", reportOmitted).getString(),
                    theme.warn));
        }
        reportList.computeMax();
        reportList.setScrollYOffset(keepScroll);
    }

    private List<ReportGroup> visibleGroups() {
        if (reportFilter < 0 || reportFilter >= reportCategories.size()) return reportGroups;
        List<ReportGroup> out = new ArrayList<>();
        String cat = reportCategories.get(reportFilter);
        for (ReportGroup g : reportGroups) if (cat.equals(g.category)) out.add(g);
        return out;
    }

    private void cycleReportFilter() {
        reportFilter = reportCategories.isEmpty() ? -1
                : (reportFilter + 2) % (reportCategories.size() + 1) - 1;
        buildReportRows();
    }

    private String filterText() {
        if (reportFilter < 0 || reportFilter >= reportCategories.size()) {
            int total = 0;
            for (ReportGroup g : reportGroups) total += g.coords.size();
            return Component.translatable("gui.gtlmodular.whale_terminal.report.filter_all", total).getString();
        }
        String cat = reportCategories.get(reportFilter);
        int count = 0;
        for (ReportGroup g : reportGroups) if (cat.equals(g.category)) count += g.coords.size();
        return Component.translatable("gui.gtlmodular.whale_terminal.report.filter", cat, count).getString();
    }

    private void copyReport() {
        StringBuilder sb = new StringBuilder();
        int count = 0;
        for (ReportGroup group : visibleGroups()) {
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
        List<ShanhaiStructureHighlightPacket.Marker> markers = new ArrayList<>();
        for (ReportGroup group : visibleGroups()) {
            for (BlockPos pos : group.coords) {
                if (markers.size() >= 4096) break;
                if (pos.equals(BlockPos.ZERO)) continue;
                markers.add(new ShanhaiStructureHighlightPacket.Marker(pos, group.color));
            }
        }
        if (markers.isEmpty()) {
            setReportNotice(Component.translatable(
                    "gui.gtlmodular.whale_terminal.report.boxes_none").getString());
            return;
        }
        ShanhaiStructureHighlightClient.highlightAsync(
                mc.level.dimension(), System.currentTimeMillis() + 30_000L, markers);
        setReportNotice(Component.translatable(
                "gui.gtlmodular.whale_terminal.report.boxes_shown", markers.size(), 30).getString());
    }

    private void setReportNotice(String text) {
        reportNotice = text;
        reportNoticeUntil = System.currentTimeMillis() + 2500L;
    }

    private String noticeText() {
        return System.currentTimeMillis() < reportNoticeUntil ? reportNotice : "";
    }

    // ────────────────────────────── 预览 / 子系统

    private void openPreview() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || hand == null) return;
        var held = mc.player.getItemInHand(hand);
        var bound = ShanhaiUltimateTerminalConfig.getBoundController(held);
        if (bound != null && bound.dimension().equals(mc.level.dimension())) {
            var machine = com.gregtechceu.gtceu.api.machine.MetaMachine.getMachine(mc.level, bound.pos());
            if (machine instanceof com.gregtechceu.gtceu.api.machine.multiblock.MultiblockControllerMachine controller
                    && TerminalPreviewOpener.open(controller.getDefinition())) {
                return;
            }
        }
        if (mc.player != null) {
            mc.player.displayClientMessage(Component.literal("该多方块无法打开核心预览"), true);
        }
    }

    // ────────────────────────────── 配置回写（沿用原协议）

    private void sendFlag(int index) {
        if (preview || hand == null) return;
        Field f = switch (index) {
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
                new UltimateTerminalConfigPacket(hand, f, flags[index], ""));
    }

    private void blurLayerBox() {
        if (layerBox != null) layerBox.setFocused(false);
    }

    private void syncLayerBox() {
        if (layerBox == null || layerBox.isFocused()) return;
        String want = String.valueOf(layer);
        if (!want.equals(layerBox.getValue())) {
            syncingLayer = true;
            layerBox.setValue(want);
            syncingLayer = false;
        }
    }

    private void onLayerTyped(String value) {
        if (syncingLayer || value == null || value.isBlank()) return;
        try {
            int v = Integer.parseInt(value.trim());
            int clamped = Math.max(1, Math.min(MAX_REPEAT, v));
            if (clamped != layer) setLayer(clamped);
            if (clamped != v && layerBox != null) {
                syncingLayer = true;
                layerBox.setValue(String.valueOf(clamped));
                syncingLayer = false;
            }
        } catch (NumberFormatException ignored) {
            // 输入框已限制为 0~3 位数字
        }
    }

    private void setLayer(int v) {
        int c = Math.max(1, Math.min(MAX_REPEAT, v));
        if (c == layer) return;
        layer = c;
        if (layerBox != null) {
            try {
                if (Integer.parseInt(layerBox.getValue()) != c) {
                    syncingLayer = true;
                    layerBox.setValue(String.valueOf(c));
                    syncingLayer = false;
                }
            } catch (NumberFormatException ignored) {
                syncingLayer = true;
                layerBox.setValue(String.valueOf(c));
                syncingLayer = false;
            }
        }
        if (!preview && hand != null) {
            GTLModularNetwork.CHANNEL.sendToServer(
                    new UltimateTerminalConfigPacket(hand, Field.REPEAT, layer, ""));
        }
    }

    private int clampDisplay(int fam, int raw) {
        int n = TerminalTierPanel.count(TerminalV3Theme.FAM_KEYS[fam]);
        if (n <= 0) return 0;
        String wanted = TerminalTierPanel.nameForRaw(TerminalV3Theme.FAM_KEYS[fam], raw);
        List<String> names = TerminalTierPanel.names(TerminalV3Theme.FAM_KEYS[fam]);
        int at = names.indexOf(wanted);
        return at >= 0 ? at : Math.max(0, Math.min(raw, n - 1));
    }

    private void switchTheme() {
        boolean reportOpen = reportGroup != null && reportGroup.isVisible();
        theme = theme.next();
        buildUi();
        if (reportOpen && reportGroup != null) {
            reportGroup.setVisible(true);
            buildReportRows();
        }
    }

    // ────────────────────────────── 渲染与输入

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        if (root == null) return;
        refreshUpgradeState();
        syncLayerBox();
        root.updateScreen();
        double lx = toLocalX(mouseX);
        double ly = toLocalY(mouseY);
        graphics.pose().pushPose();
        graphics.pose().translate(originX, originY, 0);
        graphics.pose().scale(scale, scale, 1f);
        RenderSystem.enableBlend();
        root.drawInBackground(graphics, (int) lx, (int) ly, partialTick);
        root.drawInForeground(graphics, (int) lx, (int) ly, partialTick);
        root.drawOverlay(graphics, (int) lx, (int) ly, partialTick);
        if (layerBox != null && !anyModalOpen()) {
            layerBox.render(graphics, (int) lx, (int) ly, partialTick);
        }
        graphics.pose().popPose();
    }

    private boolean anyModalOpen() {
        return (reportGroup != null && reportGroup.isVisible())
                || (replaceDialog != null && replaceDialog.isVisible())
                || (upgradeDialog != null && upgradeDialog.isVisible());
    }

    private double toLocalX(double mouseX) {
        return (mouseX - originX) / scale;
    }

    private double toLocalY(double mouseY) {
        return (mouseY - originY) / scale;
    }

    private static boolean inRect(double x, double y, int rx, int ry, int rw, int rh) {
        return x >= rx && x < rx + rw && y >= ry && y < ry + rh;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (root == null) return super.mouseClicked(mouseX, mouseY, button);
        double x = toLocalX(mouseX);
        double y = toLocalY(mouseY);

        // 模态层：点面板外收起（聊天链接报告页点外直接关闭）
        if (reportGroup != null && reportGroup.isVisible()
                && !inRect(x, y, 8, 8, W - 16, H - 16)) {
            closeReport();
            return true;
        }
        if (replaceDialog != null && replaceDialog.isVisible()
                && !inRect(x, y, 8, 8, W - 16, H - 16)) {
            closeReplace();
            return true;
        }
        if (upgradeDialog != null && upgradeDialog.isVisible()
                && !inRect(x, y, 8, 8, W - 16, H - 16)) {
            closeUpgrade();
            return true;
        }

        // 层数输入框是原版控件，自己处理聚焦
        if (layerBox != null && !anyModalOpen()) {
            if (inRect(x, y, 60, 243, 46, 16)) {
                layerBox.setFocused(true);
                layerBox.mouseClicked(x, y, button);
                return true;
            }
            layerBox.setFocused(false);
        }

        return root.mouseClicked(x, y, button) || super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (root == null) return super.mouseReleased(mouseX, mouseY, button);
        return root.mouseReleased(toLocalX(mouseX), toLocalY(mouseY), button)
                || super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (root == null) return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
        return root.mouseDragged(toLocalX(mouseX), toLocalY(mouseY), button,
                dragX / scale, dragY / scale) || super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        if (root == null) return super.mouseScrolled(mouseX, mouseY, delta);
        double x = toLocalX(mouseX);
        double y = toLocalY(mouseY);
        if (reportGroup != null && reportGroup.isVisible() && inRect(x, y, 10, 74, W - 20, 200)) {
            scrollList(reportList, delta);
            return true;
        }
        if (replaceDialog != null && replaceDialog.isVisible() && inRect(x, y, 12, 54, W - 24, H - 64)) {
            scrollList(replaceScroll, delta);
            return true;
        }
        if (mainScroll != null && !anyModalOpen() && inRect(x, y, 4, 46, W - 8, 194)) {
            scrollList(mainScroll, delta);
            return true;
        }
        if (inRect(x, y, 60, 243, 46, 16) && !anyModalOpen()) {
            setLayer(layer + (delta > 0 ? 1 : -1));
            return true;
        }
        return root.mouseWheelMove(x, y, delta) || super.mouseScrolled(mouseX, mouseY, delta);
    }

    /** LDLib 滚动组要 ModularUI 焦点才会真正滚动，纯客户端宿主下改为直接改偏移。 */
    private static void scrollList(DraggableScrollableWidgetGroup list, double delta) {
        if (list == null) return;
        int step = delta > 0 ? -13 : 13;
        int max = Math.max(0, list.getWidgetBottomHeight() + list.getScrollYOffset() - list.getSize().height);
        list.setScrollYOffset(Math.max(0, Math.min(max, list.getScrollYOffset() + step)));
    }

    @Override
    public boolean charTyped(char codePoint, int modifiers) {
        if (layerBox != null && layerBox.isFocused() && !anyModalOpen()) {
            return layerBox.charTyped(codePoint, modifiers);
        }
        return root != null && root.charTyped(codePoint, modifiers) || super.charTyped(codePoint, modifiers);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (layerBox != null && layerBox.isFocused() && !anyModalOpen()) {
            if (keyCode == 256) {
                layerBox.setFocused(false);
                return true;
            }
            if (layerBox.keyPressed(keyCode, scanCode, modifiers)) return true;
        }
        if (keyCode == 256) { // Esc
            if (reportGroup != null && reportGroup.isVisible()) {
                closeReport();
                return true;
            }
            if (replaceDialog != null && replaceDialog.isVisible()) {
                closeReplace();
                return true;
            }
            if (upgradeDialog != null && upgradeDialog.isVisible()) {
                closeUpgrade();
                return true;
            }
            onClose();
            return true;
        }
        if (root != null && root.keyPressed(keyCode, scanCode, modifiers)) return true;
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    // ────────────────────────────── 视觉构件（旧终端：平涂、细线、下划线标题、零圆角）

    private void panel(WidgetGroup group, int x, int y, int w, int h) {
        group.addWidget(box(x, y, w, h, theme.panel, theme.line));
        int c = 7;
        int corner = withAlpha(theme.accent, 0.55f);
        group.addWidget(fill(x, y, c, 1, corner));
        group.addWidget(fill(x, y, 1, c, corner));
        group.addWidget(fill(x + w - c, y, c, 1, corner));
        group.addWidget(fill(x + w - 1, y, 1, c, corner));
        group.addWidget(fill(x, y + h - 1, c, 1, corner));
        group.addWidget(fill(x, y + h - c, 1, c, corner));
        group.addWidget(fill(x + w - c, y + h - 1, c, 1, corner));
        group.addWidget(fill(x + w - 1, y + h - c, 1, c, corner));
    }

    private void section(WidgetGroup group, int x, int y, int w, String title) {
        group.addWidget(text(x, y, title, theme.dim));
        group.addWidget(fill(x, y + 11, w, 1, theme.line));
    }

    private LabelWidget text(int x, int y, String value, int color) {
        LabelWidget label = new LabelWidget(x, y, value).setTextColor(color).setDropShadow(false);
        label.setClientSideWidget();
        return label;
    }

    private LabelWidget text(int x, int y, Supplier<String> value, int color) {
        LabelWidget label = new LabelWidget(x, y, value).setTextColor(color).setDropShadow(false);
        label.setClientSideWidget();
        return label;
    }

    private ImageWidget fill(int x, int y, int w, int h, int color) {
        return new ImageWidget(x, y, w, h, new ColorRectTexture(color));
    }

    private ImageWidget box(int x, int y, int w, int h, int fillColor, int borderColor) {
        return new ImageWidget(x, y, w, h,
                new GuiTextureGroup(new ColorRectTexture(fillColor), new ColorBorderTexture(1, borderColor)));
    }

    private ButtonWidget button(int x, int y, int w, int h, String label, Runnable action) {
        ButtonWidget b = new ButtonWidget(x, y, w, h, click -> action.run());
        b.setButtonTexture(new GuiTextureGroup(new ColorRectTexture(theme.btn),
                new ColorBorderTexture(1, theme.line),
                new TextTexture(label).setColor(theme.text).setDropShadow(false)));
        b.setHoverBorderTexture(1, theme.accent);
        return b;
    }

    private ButtonWidget button(int x, int y, int w, int h, Supplier<String> label, Runnable action) {
        ButtonWidget b = new ButtonWidget(x, y, w, h, click -> action.run());
        b.setButtonTexture(new GuiTextureGroup(new ColorRectTexture(theme.btn),
                new ColorBorderTexture(1, theme.line),
                new TextTexture(label).setColor(theme.text).setDropShadow(false)));
        b.setHoverBorderTexture(1, theme.accent);
        return b;
    }

    private static int withAlpha(int color, float alpha) {
        int a = Math.max(0, Math.min(255, Math.round(((color >>> 24) & 0xFF) * alpha)));
        return (a << 24) | (color & 0x00FFFFFF);
    }

    private static String fit(String value, int maxPx) {
        if (value == null) return "";
        Font font = Minecraft.getInstance().font;
        if (font.width(value) <= maxPx) return value;
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < value.length(); i++) {
            char ch = value.charAt(i);
            if (font.width(sb.toString() + ch + "…") > maxPx) break;
            sb.append(ch);
        }
        return sb + "…";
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

    private static int at(int[] values, int index) {
        return index >= 0 && index < values.length ? Math.max(0, values[index]) : 0;
    }

    private static String modVersion() {
        if (version != null) return version;
        String v = "0.3.652";
        try {
            var opt = ModList.get().getModContainerById(GTLModular.MOD_ID);
            if (opt.isPresent()) v = opt.get().getModInfo().getVersion().toString();
        } catch (Throwable ignored) {
            // 读不到就用回退值
        }
        version = v;
        return v;
    }
}
