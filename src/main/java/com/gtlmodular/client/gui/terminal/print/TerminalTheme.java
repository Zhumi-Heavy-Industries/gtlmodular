package com.gtlmodular.client.gui.terminal.print;

public final class TerminalTheme {

    private TerminalTheme() {}

    public static final int W = 560;
    public static final int H = 340;

    public static final int PAPER = 0xFFEFF1EF;
    public static final int PAPER2 = 0xFFE7EAE8;
    public static final int INK = 0xFF1F2427;
    public static final int INK_SOFT = 0xFF55605F;
    public static final int INK_FAINT = 0xFF8B9795;
    public static final int COBALT = 0xFF3A5BC2;
    public static final int RED = 0xFFB43A34;

    public static final int RULE = 0x421F2427;
    public static final int RULE_SOFT = 0x211F2427;
    public static final int CROP = 0x801F2427;
    public static final int BACKDROP = 0xFF15181A;

    public static final int CMYK_C = 0xFF2EA9DF;
    public static final int CMYK_M = 0xFFE4007C;
    public static final int CMYK_Y = 0xFFFFF200;
    public static final int CMYK_K = 0xFF1F2427;

    public static final int CH_INPUT = 0xFFFF3B30;
    public static final int CH_OUTPUT = 0xFF2F80ED;
    public static final int CH_ENERGY = 0xFFC8A018;
    public static final int CH_MAINTENANCE = 0xFF8A8A8A;
    public static final int CH_PARALLEL = 0xFF7F4FBF;
    public static final int CH_MUFFLER = 0xFFB86A18;
    public static final int CH_DATA = 0xFF1F9BA8;
    public static final int CH_OTHER = 0xFF6B7674;

    public static final int PANEL_BG = 0xFFF4F5F3;
    public static final int AMBER = 0xFFC08A2E;

    public enum Fam {
        CN,
        SERIF,
        SERIF_IT,
        MONO
    }

    public static final float[] SIZES = {
        5f, 5.5f, 6f, 6.5f, 7f, 7.5f, 8f, 9f, 12f, 13f, 14f, 15f, 16f, 18f, 19f, 23f, 26f
    };

    public static final float S_MICRO = 5f;
    public static final float S_LABEL = 6f;
    public static final float S_BODY = 6.5f;
    public static final float S_ROW = 7f;
    public static final float S_CARD = 7.5f;
    public static final float S_VALUE = 8f;
    public static final float S_CN_ROW = 9f;
    public static final float S_TITLE_OPTIONS = 18f;
    public static final float S_TITLE_MAIN = 26f;
    public static final float S_BLOCK_TITLE = 23f;

    public enum Page {

        MAIN("00", "主界面", "MAIN"),
        OPTIONS("01", "选项页", "OPTIONS"),
        REPORT("02", "报告页", "REPORT");

        public final String num;
        public final String cn;
        public final String en;

        Page(String num, String cn, String en) {
            this.num = num;
            this.cn = cn;
            this.en = en;
        }
    }

    // ── 字体回退顺序里的文件（Windows 本机 = 与设计稿同一套字）
    public static final String[] CN_FONTS = {
        "C:/Windows/Fonts/STSONG.TTF", // 华文宋体：设计稿浏览器实际回退到的中文衬线
        "C:/Windows/Fonts/simsun.ttc",
    };
    public static final String[] SERIF_FONTS = {
        "C:/Windows/Fonts/georgia.ttf", "C:/Windows/Fonts/times.ttf",
    };
    public static final String[] SERIF_IT_FONTS = {
        "C:/Windows/Fonts/georgiai.ttf", "C:/Windows/Fonts/timesi.ttf",
    };
    public static final String[] MONO_FONTS = {
        "C:/Windows/Fonts/consola.ttf", "C:/Windows/Fonts/cour.ttf",
    };
}
