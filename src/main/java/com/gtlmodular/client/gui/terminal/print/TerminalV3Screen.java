package com.gtlmodular.client.gui.terminal.print;

import java.time.LocalTime;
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
import com.gtlmodular.network.OpenEcoSubsystemPacket;
import com.gtlmodular.network.ShanhaiStructureHighlightPacket;
import com.gtlmodular.network.StructureUpgradeActionPacket;
import com.gtlmodular.network.UltimateTerminalConfigPacket;
import com.gtlmodular.network.UltimateTerminalConfigPacket.Field;
import com.lowdragmc.lowdraglib.gui.modular.IUIHolder;
import com.lowdragmc.lowdraglib.gui.modular.ModularUI;
import com.lowdragmc.lowdraglib.gui.modular.WidgetUIAccess;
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
import com.lowdragmc.lowdraglib.gui.widget.TextFieldWidget;
import com.lowdragmc.lowdraglib.gui.widget.Widget;
import com.lowdragmc.lowdraglib.gui.widget.WidgetGroup;

import com.mojang.blaze3d.systems.RenderSystem;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.fml.ModList;

/**
 * 哦鲸鲸终端 · LDLib 重制版。
 *
 * <p>功能与旧版自绘界面一一对应（8 个开关、结构层数、39 档部件替换、8 类舱室、
 * 扫描报告、结构升级、完整报告页、核心预览、子系统入口），界面层改为 LDLib
 * 控件树承载：开关用 {@link SwitchWidget}，数字层数用 {@link TextFieldWidget}，
 * 按钮/报告行用 {@link ButtonWidget}，进度用 {@link ProgressWidget}，列表用
 * {@link DraggableScrollableWidgetGroup}。服务端逻辑与网络协议完全沿用旧版。</p>
 */
public final class TerminalV3Screen extends Screen {

    // ────────────────────────────── 设计画布（1 逻辑像素 = 1 GUI 像素，等比缩放适配）
    private static final int W = 600;
    private static final int H = 356;
    private static final int MAX_REPEAT = 648;

    // ── 色板（沿用终端深色底 + 荧光绿点缀，与 GT 配方界面同一套控件贴图）
    private static final int COL_TEXT = 0xFFE8E8E8;
    private static final int COL_DIM = 0xFF9AA0A6;
    private static final int COL_FAINT = 0xFF6B7076;
    private static final int COL_GOLD = 0xFFFFC857;
    private static final int COL_LIME = 0xFFB9E432;
    private static final int COL_ORANGE = 0xFFFF8A3C;
    private static final int COL_RED = 0xFFFF6B6B;
    private static final int COL_COBALT = 0xFF7A96E8;
    private static final int COL_CARD = 0x55303030;
    private static final int COL_BORDER = 0xFF454A50;
    private static final int COL_HEAD = 0xAA2B2F36;

    private static final String[] FAM_KEYS = {"sc", "sepm", "cal", "coil"};
    private static final String[] FAM_CN = {"恒星热力容器", "太空电梯模块", "部件装配外壳", "线圈"};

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

    private static final IGuiTexture PANEL_BG = new GuiTextureGroup(
            new ColorRectTexture(0xFF202226), new ColorBorderTexture(1, COL_BORDER));
    private static final IGuiTexture CARD_BG = new GuiTextureGroup(
            new ColorRectTexture(COL_CARD), new ColorBorderTexture(1, 0x553F444A));

    /** 客户端本地承载控件树：所有 client action 只在本机执行，不走模组自己的网络协议。 */
    private static final WidgetUIAccess NO_UI_ACCESS = new WidgetUIAccess() {
        @Override
        public boolean attemptMergeStack(ItemStack stack, boolean in, boolean out) {
            return false;
        }

        @Override
        public void writeClientAction(Widget widget, int id, java.util.function.Consumer<net.minecraft.network.FriendlyByteBuf> writer) {
            // 纯客户端界面，不需要回写服务端
        }

        @Override
        public void writeUpdateInfo(Widget widget, int id, java.util.function.Consumer<net.minecraft.network.FriendlyByteBuf> writer) {
            // 同上
        }
    };

    private static String version;

    private final InteractionHand hand;
    private final boolean preview;
    private final @Nullable ShanhaiTerminalReport chatReport;

    // ── 视口
    private float scale = 1f;
    private int originX;
    private int originY;

    // ── 控件树
    private ModularUI modularUI;
    private WidgetGroup root;
    private WidgetGroup mainPage;
    private WidgetGroup replaceDialog;
    private WidgetGroup replaceGridHolder;
    private WidgetGroup upgradeDialog;
    private WidgetGroup upgradeBody;
    private WidgetGroup reportGroup;
    private DraggableScrollableWidgetGroup reportList;
    private ButtonWidget upgradeEntry;
    private ButtonWidget reportButton;
    private ButtonWidget[] familyButtons;
    private LabelWidget reportNoticeLabel;
    private TextFieldWidget layerField;

    // ── 终端配置（客户端镜像，开关/层数本地即改即显示，同时发原协议包）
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
    private boolean reportVisible;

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
            reportVisible = true;
        }
        buildUi();
    }

    @Override
    public void tick() {
        super.tick();
        refreshUpgradeState();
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
        for (int i = 0; i < FAM_KEYS.length; i++) {
            if (!FAM_KEYS[i].equals(family)) continue;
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
        if (r.target() != null) {
            String coords = r.target().toShortString();
            if (boundAeText.indexOf(' ') >= 0) {
                boundAeText = boundAeText.substring(0, boundAeText.indexOf(' ') + 1) + coords;
            }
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
        root.setUiAccess(NO_UI_ACCESS);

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
        if (Minecraft.getInstance().player != null) {
            modularUI = new ModularUI(root, IUIHolder.EMPTY, Minecraft.getInstance().player);
            modularUI.initWidgets();
        }
        updateDialogVisibility();
    }

    private void buildMainPage() {
        mainPage = new WidgetGroup(0, 0, W, H);
        mainPage.setBackground(PANEL_BG);
        root.addWidget(mainPage);

        // ── 标题条
        mainPage.addWidget(rect(4, 4, W - 8, 20, COL_HEAD, 0x66484D54));
        mainPage.addWidget(text(10, 9, Component.translatable("gui.gtlmodular.whale_terminal.title").getString(), COL_GOLD));
        mainPage.addWidget(text(96, 10, "GTL MODULAR // 建造与部署终端", COL_DIM));
        mainPage.addWidget(text(430, 9, () -> clockText(), COL_TEXT));
        mainPage.addWidget(button(W - 28, 7, 22, 14, "×", this::onClose)
                .setHoverTooltips(Component.translatable("gui.gtlmodular.whale_terminal.close")));
        mainPage.addWidget(rect(8, 26, W - 16, 1, 0x66484D54, 0x00000000));

        // ── 目标信息
        mainPage.addWidget(text(10, 33, "目标机器", COL_DIM));
        mainPage.addWidget(text(58, 33, () -> fit(machineName, 240), COL_TEXT));
        mainPage.addWidget(text(10, 46, "绑定 AE", COL_DIM));
        mainPage.addWidget(text(58, 46, () -> fit(boundAeText.isEmpty() ? "未绑定" : boundAeText, 240),
                boundAeText.isEmpty() ? COL_FAINT : COL_COBALT));
        mainPage.addWidget(text(330, 33, () -> playerName + " · 操作员", COL_DIM));
        mainPage.addWidget(text(330, 46, () -> "v" + modVersion() + " · 计算通讯接口："
                + (hasBoundEco ? "已绑定" : "未绑定"), hasBoundEco ? COL_LIME : COL_FAINT));
        mainPage.addWidget(rect(8, 62, W - 16, 1, 0x66484D54, 0x00000000));

        // ── 左栏：控制开关 / 结构层数 / 功能入口
        mainPage.addWidget(rect(8, 68, 224, 276, COL_CARD, 0x553F444A));
        mainPage.addWidget(text(16, 74, "控制开关 / 08", COL_DIM));
        for (int i = 0; i < 8; i++) {
            int y = 90 + i * 19;
            mainPage.addWidget(text(16, y + 4, Component.translatable(FLAG_KEYS[i]).getString(), COL_TEXT));
            mainPage.addWidget(flagSwitch(i, 150, y, 66, 14));
        }
        mainPage.addWidget(rect(16, 240, 208, 1, 0x66484D54, 0x00000000));
        mainPage.addWidget(text(16, 247, Component.translatable("gui.gtlmodular.whale_terminal.repeat").getString(), COL_TEXT));
        int fieldY = 243;
        if (Minecraft.getInstance().player != null) {
            layerField = new TextFieldWidget(92, fieldY, 48, 16, () -> String.valueOf(layer), this::onLayerTyped);
            layerField.setClientSideWidget();
            layerField.setNumbersOnly(1, MAX_REPEAT);
            layerField.setMaxStringLength(3);
            layerField.setBordered(true);
            layerField.setTextColor(COL_TEXT);
            layerField.setCurrentString(String.valueOf(layer));
            mainPage.addWidget(layerField);
        } else {
            mainPage.addWidget(rect(92, fieldY, 48, 16, 0x66000000, 0xAA555A60));
            mainPage.addWidget(text(100, fieldY + 4, () -> String.valueOf(layer), COL_TEXT));
        }
        mainPage.addWidget(button(144, fieldY, 18, 16, "−", () -> setLayer(layer - 1))
                .setHoverTooltips("减少一层"));
        mainPage.addWidget(button(164, fieldY, 18, 16, "+", () -> setLayer(layer + 1))
                .setHoverTooltips("增加一层"));
        mainPage.addWidget(text(92, 262, "范围 1 ~ " + MAX_REPEAT, COL_FAINT));

        mainPage.addWidget(button(16, 278, 100, 18, this::replaceEntryLabel, this::openReplace)
                .setHoverTooltips(Component.translatable("gui.gtlmodular.whale_terminal.tier_blocks.desc")));
        mainPage.addWidget(button(124, 278, 100, 18, "核心预览", this::openPreview)
                .setHoverTooltips(Component.translatable("gui.gtlmodular.whale_terminal.preview.button")));
        mainPage.addWidget(button(16, 300, 100, 18,
                Component.translatable("gui.gtlmodular.whale_terminal.subsystem.open").getString(), this::openSubsystem));
        upgradeEntry = button(124, 300, 100, 18, this::upgradeEntryLabel, this::openUpgrade);
        upgradeEntry.setVisible(upgradeState != null);
        mainPage.addWidget(upgradeEntry);
        reportButton = button(16, 322, 208, 16, "完整报告 ▸", this::openReportFromLatest);
        reportButton.setVisible(ShanhaiTerminalReportClient.latestScan() != null);
        mainPage.addWidget(reportButton);

        // ── 右栏：舱室 + 扫描摘要
        mainPage.addWidget(rect(240, 68, 352, 276, COL_CARD, 0x553F444A));
        mainPage.addWidget(text(248, 74, "成型所需舱室 / 8", COL_DIM));
        mainPage.addWidget(text(508, 74, () -> chamberNeeded + " 必需", COL_GOLD));
        for (int i = 0; i < 8; i++) {
            int y = 92 + i * 18;
            final int idx = i;
            ShanhaiChamberClassifier.Type type = ShanhaiChamberClassifier.Type.values()[i];
            mainPage.addWidget(rect(248, y + 3, 7, 7, 0xFF000000 | (type.color() & 0xFFFFFF), 0x66000000));
            mainPage.addWidget(text(260, y + 2, Component.translatable(type.translationKey()).getString(), COL_TEXT));
            mainPage.addWidget(text(352, y + 2, CHAMBER_REQUIRED[i] ? "必需" : "可选",
                    CHAMBER_REQUIRED[i] ? COL_GOLD : COL_FAINT));
            mainPage.addWidget(text(392, y + 2, () -> chamberRequired[idx] > 0 ? "×" + chamberRequired[idx] : "—", COL_DIM));
            mainPage.addWidget(text(500, y + 2, () -> chamberStateText(idx), chamberStateColor(idx)));
        }
        mainPage.addWidget(rect(248, 238, 336, 1, 0x66484D54, 0x00000000));
        mainPage.addWidget(text(248, 243, "扫描报告", COL_DIM));
        mainPage.addWidget(text(248, 256, () -> "可放置  " + placeCount,
                placeCount > 0 ? COL_LIME : COL_ORANGE));
        String[] scanNames = {"冲突", "缺失", "耗时", "结构层数"};
        int[] scanColors = {COL_RED, COL_ORANGE, COL_COBALT, COL_LIME};
        for (int i = 0; i < 4; i++) {
            int y = 274 + i * 17;
            final int idx = i;
            mainPage.addWidget(text(248, y, scanNames[i], COL_DIM));
            mainPage.addWidget(new ProgressWidget(() -> scanRatio(idx), 300, y + 1, 196, 7)
                    .setProgressTexture(new ColorRectTexture(0x33FFFFFF), new ColorRectTexture(scanColors[i])));
            mainPage.addWidget(text(504, y, () -> scanValueText(idx), COL_TEXT));
        }
        mainPage.addWidget(text(8, 346, "左键扫描 · 潜行右击控制器施工 · 聊天报告链接可点开", COL_FAINT));
    }

    private SwitchWidget flagSwitch(int index, int x, int y, int w, int h) {
        SwitchWidget sw = new SwitchWidget(x, y, w, h, (clickData, pressed) -> {
            flags[index] = pressed ? 1 : 0;
            sendFlag(index);
        });
        sw.setClientSideWidget();
        sw.setSupplier(() -> flags[index] != 0);
        sw.setTexture(
                new GuiTextureGroup(new ColorRectTexture(0x66343A42), new TextTexture("关闭").setColor(COL_DIM)),
                new GuiTextureGroup(new ColorRectTexture(0x66B9E432), new TextTexture("开启").setColor(0xFF1A1C1E)));
        sw.setHoverBorderTexture(1, COL_GOLD);
        sw.setHoverTooltips(Component.translatable(FLAG_DESC_KEYS[index]));
        return sw;
    }

    private String chamberStateText(int i) {
        if (chamberRequired[i] > 0) return chamberOn[i] ? "已放" : "缺失";
        return chamberOn[i] ? "已检测" : "未要求";
    }

    private int chamberStateColor(int i) {
        if (chamberRequired[i] > 0) return chamberOn[i] ? COL_LIME : COL_RED;
        return chamberOn[i] ? COL_DIM : COL_FAINT;
    }

    private String scanValueText(int i) {
        return switch (i) {
            case 0 -> String.valueOf(conflictCount);
            case 1 -> String.valueOf(missingCount);
            case 2 -> scanMs + " ms";
            default -> String.valueOf(layer);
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

    private String replaceEntryLabel() {
        String key = FAM_KEYS[familyIndex];
        List<String> names = TerminalTierPanel.names(key);
        String tier = tierDisplayIndex >= 0 && tierDisplayIndex < names.size()
                ? names.get(tierDisplayIndex) : "?";
        return "替换 " + fit(FAM_CN[familyIndex] + " · " + tier, 82);
    }

    // ────────────────────────────── 替换部件面板

    private void buildReplaceDialog() {
        replaceDialog = new WidgetGroup(0, 0, W, H);
        replaceDialog.setVisible(false);
        root.addWidget(replaceDialog);
        replaceDialog.addWidget(rect(0, 0, W, H, 0x99000000, 0x00000000));

        int px = 40, py = 24, pw = 520, ph = 308;
        replaceDialog.addWidget(rect(px, py, pw, ph, 0xFF202226, COL_BORDER));
        replaceDialog.addWidget(new ClickShield(px, py, pw, ph));
        replaceDialog.addWidget(rect(px + 2, py + 2, pw - 4, 18, 0xAA2B2F36, 0x00000000));
        replaceDialog.addWidget(text(px + 10, py + 7, "选择功能部件等级 · 点击即选中", COL_GOLD));
        replaceDialog.addWidget(button(px + pw - 64, py + 4, 56, 14, "× 收起", this::closeReplace));

        familyButtons = new ButtonWidget[FAM_KEYS.length];
        for (int i = 0; i < FAM_KEYS.length; i++) {
            final int fam = i;
            ButtonWidget b = button(px + 8 + i * 128, py + 28, 120, 16, FAM_CN[i], () -> selectFamily(fam));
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
        tierDisplayIndex = Math.min(tierDisplayIndex, Math.max(0, TerminalTierPanel.count(FAM_KEYS[fam]) - 1));
        refreshFamilyButtons();
        buildReplaceGrid();
    }

    private void refreshFamilyButtons() {
        if (familyButtons == null) return;
        for (int i = 0; i < familyButtons.length; i++) {
            ButtonWidget b = familyButtons[i];
            boolean sel = i == familyIndex;
            b.setButtonTexture(new GuiTextureGroup(
                    sel ? new ColorRectTexture(0x33B9E432) : new ColorRectTexture(0x22343A42),
                    new TextTexture(FAM_CN[i]).setColor(sel ? COL_LIME : COL_TEXT)));
        }
    }

    private void buildReplaceGrid() {
        if (replaceDialog == null) return;
        replaceGridHolder.clearAllWidgets();
        int gx = 48, gy = 72, gw = 504, gh = 248;
        replaceGridHolder.addWidget(new ImageWidget(gx, gy, gw, gh,
                new GuiTextureGroup(new ColorRectTexture(0x331A1C1E), new ColorBorderTexture(1, 0x553F444A))));
        DraggableScrollableWidgetGroup scroll = new DraggableScrollableWidgetGroup(gx + 2, gy + 2, gw - 8, gh - 4);
        scroll.setDraggable(false).setScrollable(true).setYScrollBarWidth(4)
                .setYBarStyle(new ColorRectTexture(0x33000000), new ColorRectTexture(0x66B9E432));
        replaceGridHolder.addWidget(scroll);

        String key = FAM_KEYS[familyIndex];
        List<String> names = TerminalTierPanel.names(key);
        int n = TerminalTierPanel.count(key);
        int cols = 4;
        int cw = 120, chh = 18, gapX = 8, gapY = 4;
        for (int i = 0; i < n; i++) {
            final int tier = i;
            int col = i % cols;
            int row = i / cols;
            int x = col * (cw + gapX);
            int y = row * (chh + gapY);
            String label = i < names.size() ? names.get(i) : "?";
            boolean sel = i == tierDisplayIndex;
            ButtonWidget cell = new ButtonWidget(x, y, cw, chh, click -> pickTier(familyIndex, tier));
            cell.setButtonTexture(new GuiTextureGroup(
                    sel ? new ColorRectTexture(0x33B9E432) : new ColorRectTexture(0x22343A42)));
            cell.setHoverBorderTexture(1, COL_GOLD);
            cell.setHoverTooltips(FAM_CN[familyIndex] + " · " + label);
            scroll.addWidget(cell);
            scroll.addWidget(text(x + 20, y + 5, fit(label, 94), sel ? COL_LIME : COL_TEXT));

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
            String key = FAM_KEYS[fam];
            int raw = TerminalTierPanel.rawIndexForDisplay(key, tier);
            GTLModularNetwork.CHANNEL.sendToServer(
                    new UltimateTerminalConfigPacket(hand, Field.REPLACEMENT, raw, key));
        }
        closeReplace();
    }

    private void openReplace() {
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
        upgradeDialog.addWidget(rect(0, 0, W, H, 0x99000000, 0x00000000));

        int px = 60, py = 40, pw = 480, ph = 276;
        upgradeDialog.addWidget(rect(px, py, pw, ph, 0xFF202226, COL_BORDER));
        upgradeDialog.addWidget(new ClickShield(px, py, pw, ph));
        upgradeDialog.addWidget(rect(px + 2, py + 2, pw - 4, 18, 0xAA2B2F36, 0x00000000));
        upgradeDialog.addWidget(text(px + 10, py + 7, "UPGRADE // 结构升级", COL_GOLD));
        upgradeDialog.addWidget(button(px + pw - 64, py + 4, 56, 14, "× 收起", this::closeUpgrade));

        upgradeBody = new WidgetGroup(0, 0, W, H);
        upgradeDialog.addWidget(upgradeBody);
    }

    private void openUpgrade() {
        if (upgradeState == null) return;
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

        int px = 72;
        upgradeBody.addWidget(text(px, 66, () -> fit(machineName, 360), COL_TEXT));
        upgradeBody.addWidget(text(px, 80, () -> statusText(st), COL_DIM));

        for (int tier = st.minTier(); tier <= st.maxTier(); tier++) {
            int y = 100 + (tier - st.minTier()) * 22;
            final int target = tier;
            upgradeBody.addWidget(text(px, y + 4, "T" + tier + " 结构", COL_TEXT));
            upgradeBody.addWidget(text(px + 70, y + 4, () -> tierStateText(st, target), COL_DIM));
            boolean clickable = tierClickable(st, tier);
            ButtonWidget b = button(452, y, 76, 16, tierActionText(st, tier), () -> actTier(target));
            b.setVisible(true);
            if (!clickable) {
                b.setButtonTexture(new GuiTextureGroup(new ColorRectTexture(0x332B2F36),
                        new TextTexture(tierActionText(st, tier)).setColor(COL_FAINT)));
            }
            upgradeBody.addWidget(b);
        }

        upgradeBody.addWidget(rect(px, 146, 456, 1, 0x66484D54, 0x00000000));
        upgradeBody.addWidget(text(px, 152, "提交材料", COL_DIM));

        if (st.maxed()) {
            upgradeBody.addWidget(text(px, 170, "结构已满级 · 无需操作", COL_LIME));
        } else if (st.nextFree()) {
            upgradeBody.addWidget(text(px, 170, "直接升级 · 不需要提交材料", COL_LIME));
        } else if (st.costs().isEmpty()) {
            upgradeBody.addWidget(text(px, 170, "直接升级 · 不需要提交材料", COL_LIME));
        } else {
            for (int i = 0; i < st.costs().size() && i < 5; i++) {
                TierCost cost = st.costs().get(i);
                int y = 170 + i * 20;
                ItemStack icon = cost.displayStack();
                if (!icon.isEmpty()) {
                    upgradeBody.addWidget(new ImageWidget(px, y, 16, 16, new ItemStackTexture(icon)));
                }
                long need = cost.getAmount();
                long paid = i < st.paid().length ? st.paid()[i] : 0L;
                String name = costName(cost);
                upgradeBody.addWidget(text(px + 20, y + 4, () -> fit(name, 330),
                        cost.isResolvable() ? COL_TEXT : COL_RED));
                upgradeBody.addWidget(text(452, y + 4, paid + " / " + need,
                        paid >= need ? COL_LIME : COL_TEXT));
            }
        }

        String foot = st.maxed() ? "结构已满级"
                : st.pendingBuild() ? "已解锁 · 请搭齐二级结构"
                : "点击升级 / 选回按钮切换结构等级";
        upgradeBody.addWidget(text(px, 300, foot, st.pendingBuild() ? COL_ORANGE : COL_FAINT));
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

        reportGroup.addWidget(rect(0, 0, W, H, 0x99000000, 0x00000000));
        int px = 8, py = 8, pw = W - 16, ph = H - 16;
        reportGroup.addWidget(rect(px, py, pw, ph, 0xFF202226, COL_BORDER));
        reportGroup.addWidget(new ClickShield(px, py, pw, ph));
        reportGroup.addWidget(rect(px + 2, py + 2, pw - 4, 24, 0xAA2B2F36, 0x00000000));

        reportGroup.addWidget(text(px + 10, py + 6, "REPORT // 完整报告", COL_LIME));
        reportGroup.addWidget(text(px + 10, py + 17, () -> reportTitle, COL_TEXT));
        reportGroup.addWidget(button(px + pw - 72, py + 6, 64, 16, "× 关闭", this::closeReport));

        reportGroup.addWidget(text(px + 12, py + 32, () -> fit(reportCounts, 540), COL_DIM));
        reportGroup.addWidget(text(px + 12, py + 44, () -> fit(reportTarget, 540), COL_COBALT));
        reportGroup.addWidget(text(px + 12, py + 56, () -> fit(reportSummary, 540), COL_FAINT));

        reportList = new DraggableScrollableWidgetGroup(px + 10, py + 70, pw - 20, ph - 108);
        reportList.setDraggable(false).setScrollable(true).setYScrollBarWidth(4)
                .setYBarStyle(new ColorRectTexture(0x33000000), new ColorRectTexture(0x66B9E432));
        reportList.setBackground(new ColorRectTexture(0x221A1C1E));
        reportGroup.addWidget(reportList);

        reportNoticeLabel = text(px + 12, py + ph - 34, () -> noticeText(), COL_ORANGE);
        reportGroup.addWidget(reportNoticeLabel);

        int by = py + ph - 22;
        reportGroup.addWidget(button(px + 10, by, 110, 18,
                Component.translatable("gui.gtlmodular.whale_terminal.report.copy_all").getString(), this::copyReport));
        reportGroup.addWidget(button(px + 126, by, 130, 18,
                Component.translatable("gui.gtlmodular.whale_terminal.report.show_boxes").getString(), this::showReportBoxes));
        reportGroup.addWidget(button(px + 262, by, 190, 18, this::filterText, this::cycleReportFilter));
        reportGroup.addWidget(button(px + pw - 70, by, 62, 18, "关闭", this::closeReport));

        if (reportGroups.isEmpty() && !reportVisible) {
            // 还没点开过完整报告：等 openReport 时再建行
            reportGroup.setVisible(false);
        }
        buildReportRows();
    }

    private void openReportFromLatest() {
        ShanhaiTerminalReport report = ShanhaiTerminalReportClient.latestScan();
        if (report == null) return;
        buildReportModel(report);
        reportVisible = true;
        reportGroup.setVisible(true);
        buildReportRows();
    }

    private void closeReport() {
        if (chatReport != null) {
            onClose();
            return;
        }
        reportVisible = false;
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
                String name = fit(stripColorCodes(names.get(ni).getString()), 420);
                ItemStack icon = ItemStack.EMPTY;
                if (ni < icons.size() && !icons.get(ni).isEmpty()) icon = new ItemStack(icons.get(ni).get(0));
                String detail = ni < details.size()
                        ? fit(stripColorCodes(details.get(ni).getString()), 500) : "";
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
        reportSummary = fit(stripColorCodes(r.summary().getString()), 540);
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
            row.setButtonTexture(new GuiTextureGroup(new ColorRectTexture(0x221A1C1E)));
            row.setHoverBorderTexture(1, COL_GOLD);
            reportList.addWidget(row);
            reportList.addWidget(rect(0, y + 1, 2, 16, 0xFF000000 | group.color, 0x00000000));
            reportList.addWidget(text(24, y + 5, fit(label, rowW - 34), COL_TEXT));
            if (!group.icon.isEmpty()) {
                reportList.addWidget(new ImageWidget(6, y + 1, 16, 16, new ItemStackTexture(group.icon)));
            }
            y += 20;
            if (open) {
                if (!group.detail.isEmpty()) {
                    LabelWidget detail = new LabelWidget(24, y + 2, fit(group.detail, rowW - 40));
                    detail.setTextColor(COL_DIM);
                    reportList.addWidget(detail);
                    y += 12;
                }
                int shown = Math.min(group.coords.size(), 64);
                for (int i = 0; i < shown; i++) {
                    LabelWidget coord = new LabelWidget(32, y + 2, fmtPos(group.coords.get(i)));
                    coord.setTextColor(COL_FAINT);
                    reportList.addWidget(coord);
                    y += 12;
                }
                if (group.coords.size() > shown) {
                    LabelWidget more = new LabelWidget(32, y + 2, "… 另有 " + (group.coords.size() - shown) + " 个坐标");
                    more.setTextColor(COL_FAINT);
                    reportList.addWidget(more);
                    y += 12;
                }
            }
            y += 2;
        }
        if (visible.isEmpty()) {
            LabelWidget empty = new LabelWidget(10, 6,
                    Component.translatable("gui.gtlmodular.whale_terminal.report.empty").getString());
            empty.setTextColor(COL_FAINT);
            reportList.addWidget(empty);
        }
        if (reportOmitted > 0) {
            LabelWidget omitted = new LabelWidget(10, y + 4,
                    Component.translatable("gui.gtlmodular.whale_terminal.report.omitted", reportOmitted).getString());
            omitted.setTextColor(COL_ORANGE);
            reportList.addWidget(omitted);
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
        mc.player.displayClientMessage(Component.literal("该多方块无法打开核心预览"), true);
    }

    private void openSubsystem() {
        if (!preview && hand != null) {
            GTLModularNetwork.CHANNEL.sendToServer(new OpenEcoSubsystemPacket(hand));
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

    private void onLayerTyped(String value) {
        if (value == null || value.isBlank()) return;
        try {
            setLayer(Integer.parseInt(value.trim()));
        } catch (NumberFormatException ignored) {
            // 输入框已经限制为数字，这里只兜底
        }
    }

    private void setLayer(int v) {
        int c = Math.max(1, Math.min(MAX_REPEAT, v));
        if (c == layer) return;
        layer = c;
        if (!preview && hand != null) {
            GTLModularNetwork.CHANNEL.sendToServer(
                    new UltimateTerminalConfigPacket(hand, Field.REPEAT, layer, ""));
        }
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

    // ────────────────────────────── 渲染与输入

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        if (root == null) return;
        refreshUpgradeState();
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
        graphics.pose().popPose();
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
                && !inRect(x, y, 40, 24, 520, 308)) {
            closeReplace();
            return true;
        }
        if (upgradeDialog != null && upgradeDialog.isVisible()
                && !inRect(x, y, 60, 40, 480, 276)) {
            closeUpgrade();
            return true;
        }
        if (layerField != null && !inRect(x, y, 92, 243, 48, 16)) {
            layerField.setFocus(false);
        }
        return root.mouseClicked(x, y, button) || super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        return root != null && root.mouseReleased(toLocalX(mouseX), toLocalY(mouseY), button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        return root != null && root.mouseDragged(toLocalX(mouseX), toLocalY(mouseY), button,
                dragX / scale, dragY / scale);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        double x = toLocalX(mouseX);
        double y = toLocalY(mouseY);
        if (replaceDialog != null && replaceDialog.isVisible()) {
            return root.mouseWheelMove(x, y, delta);
        }
        if (inRect(x, y, 92, 243, 48, 16)) {
            boolean modal = (reportGroup != null && reportGroup.isVisible())
                    || (replaceDialog != null && replaceDialog.isVisible())
                    || (upgradeDialog != null && upgradeDialog.isVisible());
            if (!modal) {
                setLayer(layer + (delta > 0 ? 1 : -1));
                return true;
            }
        }
        return root != null && root.mouseWheelMove(x, y, delta);
    }

    @Override
    public boolean charTyped(char codePoint, int modifiers) {
        return root != null && root.charTyped(codePoint, modifiers) || super.charTyped(codePoint, modifiers);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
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

    private void updateDialogVisibility() {
        if (replaceDialog != null) replaceDialog.setVisible(false);
        if (upgradeDialog != null) upgradeDialog.setVisible(false);
    }

    // ────────────────────────────── 小工具

    private static LabelWidget text(int x, int y, String value, int color) {
        LabelWidget label = new LabelWidget(x, y, value).setTextColor(color);
        label.setClientSideWidget();
        return label;
    }

    private static LabelWidget text(int x, int y, Supplier<String> value, int color) {
        LabelWidget label = new LabelWidget(x, y, value).setTextColor(color);
        label.setClientSideWidget();
        return label;
    }

    private static ImageWidget rect(int x, int y, int w, int h, int fill, int border) {
        if (border == 0) return new ImageWidget(x, y, w, h, new ColorRectTexture(fill));
        return new ImageWidget(x, y, w, h,
                new GuiTextureGroup(new ColorRectTexture(fill), new ColorBorderTexture(1, border)));
    }

    private static ButtonWidget button(int x, int y, int w, int h, String label, Runnable action) {
        ButtonWidget b = new ButtonWidget(x, y, w, h, click -> action.run());
        b.setButtonTexture(new GuiTextureGroup(com.gregtechceu.gtceu.api.gui.GuiTextures.BUTTON,
                new TextTexture(label).setColor(COL_TEXT)));
        b.setHoverBorderTexture(1, COL_GOLD);
        return b;
    }

    private static ButtonWidget button(int x, int y, int w, int h, Supplier<String> label, Runnable action) {
        ButtonWidget b = new ButtonWidget(x, y, w, h, click -> action.run());
        b.setButtonTexture(new GuiTextureGroup(com.gregtechceu.gtceu.api.gui.GuiTextures.BUTTON,
                new TextTexture(label).setColor(COL_TEXT)));
        b.setHoverBorderTexture(1, COL_GOLD);
        return b;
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

    private static String clockText() {
        LocalTime now = LocalTime.now();
        return String.format("%02d:%02d:%02d", now.getHour(), now.getMinute(), now.getSecond());
    }

    private static String modVersion() {
        if (version != null) return version;
        String v = "0.3.646";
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
