package com.gtlmodular.client.gui.terminal.print;

/**
 * 哦鲸鲸终端 v4 全屏版 —— 设计稿常量。
 *
 * <p>逐项取自 {@code whale-terminal-ui/whale_terminal_fullscreen_v4.html}：
 * 1920×1080 逻辑画布、暖灰纸底、荧光绿、竖条危险条纹、48/160px 双层工程网格、零圆角 +
 * 四角 bracket 面板。全部图形只用「矩形 + 轴向线 + 文字」，Java 端可直接落到
 * {@code GuiGraphics.fill}。</p>
 */
public final class TerminalV3Theme {

    private TerminalV3Theme() {}

    // ── 画布
    public static final int W = 1920;
    public static final int H = 1080;

    // ── 色板（CSS 变量逐项对应）
    public static final int PAPER = 0xFFE7E5E1;
    public static final int CARD = 0xFFF6F5F2;
    public static final int TAB = 0xFFE2E0DC;
    public static final int INK = 0xFF111214;
    public static final int INVERSE = 0xFFF2F0EB;
    public static final int MUTE = 0xFF8B8882;
    public static final int FAINT = 0xFFC9C6C0;
    public static final int LIME = 0xFFB9E432;
    public static final int ORANGE = 0xFFFF7B00;
    public static final int ORANGE_DEEP = 0xFFE35D00;
    public static final int CRIMSON = 0xFFB81C1C;
    public static final int COBALT = 0xFF3A5BC2;

    /** rgba(17,18,20,.14) */
    public static final int LINE = 0x24111214;
    /** rgba(17,18,20,.08) */
    public static final int LINE2 = 0x14111214;
    /** rgba(17,18,20,.12) */
    public static final int LINE12 = 0x1F111214;
    /** rgba(17,18,20,.24) */
    public static final int LINE24 = 0x3D111214;
    /** rgba(185,228,50,.16) */
    public static final int LIME16 = 0x29B9E432;
    /** rgba(58,91,194,.05) */
    public static final int COBALT05 = 0x0D3A5BC2;

    /** 48px 细网格 rgba(17,18,20,.08) */
    public static final int GRID48 = 0x14111214;
    /** 160px 粗网格 rgba(17,18,20,.10) */
    public static final int GRID160 = 0x1A111214;
    /** 硬边投影条 rgba(17,18,20,.16) */
    public static final int SH = 0x29111214;
    /** 刻度尺次刻度 rgba(17,18,20,.30) */
    public static final int RULER_MINOR = 0x4D111214;
    /** 光刃拖尾 rgba(185,228,50,.22) */
    public static final int BLADE_TRAIL = 0x38B9E432;

    /** 启动暗幕 #0b0b0c */
    public static final int VOID = 0xFF0B0B0C;
    /** 暗幕细网格 rgba(242,240,235,.03) */
    public static final int VOID_GRID = 0x08F2F0EB;
    /** 暗幕粗网格 rgba(242,240,235,.06) */
    public static final int VOID_GRID2 = 0x0FF2F0EB;
    /** 条码墙未点亮 rgba(242,240,235,.18) */
    public static final int BAR_OFF = 0x2EF2F0EB;
    /** 条码墙点亮后的荧光绿（不透明，防止洗白后发灰） */
    public static final int BAR_ON = 0xFFB9E432;

    // ── 布局（设计稿像素）
    public static final int WORK_LEFT = 24;
    public static final int WORK_RIGHT = 24;
    public static final int WORK_TOP = 150;
    public static final int WORK_BOTTOM = 96;
    public static final int RAIL_W = 311;
    public static final int RIGHT_W = 373;
    public static final int GAP = 20;

    // ── SW // 8 开关（中文名、英文名、默认开）
    public static final String[][] SW = {
            {"镜像模式", "MIRROR MODE", "1"},
            {"功能部件替换", "REPLACE", "1"},
            {"绝对替换模式", "ABSOLUTE REPLACE", "0"},
            {"AE 模式", "AE MODE", "1"},
            {"顺序模式", "ORDER MODE", "0"},
            {"无仓室模式", "NO CHAMBER", "0"},
            {"拆卸结构", "DISMANTLE", "0"},
            {"模块检查", "MODULE CHECK", "0"},
    };

    /** 开关序号（设计稿 .idx，构造期算好避免每帧 String.format） */
    public static final String[] SW_IDX = {"01", "02", "03", "04", "05", "06", "07", "08"};

    // ── CHAMBERS // 8 类舱室（中文、英文、必需/可选、色值、默认已放）
    public static final String[][] CH = {
            {"输入仓室", "INPUT", "必需", "#FF3B30", "1"},
            {"输出仓室", "OUTPUT", "必需", "#2F80ED", "1"},
            {"电源仓", "ENERGY", "必需", "#C8A018", "1"},
            {"维护仓", "MAINTENANCE", "必需", "#8A8A8A", "1"},
            {"并行仓", "PARALLEL", "可选", "#7F4FBF", "1"},
            {"消声仓", "MUFFLER", "可选", "#B86A18", "1"},
            {"数据仓", "DATA", "必需", "#1F9BA8", "1"},
            {"其他仓室", "OTHER", "可选", "#6B7674", "0"},
    };

    /** 设计稿 8 色（hex → ARGB） */
    public static int chamberColor(int i) {
        if (i < 0 || i >= CH.length) return INK;
        return (int) (0xFF000000L | Long.parseLong(CH[i][3].substring(1), 16));
    }

    // ── 替换部件 4 家族 / 39 档（与 TerminalTierPanel.WEB_LABELS 同一份数据）
    public static final String[] FAM_KEYS = {"sc", "sepm", "cal", "coil"};
    public static final String[] FAM_CN = {"恒星热力容器", "太空电梯模块", "部件装配外壳", "线圈"};

    /** 设计稿默认选中：线圈第 9 档「三钛」（0 基下标 8）。 */
    public static final int DEFAULT_FAMILY = 3;
    public static final int DEFAULT_TIER = 8;

    // ── 启动序列时间轴（秒，HTML T 常量逐项对应）
    public static final float T_UNLOCK = 0.18f;
    public static final float T_BLADE = 0.28f;
    public static final float T_WIPE_START = 0.28f;
    public static final float T_WIPE_END = 0.90f;
    public static final float T_ASSEMBLE = 0.32f;
    public static final float T_ASSEMBLE_END = 0.90f;
    public static final float T_TOTAL = 1.40f;

    /** 面板错峰落位目标（HTML REVEAL 常量逐项对应） */
    public static final float R_DANGER = 0.32f;
    public static final float R_CORNER = 0.36f;
    public static final float R_BRAND = 0.34f;
    public static final float R_CLOCK = 0.52f;
    public static final float R_RAILHD = 0.40f;
    public static final float R_RTRIGGER = 0.46f;
    public static final float R_SW = 0.50f;
    public static final float R_PANEL = 0.54f;
    public static final float R_LAYER = 0.64f;
    public static final float R_FOOTER = 0.70f;
    public static final float REVEAL_STEP = 0.035f;
    public static final float REVEAL_FADE = 0.18f;

    /** 条码墙 10 行宽度（HTML W 数组） */
    public static final int[] BAR_WIDTHS = {420, 360, 480, 300, 440, 380, 500, 340, 410, 460};
}
