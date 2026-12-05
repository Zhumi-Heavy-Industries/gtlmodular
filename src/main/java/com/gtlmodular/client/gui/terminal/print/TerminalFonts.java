package com.gtlmodular.client.gui.terminal.print;

import com.gtlmodular.GTLModular;
import com.gtlmodular.client.gui.terminal.print.TerminalTheme.Fam;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;

/**
 * 终端文字管线：全部走 Minecraft 内置字体（{@link Font}）。
 *
 * <p>历史版本为了复刻网页设计稿的 STSong / Georgia / Consolas，用 AWT 把系统 TTF 烘成
 * ARGB 小贴图再逐 texel 1:1 blit。那条路在真实窗口缩放下会被二次采样，整屏发虚，
 * 而且贴图数量随字号/颜色/文本爆炸。
 *
 * <p>现在统一交给原版字体渲染（{@code GuiGraphics.drawString}），清晰度交给 ModernFix；
 * 设计字号按「原版 9px 行高 = 1em」换算：{@code scale = size / 9}。
 *
 * <p>约定：所有公开 API 的 {@code y} 都是<b>行顶</b>（原版 {@code drawString} 的 y 语义），
 * {@code size} 是设计稿 px 字号；宽度一律用 {@code Font.width(...) × scale}，
 * 绘制与度量同源，右对齐/居中不会再错位。
 */
public final class TerminalFonts {

    private TerminalFonts() {}

    /** 原版字体的逻辑行高（1 倍缩放时的 em 高度）。 */
    private static final float UNIT = 9f;

    /**
     * 纸张当前的整体缩放（{@code TerminalScreen.scale}，最小窗口时 &lt; 1）。
     * 现在只用于 {@link TerminalIcons} 的图标按物理像素烘焙；文字已不再依赖它。
     */
    private static float sheetScale = 1f;

    /** 由渲染入口每帧同步；缺省 1。 */
    public static void setSheetScale(float s) {
        sheetScale = (s > 0f && s < 8f) ? s : 1f;
    }

    /** 每个设计像素对应的物理像素数（GUI 缩放 × 纸张缩放），供图标烘焙使用。 */
    public static float deviceScale() {
        float gs = Math.max(1f, Math.min(4f, (float) Minecraft.getInstance().getWindow().getGuiScale()));
        return gs * sheetScale;
    }

    private static Font mcFont() {
        return Minecraft.getInstance().font;
    }

    /** 设计字号 → 原版字体缩放（原版行高 9px = 1em）。 */
    private static float scaleOf(float size) {
        return Math.max(1f, size) / UNIT;
    }

    private static boolean shaderWarned;

    /**
     * 其它渲染路径（AWT 图标烘焙等）可能残留非白 shaderColor，原版字体会被整体染色，
     * 画字前复位一次。
     */
    private static void ensureWhiteShaderColor() {
        float[] sc = com.mojang.blaze3d.systems.RenderSystem.getShaderColor();
        if (sc[0] < 0.99f || sc[1] < 0.99f || sc[2] < 0.99f || sc[3] < 0.99f) {
            if (!shaderWarned) {
                shaderWarned = true;
                GTLModular.LOGGER.warn("[TerminalFonts] 画字前残留 shaderColor={}, {}, {}, {}，已复位为白",
                        sc[0], sc[1], sc[2], sc[3]);
            }
            com.mojang.blaze3d.systems.RenderSystem.setShaderColor(1f, 1f, 1f, 1f);
        }
    }

    /**
     * 原版字体单次绘制：{@code y} = 行顶，{@code size} = 设计字号。
     *
     * <p>加粗用「同串偏移 1 个字体像素再画一遍」，与原版 {@code §l} 的描红宽度一致；
     * 不做额外顶点/光照偏移。
     */
    private static void drawVanilla(GuiGraphics g, String text, float x, float y,
                                    float size, int color, boolean bold) {
        if (text == null || text.isEmpty()) return;
        Font font = mcFont();
        if (font == null) return;
        ensureWhiteShaderColor();
        float s = scaleOf(size);
        g.pose().pushPose();
        try {
            g.pose().translate(x, y, 0f);
            g.pose().scale(s, s, 1f);
            g.drawString(font, text, 0, 0, color, false);
            if (bold) {
                g.drawString(font, text, 1, 0, color, false);
            }
        } finally {
            g.pose().popPose();
        }
    }

    // ────────────────────────────── 文本绘制

    /** 普通绘制；{@code y} 就是设计稿里的文字行顶。 */
    public static void draw(GuiGraphics g, Fam fam, float size, String text, float x, float y, int color) {
        drawVanilla(g, text, x, y, size, color, false);
    }

    /** 墨色文字：原版字体路径，与 {@link #draw} 同一条管线（保留方法名给旧调用点）。 */
    public static void drawInkMc(GuiGraphics g, Fam fam, float size, String text,
                                 float x, float y, int color) {
        drawVanilla(g, text, x, y, size, color, false);
    }

    /** 带字距绘制（设计稿 63 处 letter-spacing）：逐字 advance 后追加字距。 */
    public static void drawTracked(GuiGraphics g, Fam fam, float size, String text,
                                   float x, float y, float tracking, int color) {
        drawTrackedRun(g, size, text, x, y, tracking, color, false);
    }

    private static void drawTrackedRun(GuiGraphics g, float size, String text,
                                       float x, float y, float tracking, int color, boolean bold) {
        if (text == null || text.isEmpty()) return;
        Font font = mcFont();
        if (font == null) return;
        if (tracking == 0f) {
            // 无字距时整串一次提交，省掉逐字 pushPose/popPose。
            drawVanilla(g, text, x, y, size, color, bold);
            return;
        }
        float s = scaleOf(size);
        float cx = x;
        int i = 0;
        while (i < text.length()) {
            int cp = text.codePointAt(i);
            String ch = new String(Character.toChars(cp));
            drawVanilla(g, ch, cx, y, size, color, bold);
            cx += font.width(ch) * s + tracking;
            i += Character.charCount(cp);
        }
    }

    /** 居中绘制（按实际字宽）。 */
    public static void drawCentered(GuiGraphics g, Fam fam, float size, String text,
                                    float centerX, float y, int color) {
        draw(g, fam, size, text, centerX - width(fam, size, text) / 2f, y, color);
    }

    /** 混排居中（原版字体自带 CJK 回退，混排与单字体同路径）。 */
    public static void drawCenteredMixed(GuiGraphics g, Fam fam, float size, String text,
                                         float centerX, float y, int color) {
        drawMixed(g, fam, size, text, centerX - mixedWidth(fam, size, text, 0f) / 2f, y, 0f, color);
    }

    /** 混排右对齐。 */
    public static void drawRightMixed(GuiGraphics g, Fam fam, float size, String text,
                                      float rightX, float y, int color) {
        drawMixed(g, fam, size, text, rightX - mixedWidth(fam, size, text, 0f), y, 0f, color);
    }

    /** 右对齐绘制。 */
    public static void drawRight(GuiGraphics g, Fam fam, float size, String text,
                                 float rightX, float y, int color) {
        draw(g, fam, size, text, rightX - width(fam, size, text), y, color);
    }

    /** 竖排（writing-mode: vertical-rl），逐字下移。 */
    public static void drawVertical(GuiGraphics g, Fam fam, float size, String text,
                                    float x, float y, float tracking, int color) {
        if (text == null || text.isEmpty()) return;
        Font font = mcFont();
        if (font == null) return;
        float s = scaleOf(size);
        float cy = y;
        int i = 0;
        while (i < text.length()) {
            int cp = text.codePointAt(i);
            String ch = new String(Character.toChars(cp));
            drawVanilla(g, ch, x, cy, size, color, false);
            cy += font.width(ch) * s + tracking;
            i += Character.charCount(cp);
        }
    }

    /** 套印式加粗：同一行偏移 0.45px 再画一遍（设计稿的双打/600 字重的等价做法）。 */
    public static void drawHeavy(GuiGraphics g, Fam fam, float size, String text,
                                 float x, float y, int color) {
        draw(g, fam, size, text, x, y, color);
        draw(g, fam, size, text, x + 0.45f, y, color);
    }

    /**
     * 空心描边文字（SVG text stroke 的等价实现）。
     *
     * <p>原版字体没有轮廓 API，这里用四向偏移 + 正文叠出略粗的描边观感；
     * 终端里的用例都是低透明度水印，重点是可读而非精确空心。
     */
    public static void drawOutlined(GuiGraphics g, Fam fam, float size, String text,
                                    float x, float y, int color, float stroke) {
        if (text == null || text.isEmpty()) return;
        float s = Math.max(0.6f, stroke);
        drawVanilla(g, text, x - s, y, size, color, false);
        drawVanilla(g, text, x + s, y, size, color, false);
        drawVanilla(g, text, x, y - s, size, color, false);
        drawVanilla(g, text, x, y + s, size, color, false);
        drawVanilla(g, text, x, y, size, color, false);
    }

    public static boolean isCjk(int cp) {
        return cp >= 0x2E80 && cp <= 0x9FFF
                || cp >= 0xF900 && cp <= 0xFAFF
                || cp >= 0xFF01 && cp <= 0xFF60
                || cp >= 0x3000 && cp <= 0x303F;
    }

    /**
     * 混排绘制：原版字体本身就会把 CJK 回退到内置中文页，{@code fam} 只用于保持调用方签名。
     */
    public static void drawMixed(GuiGraphics g, Fam fam, float size, String text,
                                 float x, float y, float tracking, int color) {
        drawMixedRun(g, size, text, x, y, tracking, color, false);
    }

    /** v3 全屏终端用：保留 CJK 回退族参数（原版字体自动回退，忽略）。 */
    public static void drawMixed(GuiGraphics g, Fam fam, float size, String text,
                                 float x, float y, float tracking, int color, Fam cjkFam) {
        drawMixedRun(g, size, text, x, y, tracking, color, false);
    }

    private static void drawMixedRun(GuiGraphics g, float size, String text,
                                     float x, float y, float tracking, int color, boolean bold) {
        drawTrackedRun(g, size, text, x, y, tracking, color, bold);
    }

    public static float mixedWidth(Fam fam, float size, String text, float tracking) {
        return trackedWidth(fam, size, text, tracking);
    }

    /** v3 全屏终端用：CJK 回退族参数已忽略（原版字体单字体回退）。 */
    public static float mixedWidth(Fam fam, float size, String text, float tracking, Fam cjkFam) {
        return trackedWidth(fam, size, text, tracking);
    }

    /**
     * 混排 + 加粗：原版字体路径用「同串偏移 1 字体像素再画一遍」实现。
     */
    public static void drawMixedHeavy(GuiGraphics g, Fam fam, float size, String text,
                                      float x, float y, float tracking, int color) {
        drawMixedRun(g, size, text, x, y, tracking, color, true);
    }

    /** v3 全屏终端用：加粗混排 + 指定 CJK 回退族（忽略回退族）。 */
    public static void drawMixedHeavy(GuiGraphics g, Fam fam, float size, String text,
                                      float x, float y, float tracking, int color, Fam cjkFam) {
        drawMixedRun(g, size, text, x, y, tracking, color, true);
    }

    // ────────────────────────────── 度量

    public static float width(Fam fam, float size, String text) {
        if (text == null || text.isEmpty()) return 0f;
        Font font = mcFont();
        return font == null ? 0f : font.width(text) * scaleOf(size);
    }

    public static float trackedWidth(Fam fam, float size, String text, float tracking) {
        if (text == null || text.isEmpty()) return 0f;
        Font font = mcFont();
        if (font == null) return 0f;
        float s = scaleOf(size);
        float w = 0f;
        int i = 0;
        while (i < text.length()) {
            int cp = text.codePointAt(i);
            w += font.width(new String(Character.toChars(cp))) * s + tracking;
            i += Character.charCount(cp);
        }
        return w - tracking;
    }

    /** 按宽度截断（超出加 …），单次扫描。 */
    public static String clip(Fam fam, float size, String text, float maxWidth) {
        if (text == null || text.isEmpty()) return "";
        Font font = mcFont();
        if (font == null) return text;
        float s = scaleOf(size);
        float ellipsisWidth = font.width("…") * s;
        StringBuilder out = new StringBuilder(Math.min(text.length(), 64));
        float used = 0f;
        boolean clipped = false;
        for (int i = 0; i < text.length();) {
            int cp = text.codePointAt(i);
            float advance = font.width(new String(Character.toChars(cp))) * s;
            if (used + advance + ellipsisWidth > maxWidth) {
                clipped = true;
                break;
            }
            out.appendCodePoint(cp);
            used += advance;
            i += Character.charCount(cp);
        }
        if (!clipped) return text;
        return out.append('…').toString();
    }

    // ────────────────────────────── 兼容入口

    /** 现在只有一个原版字体，{@code fam} / {@code size} 不再参与选择。 */
    public static Font of(Fam fam, float size) {
        return mcFont();
    }

    /** AWT 路径已移除，文字永远走原版字体，不再需要黑底按钮的兜底配色。 */
    public static boolean awtFailed() {
        return false;
    }
}
