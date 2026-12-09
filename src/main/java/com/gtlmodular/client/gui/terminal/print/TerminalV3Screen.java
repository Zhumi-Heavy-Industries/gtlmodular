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

    // ────────────────────────────── 设计画布（横屏两栏：控制+替换 / 舱室；右侧空间让给 JEI）
    private static final int W = 320;
    private static final int H = 340;

    /** 主界面固定网格：信息带 / 区块表头 / 行。 */
    private static final int INFO_Y = 46;
    private static final int COL_HDR_Y = 78;
    private static final int ROW_Y = 94;
    private static final int ROW_H = 14;

    /** 替换部件二级面板：四家族横向并排，每列内单列档位格子（窄画布）。 */
    private static final int RPL_X = 10;
    private static final int RPL_TOP = 34;
    private static final int RPL_W = 300;
    private static final int RPL_COLW = 72;
    private static final int RPL_GAP = 4;
    private static final int RPL_HDR_H = 18;
    private static final int RPL_LIST_Y = 56;
    private static final int RPL_LIST_H = 268;

    /** JEI 物品栏默认宽度预留；仅在窗口装得下时启用，避免把终端挤糊。 */
    private static final int JEI_RESERVE = 176;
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
    private WidgetGroup familyHolder;
    private DraggableScrollableWidgetGroup[] familyScrolls;
    private ButtonWidget themeToggle;
    private WidgetGroup replaceDialog;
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

    /**
     * 只画一次、不带阴影的输入框。
     *
     * <p>原版 {@link EditBox#renderWidget} 用 {@code GuiGraphics.drawString(font, text, x, y, color)}
     * 这个 5 参重载，它默认带 1px 投影；在缩放画布下投影会被放大成「数字重影 / 两层错位」。
     * 这里重写渲染，只画一遍且 {@code dropShadow=false}，并自绘一个简单光标。</p>
     */
    private static final class FlatEditBox extends EditBox {
        private final int color;

        FlatEditBox(Font font, int x, int y, int w, int h, Component message, int color) {
            super(font, x, y, w, h, message);
            this.color = color;
        }

        @Override
        public void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
            if (!isVisible()) return;
            Font f = Minecraft.getInstance().font;
            String shown = f.plainSubstrByWidth(getValue(), getWidth());
            graphics.drawString(f, shown, getX(), getY(), color, false);
            if (isFocused() && (System.currentTimeMillis() / 300L) % 2L == 0L) {
                int cx = getX() + f.width(shown);
                graphics.fill(cx, getY() - 1, cx + 1, getY() + 9, color);
            }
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
        // JEI 的配方/物品栏固定在 GUI 右侧展开；只有窗口够宽时才为它留出空间，
        // 否则维持居中全宽布局（JEI 侧栏此时由 JEI 自行决定是否显示）。
        boolean jeiLoaded = net.minecraftforge.fml.ModList.get() != null
                && net.minecraftforge.fml.ModList.get().isLoaded("jei");
        int reserve = jeiLoaded && width >= W + JEI_RESERVE + 8 ? JEI_RESERVE : 0;
        float avail = width - 8f - reserve;
        scale = Math.min(1f, Math.min(avail / W, (height - 8f) / H));
        originX = Math.round((width - reserve - W * scale) * 0.5f);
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
        themeToggle = null;
        familyHolder = null;
        familyScrolls = null;
        familyButtons = null;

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
        themeToggle = button(W - 74, 6, 36, 13, theme.label, this::switchTheme);
        mainPage.addWidget(themeToggle);
        mainPage.addWidget(button(W - 34, 6, 20, 13, "×", this::onClose));

        mainPage.addWidget(text(8, 30, () -> fit("GTL MODULAR // 建造与部署终端", W - 16), theme.faint));
        mainPage.addWidget(fill(8, 41, W - 16, 1, theme.line));

        // ── 顶部信息带：固定列宽，值超长省略
        mainPage.addWidget(text(8, INFO_Y, "目标机器", theme.dim));
        mainPage.addWidget(text(48, INFO_Y, () -> fit(machineName, 170), theme.text));
        mainPage.addWidget(text(226, INFO_Y, "版本", theme.dim));
        mainPage.addWidget(text(248, INFO_Y, () -> fit("v" + modVersion(), 64), theme.dim));
        mainPage.addWidget(text(8, INFO_Y + 13, "操作员", theme.dim));
        mainPage.addWidget(text(40, INFO_Y + 13, () -> fit(playerName, 70), theme.dim));
        mainPage.addWidget(text(118, INFO_Y + 13, "绑定 AE", theme.dim));
        mainPage.addWidget(text(160, INFO_Y + 13,
                () -> fit(boundAeText.isEmpty() ? "未绑定" : boundAeText, W - 160 - 8),
                boundAeText.isEmpty() ? theme.faint : theme.info));
        mainPage.addWidget(fill(8, 72, W - 16, 1, theme.line));

        // ── 左栏：开关 → 层数 → 预览 → 替换入口 → 升级 → 报告（每块独立高度）
        int lx = 8;
        int lr = 160;
        section(mainPage, lx, COL_HDR_Y, lr - lx, "控制开关 / SWITCHES");
        for (int i = 0; i < 8; i++) {
            final int fi = i;
            int y = ROW_Y + i * ROW_H;
            mainPage.addWidget(text(lx, y + 2, TerminalV3Theme.SW_IDX[i], theme.faint));
            mainPage.addWidget(text(lx + 14, y + 1,
                    () -> fit(Component.translatable(FLAG_KEYS[fi]).getString(), 82), theme.text));
            mainPage.addWidget(flagSwitch(i, 106, y, 38, 11));
        }
        mainPage.addWidget(fill(lx, ROW_Y + 8 * ROW_H + 4, lr - lx, 1, theme.line));

        mainPage.addWidget(text(lx, 218, "结构层数", theme.dim));
        mainPage.addWidget(box(48, 214, 34, 15, theme.field, theme.line));
        if (Minecraft.getInstance().player != null) {
            layerBox = new FlatEditBox(font, 51, 216, 28, 11, Component.empty(), theme.text);
            layerBox.setBordered(false);
            layerBox.setMaxLength(3);
            layerBox.setFilter(s -> s.matches("\\d{0,3}"));
            layerBox.setValue(String.valueOf(layer));
            layerBox.setResponder(this::onLayerTyped);
            layerBox.setTextColor(theme.text);
            layerBox.setCanLoseFocus(true);
        }
        mainPage.addWidget(button(84, 214, 14, 15, "−", () -> setLayer(layer - 1)));
        mainPage.addWidget(button(100, 214, 14, 15, "+", () -> setLayer(layer + 1)));
        mainPage.addWidget(text(118, 217, "≤" + MAX_REPEAT, theme.faint));

        int bw = lr - lx;
        mainPage.addWidget(button(lx, 234, bw, 18, "核心预览", this::openPreview));

        // 替换部件入口卡片：紧跟「核心预览」，不再独占右栏
        mainPage.addWidget(box(lx, 254, bw, 20, theme.panel, theme.line));
        ItemStack currentIcon = TerminalTierPanel.icon(TerminalV3Theme.FAM_KEYS[familyIndex],
                TerminalTierPanel.rawIndexForDisplay(TerminalV3Theme.FAM_KEYS[familyIndex],
                        Math.max(0, Math.min(tierDisplayIndex,
                                TerminalTierPanel.count(TerminalV3Theme.FAM_KEYS[familyIndex]) - 1))));
        if (!currentIcon.isEmpty()) {
            mainPage.addWidget(new ImageWidget(lx + 2, 256, 16, 16, new ItemStackTexture(currentIcon)));
        }
        mainPage.addWidget(text(lx + 22, 258, () -> fit(replaceSummaryText(), bw - 26), theme.text));
        mainPage.addWidget(button(lx, 276, bw, 16, "更换替换部件 ▸", this::openReplace));

        upgradeEntry = button(lx, 296, bw, 18, () -> fit(upgradeEntryLabel(), bw - 6), this::openUpgrade);
        upgradeEntry.setVisible(upgradeState != null);
        mainPage.addWidget(upgradeEntry);
        reportButton = button(lx, 318, bw, 18, "完整报告 ▸", this::openReportFromLatest);
        mainPage.addWidget(reportButton);

        // ── 中栏：舱室（8 行完整高度）→ 扫描
        int mx = 166;
        int mr = 312;
        section(mainPage, mx, COL_HDR_Y, mr - mx, "成型舱室 / CHAMBERS");
        mainPage.addWidget(text(mr - 46, COL_HDR_Y, () -> chamberNeeded + " 必需", theme.warn));
        for (int i = 0; i < 8; i++) {
            final int idx = i;
            int y = ROW_Y + i * ROW_H;
            ShanhaiChamberClassifier.Type type = ShanhaiChamberClassifier.Type.values()[i];
            mainPage.addWidget(fill(mx, y + 3, 6, 6, 0xFF000000 | (type.color() & 0xFFFFFF)));
            mainPage.addWidget(text(mx + 8, y + 1,
                    () -> fit(Component.translatable(type.translationKey()).getString(), 62), theme.text));
            mainPage.addWidget(text(238, y + 1, CHAMBER_REQUIRED[i] ? "必需" : "可选",
                    CHAMBER_REQUIRED[i] ? theme.dim : theme.faint));
            mainPage.addWidget(text(262, y + 1, () -> chamberRequired[idx] > 0 ? "×" + chamberRequired[idx] : "—",
                    theme.faint));
            mainPage.addWidget(text(282, y + 1, () -> chamberStateText(idx), chamberStateColor(idx)));
        }
        mainPage.addWidget(fill(mx, ROW_Y + 8 * ROW_H + 4, mr - mx, 1, theme.line));

        section(mainPage, mx, 214, mr - mx, "扫描报告 / SCAN");
        mainPage.addWidget(text(mx, 230, () -> "可放置  " + placeCount,
                placeCount > 0 ? theme.accent : theme.warn));
        String[] scanNames = {"冲突", "缺失", "耗时", "层数"};
        for (int i = 0; i < 4; i++) {
            final int idx = i;
            int y = 244 + i * 15;
            mainPage.addWidget(text(mx, y + 1, scanNames[i], theme.dim));
            mainPage.addWidget(new ProgressWidget(() -> scanRatio(idx), mx + 30, y + 3, 70, 4)
                    .setProgressTexture(new ColorRectTexture(theme.line), new ColorRectTexture(scanColor(idx))));
            mainPage.addWidget(text(mx + 104, y + 1, () -> scanValueText(idx), theme.text));
        }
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

    // ────────────────────────────── 替换部件（二级面板：四家族横向并排）

    private void buildReplaceDialog() {
        replaceDialog = new WidgetGroup(0, 0, W, H);
        replaceDialog.setVisible(false);
        root.addWidget(replaceDialog);
        replaceDialog.addWidget(fill(0, 0, W, H, 0xCC000000));
        replaceDialog.addWidget(new ClickShield(8, 8, W - 16, H - 16));

        panel(replaceDialog, 8, 8, W - 16, H - 16);
        replaceDialog.addWidget(fill(10, 10, W - 20, 16, theme.head));
        replaceDialog.addWidget(text(14, 13, "REPLACE // 替换部件", theme.text));
        replaceDialog.addWidget(button(W - 68, 11, 56, 14, "× 收起", this::closeReplace));

        familyButtons = new ButtonWidget[TerminalV3Theme.FAM_KEYS.length];
        for (int i = 0; i < TerminalV3Theme.FAM_KEYS.length; i++) {
            final int fam = i;
            ButtonWidget b = button(RPL_X + i * (RPL_COLW + RPL_GAP), RPL_TOP, RPL_COLW, RPL_HDR_H,
                    TerminalV3Theme.FAM_CN[i], () -> selectFamily(fam));
            familyButtons[i] = b;
            replaceDialog.addWidget(b);
        }
        familyHolder = new WidgetGroup(0, 0, W, H);
        replaceDialog.addWidget(familyHolder);
        familyScrolls = new DraggableScrollableWidgetGroup[TerminalV3Theme.FAM_KEYS.length];
        refreshFamilyButtons();
        buildFamilyCells();
    }

    private void openReplace() {
        if (replaceDialog == null) return;
        blurLayerBox();
        replaceDialog.setVisible(true);
        buildFamilyCells();
    }

    private void closeReplace() {
        if (replaceDialog != null) replaceDialog.setVisible(false);
    }

    private void selectFamily(int fam) {
        familyIndex = fam;
        tierDisplayIndex = Math.min(tierDisplayIndex,
                Math.max(0, TerminalTierPanel.count(TerminalV3Theme.FAM_KEYS[fam]) - 1));
        refreshFamilyButtons();
        buildFamilyCells();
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

    private String replaceSummaryText() {
        String key = TerminalV3Theme.FAM_KEYS[familyIndex];
        List<String> names = TerminalTierPanel.names(key);
        String tier = tierDisplayIndex >= 0 && tierDisplayIndex < names.size() ? names.get(tierDisplayIndex) : "?";
        return "当前：" + TerminalV3Theme.FAM_CN[familyIndex] + " · " + tier;
    }

    private void buildFamilyCells() {
        if (familyHolder == null || familyScrolls == null) return;
        familyHolder.clearAllWidgets();
        int cols = 1;
        int cellW = (RPL_COLW - 6 - 4) / cols;  // 62
        int cellH = 18, gapX = 4, gapY = 3;
        for (int fam = 0; fam < TerminalV3Theme.FAM_KEYS.length; fam++) {
            final int family = fam;
            DraggableScrollableWidgetGroup sc = new DraggableScrollableWidgetGroup(
                    RPL_X + fam * (RPL_COLW + RPL_GAP), RPL_LIST_Y, RPL_COLW, RPL_LIST_H);
            sc.setDraggable(false).setScrollable(true).setYScrollBarWidth(3)
                    .setYBarStyle(new ColorRectTexture(theme.line), new ColorRectTexture(theme.accent));
            String key = TerminalV3Theme.FAM_KEYS[fam];
            List<String> names = TerminalTierPanel.names(key);
            int n = TerminalTierPanel.count(key);
            for (int i = 0; i < n; i++) {
                final int tier = i;
                int x = (i % cols) * (cellW + gapX);
                int y = (i / cols) * (cellH + gapY);
                boolean sel = fam == familyIndex && i == tierDisplayIndex;
                String label = i < names.size() ? names.get(i) : "?";
                ButtonWidget cell = new ButtonWidget(x, y, cellW, cellH, click -> pickTier(family, tier));
                cell.setButtonTexture(new GuiTextureGroup(
                        new ColorRectTexture(sel ? theme.accent : theme.btn),
                        new ColorBorderTexture(1, sel ? theme.accent : theme.line)));
                cell.setHoverBorderTexture(1, theme.accent);
                sc.addWidget(cell);
                sc.addWidget(text(x + 18, y + 5, fit(label, cellW - 22), sel ? 0xFF111214 : theme.text));
                ItemStack icon = TerminalTierPanel.icon(key, TerminalTierPanel.rawIndexForDisplay(key, i));
                if (!icon.isEmpty()) {
                    sc.addWidget(new ImageWidget(x + 2, y + 2, 14, 14, new ItemStackTexture(icon)));
                }
            }
            sc.computeMax();
            familyScrolls[fam] = sc;
            familyHolder.addWidget(sc);
        }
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
        refreshFamilyButtons();
        buildFamilyCells();
        closeReplace();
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
        if (themeToggle != null) themeToggle.setVisible(false);
        upgradeDialog.setVisible(true);
        upgradeSig = "__force__";
        buildUpgradeBody();
    }

    private void closeUpgrade() {
        if (upgradeDialog != null) upgradeDialog.setVisible(false);
        if (themeToggle != null) themeToggle.setVisible(true);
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
        upgradeBody.addWidget(text(px, 296, () -> fit(foot, right - px),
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

        reportGroup.addWidget(text(12, 28, () -> fit(reportTitle, 140), theme.dim));
        reportGroup.addWidget(text(160, 28, () -> fit(reportTarget, 152), theme.info));
        reportGroup.addWidget(text(12, 40, () -> fit(reportCounts, 140), theme.dim));
        reportGroup.addWidget(text(160, 40, () -> fit(reportSummary, 152), theme.faint));

        reportList = new DraggableScrollableWidgetGroup(10, 54, W - 20, 192);
        reportList.setDraggable(false).setScrollable(true).setYScrollBarWidth(4)
                .setYBarStyle(new ColorRectTexture(theme.line), new ColorRectTexture(theme.accent));
        reportList.setBackground(new ColorRectTexture(theme.panel));
        reportGroup.addWidget(reportList);

        reportGroup.addWidget(text(12, 250, () -> fit(noticeText(), W - 24), theme.warn));

        int by = 264;
        reportGroup.addWidget(button(10, by, 92, 18, "复制全部", this::copyReport));
        reportGroup.addWidget(button(106, by, 92, 18, "高亮显示", this::showReportBoxes));
        reportGroup.addWidget(button(202, by, 100, 18, "关闭", this::closeReport));
        reportGroup.addWidget(button(10, by + 22, W - 20, 18,
                () -> fit(filterText(), W - 30), this::cycleReportFilter));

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
        if (themeToggle != null) themeToggle.setVisible(false);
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
        if (themeToggle != null) themeToggle.setVisible(true);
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
        drawLayer(graphics, mainPage, lx, ly, partialTick);
        drawLayer(graphics, replaceDialog, lx, ly, partialTick);
        drawLayer(graphics, reportGroup, lx, ly, partialTick);
        drawLayer(graphics, upgradeDialog, lx, ly, partialTick);
        if (layerBox != null && !anyModalOpen()) {
            layerBox.render(graphics, (int) lx, (int) ly, partialTick);
        }
        graphics.pose().popPose();
    }

    /**
     * 逐层绘制并在每层后 flush：文字走的是延迟批次，若不在这里刷出，底层文字会
     * 在面板矩形之后才提交，看起来像浮在弹窗上面（8dacf040 的问题）。
     */
    private static void drawLayer(GuiGraphics graphics, WidgetGroup group,
                                  double mouseX, double mouseY, float partialTick) {
        if (group == null || !group.isVisible()) return;
        group.drawInBackground(graphics, (int) mouseX, (int) mouseY, partialTick);
        group.drawInForeground(graphics, (int) mouseX, (int) mouseY, partialTick);
        group.drawOverlay(graphics, (int) mouseX, (int) mouseY, partialTick);
        graphics.flush();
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
            if (inRect(x, y, 48, 214, 34, 15)) {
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
        if (reportGroup != null && reportGroup.isVisible() && inRect(x, y, 10, 54, W - 20, 196)) {
            scrollList(reportList, delta);
            return true;
        }
        if (replaceDialog != null && replaceDialog.isVisible()) {
            for (int i = 0; i < TerminalV3Theme.FAM_KEYS.length; i++) {
                if (inRect(x, y, RPL_X + i * (RPL_COLW + RPL_GAP), RPL_LIST_Y, RPL_COLW, RPL_LIST_H)) {
                    scrollList(familyScrolls == null ? null : familyScrolls[i], delta);
                    return true;
                }
            }
        }
        if (inRect(x, y, 48, 214, 34, 15) && !anyModalOpen()) {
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

    // ────────────────────────────── JEI 对接（由 client.jei 插件调用，不在此处依赖 JEI 类）

    public int jeiGuiLeft() {
        return originX;
    }

    public int jeiGuiTop() {
        return originY;
    }

    public int jeiGuiWidth() {
        return Math.max(1, Math.round(W * scale));
    }

    public int jeiGuiHeight() {
        return Math.max(1, Math.round(H * scale));
    }

    public boolean jeiHasRoom() {
        return width >= W + JEI_RESERVE + 8;
    }

    public boolean isReplaceOpen() {
        return replaceDialog != null && replaceDialog.isVisible();
    }

    public int jeiFamilyLeft() {
        return originX + Math.round(RPL_X * scale);
    }

    public int jeiFamilyTop() {
        return originY + Math.round(RPL_LIST_Y * scale);
    }

    public int jeiFamilyWidth() {
        return Math.max(1, Math.round(RPL_W * scale));
    }

    public int jeiFamilyHeight() {
        return Math.max(1, Math.round(RPL_LIST_H * scale));
    }

    /** 从 JEI 拖进来的物品是否对应某个家族档位。 */
    public boolean canApplyGhostIngredient(ItemStack stack) {
        return ghostMatch(stack) != null;
    }

    /** 把 JEI 拖入的物品映射到「家族 + 档位」并选中。 */
    public boolean applyGhostIngredient(ItemStack stack) {
        int[] match = ghostMatch(stack);
        if (match == null) return false;
        pickTier(match[0], match[1]);
        return true;
    }

    private int[] ghostMatch(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return null;
        for (int fam = 0; fam < TerminalV3Theme.FAM_KEYS.length; fam++) {
            String key = TerminalV3Theme.FAM_KEYS[fam];
            int n = TerminalTierPanel.count(key);
            for (int i = 0; i < n; i++) {
                ItemStack icon = TerminalTierPanel.icon(key, TerminalTierPanel.rawIndexForDisplay(key, i));
                if (!icon.isEmpty() && ItemStack.isSameItemSameTags(icon, stack)) {
                    return new int[]{fam, i};
                }
            }
        }
        return null;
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
        String v = "0.3.661";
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
