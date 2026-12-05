package com.gtlmodular.client.gui.terminal.print;

import java.io.File;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.util.HashMap;
import java.util.Map;

import org.lwjgl.stb.STBTTFontinfo;
import org.lwjgl.stb.STBTruetype;

import com.gtlmodular.GTLModular;
import com.gtlmodular.client.gui.terminal.print.TerminalTheme.Fam;
import com.mojang.blaze3d.font.TrueTypeGlyphProvider;
import com.mojang.blaze3d.platform.TextureUtil;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.font.FontSet;
import net.minecraft.resources.ResourceLocation;

/**
 * 终端字体管线：把 TTF 直接烘成 {@link FontSet}（不经过资源包 font json），按「字体族 + 设计字号」缓存。
 *
 * <p>设计稿用的是浏览器里的一套字：中文落到 STSong（华文宋体）、拉丁衬线是 Georgia、等宽是 Consolas。
 * Minecraft 没有字号参数，所以每个设计字号单独烘一个 FontSet —— 这也是 5/6px 微标能清晰的前提。
 *
 * <p>字体来源优先级：本机 Windows 字体（与设计稿像素级同源）→ 模组内置 OFL 子集 → 原版字体兜底。
 */
public final class TerminalFonts {

    private TerminalFonts() {}

    private static final Map<Long, Font> CACHE = new HashMap<>();
    private static final Map<String, java.nio.ByteBuffer> TTF = new HashMap<>();
    private static final Map<String, FontSet> SETS = new HashMap<>();
    private static final Map<Font, FontSet> FONT_SETS = new java.util.IdentityHashMap<>();
    private static boolean logged;

    // ── AWT 直绘：MC 的 TTF 图集是单通道，某些渲染路径会把字形当黑色纹理，
    //    导致白字/钴蓝字全变黑。这里直接用系统 TTF 烘成 ARGB 小贴图再 blit，
    //    颜色、字形都与设计稿一致；按 (族,字号,颜色,文本) 缓存，LRU 512。
    private record Key(Fam fam, int sizeQ, int color, String text, boolean bold) {}
    private static final class Tex {
        final ResourceLocation rl; final int w, h, tw, th;
        /** 描边贴图四周的留白（设计像素）：blit 时要往回退这么多，调用方传的坐标才是字形盒左上。 */
        final int pad;
        Tex(ResourceLocation rl, int w, int h, int tw, int th) { this(rl, w, h, tw, th, 0); }
        Tex(ResourceLocation rl, int w, int h, int tw, int th, int pad) {
            this.rl = rl; this.w = w; this.h = h; this.tw = tw; this.th = th; this.pad = pad;
        }
    }
    private static final Map<Key, Tex> TEX = new java.util.LinkedHashMap<>(128, 0.75f, true);
    private static final Map<Fam, java.awt.Font> AWTF = new java.util.EnumMap<>(Fam.class);
    private static final Map<Fam, java.awt.Font> AWTF_BOLD = new java.util.EnumMap<>(Fam.class);
    private record OKey(Fam fam, int px, int color, String text, int strokeQ) {}
    private static final Map<OKey, Tex> OTEX = new java.util.LinkedHashMap<>(64, 0.75f, true);
    private static int texSeq;
    private static java.awt.image.BufferedImage probeImg;
    private static java.awt.Graphics2D probeG;
    private record WKey(Fam fam, int px, String text, boolean bold) {}
    private static final Map<WKey, Float> AW = new java.util.LinkedHashMap<>(256, 0.75f, true) {
        @Override protected boolean removeEldestEntry(Map.Entry<WKey, Float> eldest) {
            return size() > 4096;
        }
    };

    /**
     * 纸张当前的整体缩放（{@code TerminalScreen.scale}，最小窗口时 &lt; 1）。
     *
     * <p>文字最终落在屏幕上的物理尺寸 = 设计字号 × GUI 缩放 × 纸张缩放。
     * 只按 GUI 缩放烘焙时，窗口不够大（纸张被缩到 0.8 左右）就会把已烘好的字形
     * 再缩采样一次，整屏字看着发糊。这里把纸张缩放也算进超采样倍率，做到 1:1 上屏。</p>
     */
    private static float sheetScale = 1f;

    /** 由 {@code TerminalScreen.render} 每帧同步；缺省 1 表示不额外超采样。 */
    public static void setSheetScale(float s) {
        sheetScale = (s > 0f && s < 8f) ? s : 1f;
    }

    /** 每个设计像素对应的物理像素数（可能是小数：GUI 缩放 × 纸张缩放）。 */
    public static float deviceScale() {
        float gs = Math.max(1f, Math.min(4f, (float) Minecraft.getInstance().getWindow().getGuiScale()));
        return gs * sheetScale;
    }

    /** 每个「设计像素」对应多少物理像素：GUI 缩放 × 纸张缩放，取整到 1..8。 */
    private static int pixelRatio() {
        float gs = Math.max(1f, Math.min(4f, (float) Minecraft.getInstance().getWindow().getGuiScale()));
        return Math.max(1, Math.min(8, Math.round(gs * sheetScale)));
    }

    private static java.awt.Font awtFont(Fam fam, int px) {
        java.awt.Font base = AWTF.get(fam);
        if (base == null) {
            String file = pickFile(fam);
            if (file == null) return null;
            try {
                base = java.awt.Font.createFont(java.awt.Font.TRUETYPE_FONT, new java.io.File(file));
            } catch (Throwable t) {
                return null;
            }
            AWTF.put(fam, base);
        }
        return base.deriveFont((float) px);
    }

    /**
     * 加粗字重：STXIHEI 没有粗体面，{@code deriveFont(BOLD)} 会走 Java2D 的合成粗体
     * （同一字形偏移叠印），11px 屏上就是「发虚 + 重影」。这里优先换一份真实粗体文件。
     */
    private static java.awt.Font awtBoldFont(Fam fam, int px) {
        java.awt.Font base = AWTF_BOLD.get(fam);
        if (base == null) {
            String file = pickBoldFile(fam);
            if (file != null) {
                try {
                    base = java.awt.Font.createFont(java.awt.Font.TRUETYPE_FONT, new java.io.File(file));
                    AWTF_BOLD.put(fam, base);
                } catch (Throwable ignored) {
                }
            }
        }
        if (base == null) {
            java.awt.Font regular = awtFont(fam, px);
            return regular == null ? null : regular.deriveFont(java.awt.Font.BOLD);
        }
        return base.deriveFont((float) px);
    }

    private static String pickBoldFile(Fam fam) {
        String[] candidates = switch (fam) {
            case SANS -> new String[]{"C:/Windows/Fonts/Dengb.ttf", "C:/Windows/Fonts/simhei.ttf"};
            case MONO -> new String[]{"C:/Windows/Fonts/consolab.ttf", "C:/Windows/Fonts/courbd.ttf"};
            case SERIF -> new String[]{"C:/Windows/Fonts/georgiab.ttf", "C:/Windows/Fonts/timesbd.ttf"};
            case CN -> new String[]{"C:/Windows/Fonts/simsun.ttc"};
            case DISPLAY -> TerminalTheme.DISPLAY_FONTS;
            case DISPLAY_LIGHT -> new String[]{"C:/Windows/Fonts/Dengb.ttf", "C:/Windows/Fonts/simhei.ttf"};
            case SERIF_IT -> new String[]{"C:/Windows/Fonts/georgiab.ttf", "C:/Windows/Fonts/timesbd.ttf"};
        };
        for (String path : candidates) {
            if (!new File(path).isFile()) continue;
            if (path.toLowerCase().endsWith(".ttc")) continue;
            return path;
        }
        return null;
    }

    /** AWT 实际字宽（设计像素）；AWT 不可用时返回 -1。排版必须与绘制同源。 */
    private static float awtWidth(Fam fam, float size, String text) {
        return awtWidth(fam, size, text, false);
    }

    private static float awtWidth(Fam fam, float size, String text, boolean bold) {
        if (text == null || text.isEmpty()) return 0f;
        int k = pixelRatio();
        int px = Math.max(2, Math.round(size * k));
        WKey wkey = new WKey(fam, px, text, bold);
        Float cached = AW.get(wkey);
        if (cached != null) return cached;
        java.awt.Font af = bold ? awtBoldFont(fam, px) : awtFont(fam, px);
        if (af == null) return -1f;
        try {
            if (probeG == null) {
                probeImg = new java.awt.image.BufferedImage(1, 1, java.awt.image.BufferedImage.TYPE_INT_ARGB);
                probeG = probeImg.createGraphics();
            }
            probeG.setFont(af);
            float w = probeG.getFontMetrics().stringWidth(text) / (float) k;
            AW.put(wkey, w);
            return w;
        } catch (Throwable t) {
            return -1f;
        }
    }

    // 绕过 ModernUI：它的 mixin 接管了 Font.drawInBatch / StringSplitter。
    // 这里直接反射调用原版私有的 renderText 与包私有的 getFontSet，用我们自己的 FontSet 绘制/量宽。
    private static java.lang.reflect.Method RENDER_TEXT;
    private static java.lang.reflect.Method GET_FONT_SET;

    static {
        for (java.lang.reflect.Method m : Font.class.getDeclaredMethods()) {
            Class<?>[] p = m.getParameterTypes();
            if (m.getReturnType() == float.class && p.length == 10
                    && p[0] == String.class && p[5] == org.joml.Matrix4f.class
                    && p[6] == net.minecraft.client.renderer.MultiBufferSource.class
                    && p[7] == Font.DisplayMode.class) {
                try {
                    m.setAccessible(true);
                    RENDER_TEXT = m;
                } catch (Throwable ignored) {
                }
            }
            if (p.length == 1 && p[0] == ResourceLocation.class
                    && m.getReturnType() == FontSet.class) {
                try {
                    m.setAccessible(true);
                    GET_FONT_SET = m;
                } catch (Throwable ignored) {
                }
            }
        }
    }

    private static boolean colorWarned;
    private static boolean awtLogged;
    /** 临时诊断：页框文字整组不显示，先确认落点与姿态（确认后移除）。 */
    private static boolean diagLogged;
    private static boolean awtFailed;

    private static void rawDraw(GuiGraphics g, Fam fam, float size, String text, float x, float y, int color) {
        rawDrawBold(g, fam, size, text, x, y, color, false);
    }

    /** bold=true 走真字重（AWT BOLD）单次绘制，不再叠印两遍。 */
    private static void rawDrawBold(GuiGraphics g, Fam fam, float size, String text,
                                    float x, float y, int color, boolean bold) {
        if (text.isEmpty()) return;
        // ★ 不再把墨色单独踢到 MC 字体路径。
        //
        // 旧逻辑是「0x1F2427 走 MC 字体省贴图」，但 MC 的 drawString 与 AWT 烘焙贴图
        // 的垂直基准不同，同一条基线上会得出不同的字形位置：于是「配置 [0/8]」
        // 「[00] 主界面」「复制全部」这些同行里，墨色字与钴蓝/灰字总是错开几个像素。
        // 现在统一走 AWT（同一份 ascent+descent 贴图、同一个 y = 字形顶），从根上消除错位。
        if (drawAwt(g, fam, size, text, x, y, color, bold)) return;
        // 兜底：AWT 不可用时才走原版 Font
        rawDrawMc(g, of(fam, size), text, x, y, size, color);
    }

    /** AWT 路径是否已经失败（用于黑底按钮的兜底配色）。 */
    public static boolean awtFailed() {
        return awtFailed;
    }

    private static boolean shaderWarned;

    private static void ensureWhiteShaderColor() {
        float[] sc = com.mojang.blaze3d.systems.RenderSystem.getShaderColor();
        if (sc[0] < 0.99f || sc[1] < 0.99f || sc[2] < 0.99f || sc[3] < 0.99f) {
            if (!shaderWarned) {
                shaderWarned = true;
                GTLModular.LOGGER.warn("[TerminalFonts] AWT 前残留 shaderColor={}, {}, {}, {}，已复位为白",
                        sc[0], sc[1], sc[2], sc[3]);
            }
            com.mojang.blaze3d.systems.RenderSystem.setShaderColor(1f, 1f, 1f, 1f);
        }
    }

    /** 用 AWT 烘一张小贴图再 blit，彻底绕开 MC 图集的颜色问题。 */
    private static boolean drawAwt(GuiGraphics g, Fam fam, float size, String text, float x, float y, int color) {
        return drawAwt(g, fam, size, text, x, y, color, false);
    }

    private static boolean drawAwt(GuiGraphics g, Fam fam, float size, String text, float x, float y, int color, boolean bold) {
        try {
            ensureWhiteShaderColor();
            int k = pixelRatio();
            int px = Math.max(2, Math.round(size * k));
            Key key = new Key(fam, px, color, text, bold);
            Tex tex = TEX.get(key);
            if (tex == null) {
                java.awt.Font base = AWTF.get(fam);
                if (base == null) {
                    String file = pickFile(fam);
                    if (file == null) {
                        return false; // 该字族缺文件时只回退该族，不影响其它文字
                    }
                    base = java.awt.Font.createFont(java.awt.Font.TRUETYPE_FONT, new java.io.File(file));
                    AWTF.put(fam, base);
                }
                java.awt.Font af = bold ? awtBoldFont(fam, px) : base.deriveFont((float) px);
                if (af == null) return false;
                java.awt.image.BufferedImage probe = new java.awt.image.BufferedImage(1, 1,
                        java.awt.image.BufferedImage.TYPE_INT_ARGB);
                java.awt.Graphics2D pg = probe.createGraphics();
                pg.setFont(af);
                java.awt.FontMetrics fm = pg.getFontMetrics();
                int tw = Math.max(1, fm.stringWidth(text) + 2);
                // 只用 ascent+descent，去掉行距 leading：贴图 top 才等于 CSS top
                int th = Math.max(1, fm.getAscent() + fm.getDescent());
                pg.dispose();

                // 纹理尺寸取 pixelRatio 的整数倍，blit 到设计像素时正好 1:1，避免非整数缩放发糊
                int outW = Math.max(1, (tw + k - 1) / k);
                int outH = Math.max(1, (th + k - 1) / k);
                int finalW = outW * k;
                int finalH = outH * k;
                java.awt.image.BufferedImage img = new java.awt.image.BufferedImage(finalW, finalH,
                        java.awt.image.BufferedImage.TYPE_INT_ARGB);
                java.awt.Graphics2D g2 = img.createGraphics();
                g2.setRenderingHint(java.awt.RenderingHints.KEY_TEXT_ANTIALIASING,
                        java.awt.RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
                g2.setRenderingHint(java.awt.RenderingHints.KEY_FRACTIONALMETRICS,
                        java.awt.RenderingHints.VALUE_FRACTIONALMETRICS_ON);
                g2.setFont(af);
                g2.setColor(new java.awt.Color(color, true));
                g2.drawString(text, 1, Math.round(fm.getAscent()));
                g2.dispose();

                com.mojang.blaze3d.platform.NativeImage ni =
                        new com.mojang.blaze3d.platform.NativeImage(
                                com.mojang.blaze3d.platform.NativeImage.Format.RGBA, finalW, finalH, false);
                // 批量取 ARGB，避免逐像素 getRGB 的色彩模型转换（首帧主要开销之一）
                int[] argbPixels = ((java.awt.image.DataBufferInt)
                        img.getRaster().getDataBuffer()).getData();
                int idx = 0;
                for (int yy = 0; yy < finalH; yy++) {
                    for (int xx = 0; xx < finalW; xx++) {
                        int argb = argbPixels[idx++];
                        int a = (argb >>> 24) & 0xFF;
                        int r = (argb >>> 16) & 0xFF;
                        int gg = (argb >>> 8) & 0xFF;
                        int b = argb & 0xFF;
                        ni.setPixelRGBA(xx, yy, (a << 24) | (b << 16) | (gg << 8) | r);
                    }
                }
                net.minecraft.client.renderer.texture.DynamicTexture dyn =
                        new net.minecraft.client.renderer.texture.DynamicTexture(ni);
                // 必须关掉双线性：DynamicTexture 默认 blur=true，文字贴图被线性采样后
                // 笔画边缘会被抹成半灰，1:1 上屏也发糊（这是"字体模糊"的主因）。
                dyn.setFilter(false, false);
                ResourceLocation rl = Minecraft.getInstance().getTextureManager()
                        .register("gtl_term_" + (texSeq++), dyn);
                tex = new Tex(rl, outW, outH, finalW, finalH);
                if (TEX.size() > 2048) {
                    var it = TEX.entrySet().iterator();
                    if (it.hasNext()) {
                        Tex old = it.next().getValue();
                        it.remove();
                        Minecraft.getInstance().getTextureManager().release(old.rl);
                    }
                }
                TEX.put(key, tex);
                if (!awtLogged) {
                    awtLogged = true;
                    GTLModular.LOGGER.info("[TerminalFonts] AWT 文字就绪：{} {}px texture {}x{}", fam, px, tw, th);
                }
            }
            // 落点吸附到「设备像素」栅格：布局用设计像素，若直接 round 到设计像素，
            // 在 3 倍 GUI 缩放下落点只会以 3 个物理像素为步长跳动，字符间距忽宽忽窄；
            // 把小数部分交给 pose，落点就能精确到 1 个物理像素。
            float e = deviceScale();
            float ax = Math.round(x * e) / e;
            float ay = Math.round(y * e) / e;
            int dx = (int) Math.floor(ax), dy = (int) Math.floor(ay);
            float fx = ax - dx, fy = ay - dy;
            if (!diagLogged && text.indexOf('鲸') >= 0) {
                diagLogged = true;
                var m = g.pose().last().pose();
                GTLModular.LOGGER.info(
                        "[TermFontsDiag] text={} 落点=({},{}) 设计尺寸={}x{} 烘焙贴图={}x{} "
                                + "guiScale={} 纸张缩放={} 物理倍率={} 取整倍率={} 过滤=NEAREST 姿态平移=({},{})",
                        text, dx, dy, tex.w, tex.h, tex.tw, tex.th,
                        Minecraft.getInstance().getWindow().getGuiScale(), sheetScale,
                        Math.round(deviceScale() * 100f) / 100f, pixelRatio(),
                        Math.round(m.m30() * 100f) / 100f, Math.round(m.m31() * 100f) / 100f);
            }
            boolean nudged = fx != 0f || fy != 0f;
            if (nudged) {
                g.pose().pushPose();
                g.pose().translate(fx, fy, 0f);
            }
            try {
                g.blit(tex.rl, dx, dy, tex.w, tex.h, 0f, 0f, tex.tw, tex.th, tex.tw, tex.th);
            } finally {
                if (nudged) g.pose().popPose();
            }
            return true;
        } catch (Throwable t) {
            awtFailed = true;
            if (!colorWarned) {
                colorWarned = true;
                GTLModular.LOGGER.warn("[TerminalFonts] AWT 文字失败，回退 MC 字体: {}", t.toString());
            }
            return false;
        }
    }

    /** 空心描边文字（SVG text stroke 的等价实现）：只用字形轮廓 + 描边，不填充。 */
    public static void drawOutlined(GuiGraphics g, Fam fam, float size, String text,
                                    float x, float y, int color, float stroke) {
        if (text == null || text.isEmpty()) return;
        try {
            ensureWhiteShaderColor();
            // 超大字号（镜像 N 900）只按 1x 烘：opacity 0.06 的水印，放大不影响观感，
            // 但能把 729px 的轮廓贴图降到 243px，首帧少几十毫秒。
            int k = size >= 150f ? 1 : pixelRatio();
            int px = Math.max(2, Math.round(size * k));
            int strokeQ = Math.max(1, Math.round(stroke * k * 10f));
            OKey key = new OKey(fam, px, color, text, strokeQ);
            Tex tex = OTEX.get(key);
            if (tex == null) {
                java.awt.Font af = awtFont(fam, px);
                if (af == null) {
                    drawAwt(g, fam, size, text, x, y, color);
                    return;
                }
                java.awt.font.FontRenderContext frc =
                        new java.awt.font.FontRenderContext(null, true, true);
                java.awt.font.GlyphVector gv = af.createGlyphVector(frc, text);
                java.awt.Shape shape = gv.getOutline();
                java.awt.geom.Rectangle2D b = shape.getBounds2D();
                float sw = Math.max(0.6f, stroke * k);
                int pad = (int) Math.ceil(sw) + 2;
                int tw = Math.max(1, (int) Math.ceil(b.getWidth()) + pad * 2);
                int th = Math.max(1, (int) Math.ceil(b.getHeight()) + pad * 2);
                // 纹理尺寸取 pixelRatio 的整数倍，blit 到设计像素时正好 1:1，避免非整数缩放发糊
                int outW = Math.max(1, (tw + k - 1) / k);
                int outH = Math.max(1, (th + k - 1) / k);
                int finalW = outW * k;
                int finalH = outH * k;
                java.awt.image.BufferedImage img = new java.awt.image.BufferedImage(finalW, finalH,
                        java.awt.image.BufferedImage.TYPE_INT_ARGB);
                java.awt.Graphics2D g2 = img.createGraphics();
                g2.setRenderingHint(java.awt.RenderingHints.KEY_ANTIALIASING,
                        java.awt.RenderingHints.VALUE_ANTIALIAS_ON);
                g2.translate(pad - b.getX(), pad - b.getY());
                g2.setColor(new java.awt.Color(color, true));
                g2.setStroke(new java.awt.BasicStroke(sw));
                g2.draw(shape);
                g2.dispose();
                int[] argb = ((java.awt.image.DataBufferInt) img.getRaster().getDataBuffer()).getData();
                com.mojang.blaze3d.platform.NativeImage ni =
                        new com.mojang.blaze3d.platform.NativeImage(
                                com.mojang.blaze3d.platform.NativeImage.Format.RGBA, finalW, finalH, false);
                int idx = 0;
                // 必须按贴图真实尺寸 finalW×finalH 遍历：图像是按 finalW 定宽分配的行序，
                // 用 tw×th 遍历会错行（tw 与 finalW 差 k-1 时整张斜切）。
                for (int yy = 0; yy < finalH; yy++) {
                    for (int xx = 0; xx < finalW; xx++) {
                        int c = argb[idx++];
                        int a = (c >>> 24) & 0xFF, r = (c >>> 16) & 0xFF, gg = (c >>> 8) & 0xFF, bb = c & 0xFF;
                        ni.setPixelRGBA(xx, yy, (a << 24) | (bb << 16) | (gg << 8) | r);
                    }
                }
                net.minecraft.client.renderer.texture.DynamicTexture dyn =
                        new net.minecraft.client.renderer.texture.DynamicTexture(ni);
                dyn.setFilter(false, false); // 同 drawAwt：描边更要保持硬边，否则轮廓糊成一团
                ResourceLocation rl = Minecraft.getInstance().getTextureManager()
                        .register("gtl_term_outline_" + (texSeq++), dyn);
                // pad 以「设计像素」记：贴图在烘焙时按 k 倍超采样，pad 也要除以 k 才能退回字形盒左上
                tex = new Tex(rl, outW, outH, finalW, finalH, Math.round(pad / (float) k));
                OTEX.put(key, tex);
            }
            float oe = deviceScale();
            float oax = Math.round(x * oe) / oe - tex.pad;
            float oay = Math.round(y * oe) / oe - tex.pad;
            int odx = (int) Math.floor(oax), ody = (int) Math.floor(oay);
            float ofx = oax - odx, ofy = oay - ody;
            boolean onudged = ofx != 0f || ofy != 0f;
            if (onudged) {
                g.pose().pushPose();
                g.pose().translate(ofx, ofy, 0f);
            }
            try {
                g.blit(tex.rl, odx, ody, tex.w, tex.h, 0f, 0f, tex.tw, tex.th, tex.tw, tex.th);
            } finally {
                if (onudged) g.pose().popPose();
            }
        } catch (Throwable t) {
            drawAwt(g, fam, size, text, x, y, color);
        }
    }

    /**
     * 原反射路径：仅在 AWT 不可用时兜底。
     *
     * <p>不再做基线补偿。{@code drawString} 的 {@code y} 是基线，字形本来就画在基线以上，
     * 而本项目语义是「{@code y} = 字形顶」；两条路径不可能完全一致，
     * 所以正常渲染一律走 AWT，这里只是「字不能丢」的最后一道防线。</p>
     */
    private static void rawDrawMc(GuiGraphics g, Font font, String text, float x, float y, float size, int color) {
        if (text.isEmpty()) return;
        float[] sc = com.mojang.blaze3d.systems.RenderSystem.getShaderColor();
        if (sc[0] < 0.99f || sc[1] < 0.99f || sc[2] < 0.99f || sc[3] < 0.99f) {
            com.mojang.blaze3d.systems.RenderSystem.setShaderColor(1f, 1f, 1f, 1f);
        }
        if (RENDER_TEXT != null) {
            try {
                RENDER_TEXT.invoke(font, text, x, y, color, false,
                        g.pose().last().pose(), g.bufferSource(), Font.DisplayMode.NORMAL, 0xF000F0, 0);
                return;
            } catch (Throwable ignored) {
            }
        }
        g.drawString(font, text, x, y, color, false);
    }

    private static FontSet setOf(Font font) {
        if (font == null) return null;
        FontSet cached = FONT_SETS.get(font);
        if (cached != null) return cached;
        if (GET_FONT_SET != null) {
            try {
                Object set = GET_FONT_SET.invoke(font, new ResourceLocation("minecraft", "default"));
                if (set instanceof FontSet fs) {
                    FONT_SETS.put(font, fs);
                    return fs;
                }
            } catch (Throwable ignored) {
            }
        }
        return null;
    }

    /** 字宽：优先走自己 FontSet 的字形 advance，绕开 ModernUI 的 StringSplitter。 */
    private static float advance(Font font, String text) {
        FontSet set = setOf(font);
        if (set != null) {
            float w = 0;
            int i = 0;
            while (i < text.length()) {
                int cp = text.codePointAt(i);
                var info = set.getGlyphInfo(cp, false);
                if (info != null) w += info.getAdvance();
                i += Character.charCount(cp);
            }
            return w;
        }
        return font.width(text);
    }

    /** 设计稿字号 → STBTT 字号（1.0 = 1 设计像素）。 */
    private static long cacheKey(Fam fam, float size) {
        return ((long) fam.ordinal() << 32) | (Float.floatToIntBits(size) & 0xFFFFFFFFL);
    }

    public static Font of(Fam fam, float size) {
        long key = cacheKey(fam, size);
        Font cached = CACHE.get(key);
        if (cached != null) return cached;
        Font font = load(fam, size, fam.name() + "|" + size);
        CACHE.put(key, font);
        return font;
    }

    /** 单码点 advance（不创建字符串，绕开 ModernUI 的 StringSplitter）。 */
    private static float advanceOf(Font font, int cp) {
        FontSet set = setOf(font);
        if (set != null) {
            var info = set.getGlyphInfo(cp, false);
            return info == null ? 0f : info.getAdvance();
        }
        return font.width(new String(Character.toChars(cp)));
    }

    private static Font load(Fam fam, float size, String key) {
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.getTextureManager() == null) return null;
        Font fallback = mc.font;
        try {
            String file = pickFile(fam);
            if (file == null) {
                warnOnce("找不到 " + fam + " 字体文件，回退原版字体");
                return fallback;
            }
            ByteBuffer data = TTF.get(file);
            if (data == null) {
                data = read(file);
                if (data != null) TTF.put(file, data);
            }
            if (data == null) {
                warnOnce("读取 " + file + " 失败，回退原版字体");
                return fallback;
            }
            STBTTFontinfo info = STBTTFontinfo.malloc();
            if (!STBTruetype.stbtt_InitFont(info, data)) {
                warnOnce(file + " 不是有效 TTF，回退原版字体");
                return fallback;
            }
            float gs = (float) Minecraft.getInstance().getWindow().getGuiScale();
            float oversample = Math.max(1f, Math.min(4f, gs));
            TrueTypeGlyphProvider provider =
                    new TrueTypeGlyphProvider(data, info, size, oversample, 0f, 0f, "");
            ResourceLocation id = new ResourceLocation(GTLModular.MOD_ID,
                    "terminal/" + fam.name().toLowerCase() + "_" + key.replace('.', '_').replace('|', '_'));
            FontSet set = new FontSet(mc.getTextureManager(), id);
            set.reload(java.util.List.of(provider));
            SETS.put(key, set);
            Font font = new Font(name -> set, false);
            return font;
        } catch (Throwable t) {
            warnOnce("字体烘焙失败（" + fam + "@" + size + "）：" + t);
            return fallback;
        }
    }

    private static void warnOnce(String message) {
        if (logged) return;
        logged = true;
        org.slf4j.LoggerFactory.getLogger("gtlmodular-terminal-ui").warn("[哦鲸鲸终端] {}", message);
    }

    /** 本机字体优先；没有就用模组内置字体。 */
    private static String pickFile(Fam fam) {
        String[] candidates = switch (fam) {
            case CN -> TerminalTheme.CN_FONTS;
            case SERIF -> TerminalTheme.SERIF_FONTS;
            case SERIF_IT -> TerminalTheme.SERIF_IT_FONTS;
            case MONO -> TerminalTheme.MONO_FONTS;
            case SANS -> TerminalTheme.SANS_FONTS;
            case DISPLAY -> TerminalTheme.DISPLAY_FONTS;
            case DISPLAY_LIGHT -> TerminalTheme.DISPLAY_LIGHT_FONTS;
        };
        for (String path : candidates) {
            if (!new File(path).isFile()) continue;
            // TTC（simsun.ttc）STBTT 不认，跳过
            if (path.toLowerCase().endsWith(".ttc")) continue;
            return path;
        }
        return null;
    }

    private static ByteBuffer read(String path) {
        try (InputStream in = new java.io.FileInputStream(path)) {
            ByteBuffer buf = TextureUtil.readResource(in);
            buf.flip();
            return buf;
        } catch (Exception e) {
            return null;
        }
    }

    // ────────────────────────────── 文本绘制

    /** 墨色文字走 MC 字体：省掉大量 AWT 小贴图（环上铭文每帧上百个字），颜色本来就是深墨。 */
    public static void drawInkMc(GuiGraphics g, Fam fam, float size, String text,
                                 float x, float y, int color) {
        Font font = of(fam, size);
        if (font != null) rawDrawMc(g, font, text, x, y, size, color);
    }

    public static float width(Fam fam, float size, String text) {
        float aw = awtWidth(fam, size, text);
        if (aw >= 0) return aw;
        Font font = of(fam, size);
        return font == null ? 0f : advance(font, text);
    }

    public static float trackedWidth(Fam fam, float size, String text, float tracking) {
        Font font = of(fam, size);
        if (font == null) return 0f;
        Font cn = null;
        float w = 0f;
        int i = 0;
        while (i < text.length()) {
            int cp = text.codePointAt(i);
            int n = Character.charCount(cp);
            String one = new String(Character.toChars(cp));
            // 与 drawTracked 保持一致：CJK 字符绘制时会被换成 CN 字族，
            // 量宽必须用同一字族；否则中文标签的底色条会比实际文字窄一半
            // （实机截图里「显示方块」蓝底只盖住了「显示方」）。
            Fam use = isCjk(cp) ? Fam.CN : fam;
            if (use == Fam.CN && cn == null) cn = of(Fam.CN, size);
            Font f = (use == Fam.CN && cn != null) ? cn : font;
            float aw = awtWidth(use, size, one);
            w += (aw >= 0 ? aw : advance(f, one)) + tracking;
            i += n;
        }
        return w - tracking;
    }

    /** 普通绘制；{@code y} 就是设计稿里的文字 top。 */
    public static void draw(GuiGraphics g, Fam fam, float size, String text, float x, float y, int color) {
        Font font = of(fam, size);
        if (font == null) return;
        rawDraw(g, fam, size, text, x, y, color);
    }

    /** 带字距绘制（设计稿 63 处 letter-spacing）。 */
    public static void drawTracked(GuiGraphics g, Fam fam, float size, String text,
                                   float x, float y, float tracking, int color) {
        drawTrackedRun(g, fam, size, text, x, y, tracking, color, false);
    }

    private static void drawTrackedRun(GuiGraphics g, Fam fam, float size, String text,
                                       float x, float y, float tracking, int color, boolean bold) {
        Font font = of(fam, size);
        if (font == null) return;
        float cx = x;
        int i = 0;
        while (i < text.length()) {
            int cp = text.codePointAt(i);
            String ch = new String(Character.toChars(cp));
            Fam use = isCjk(cp) ? Fam.CN : fam;
            rawDrawBold(g, use, size, ch, cx, y, color, bold);
            float aw = awtWidth(use, size, ch, bold);
            cx += (aw >= 0 ? aw : advanceOf(font, cp)) + tracking;
            i += Character.charCount(cp);
        }
    }

    /** 居中绘制（按实际字宽）。 */
    public static void drawCentered(GuiGraphics g, Fam fam, float size, String text,
                                    float centerX, float y, int color) {
        draw(g, fam, size, text, centerX - width(fam, size, text) / 2f, y, color);
    }

    /** 混排居中（按钮中文用）。 */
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
        Font font = of(fam, size);
        if (font == null) return;
        float cy = y;
        int i = 0;
        while (i < text.length()) {
            int cp = text.codePointAt(i);
            String ch = new String(Character.toChars(cp));
            rawDraw(g, fam, size, ch, x, cy, color);
            cy += advanceOf(font, cp) + tracking;
            i += Character.charCount(cp);
        }
    }

    /** 套印式加粗：同一行偏移 0.4px 再画一遍（设计稿的双打/600 字重的等价做法）。 */
    public static void drawHeavy(GuiGraphics g, Fam fam, float size, String text,
                                 float x, float y, int color) {
        draw(g, fam, size, text, x, y, color);
        draw(g, fam, size, text, x + 0.45f, y, color);
    }

    public static boolean isCjk(int cp) {
        return cp >= 0x2E80 && cp <= 0x9FFF
                || cp >= 0xF900 && cp <= 0xFAFF
                || cp >= 0xFF01 && cp <= 0xFF60
                || cp >= 0x3000 && cp <= 0x303F;
    }

    /**
     * 混排绘制：ASCII 用请求的字体族（等宽/衬线），CJK 用中文衬线。
     * 对应浏览器里 {@code --mono} 对中文的回退行为。
     */
    public static void drawMixed(GuiGraphics g, Fam fam, float size, String text,
                                 float x, float y, float tracking, int color) {
        drawMixedRun(g, fam, size, text, x, y, tracking, color, false, Fam.CN);
    }

    /** v3 全屏终端用：混排时指定 CJK 回退族（设计稿是无衬线，不是旧版的宋体）。 */
    public static void drawMixed(GuiGraphics g, Fam fam, float size, String text,
                                 float x, float y, float tracking, int color, Fam cjkFam) {
        drawMixedRun(g, fam, size, text, x, y, tracking, color, false, cjkFam);
    }

    private static void drawMixedRun(GuiGraphics g, Fam fam, float size, String text,
                                     float x, float y, float tracking, int color, boolean bold,
                                     Fam cjkFam) {
        if (fam == Fam.CN) {
            drawTrackedRun(g, Fam.CN, size, text, x, y, tracking, color, bold);
            return;
        }
        Font latin = of(fam, size);
        if (latin == null) return;
        Font cn = null;
        float cx = x;
        int i = 0;
        int n = text.length();
        while (i < n) {
            boolean cjk = isCjk(text.codePointAt(i));
            int j = i;
            StringBuilder run = new StringBuilder();
            int count = 0;
            while (j < n && isCjk(text.codePointAt(j)) == cjk) {
                int cp = text.codePointAt(j);
                run.appendCodePoint(cp);
                j += Character.charCount(cp);
                count++;
            }
            Font f = latin;
            Fam runFam = fam;
            if (cjk) {
                if (cn == null) cn = of(cjkFam, size);
                if (cn != null) f = cn;
                runFam = cjkFam;
            }
            String runText = run.toString();
            float aw = awtWidth(runFam, size, runText, bold);
            float w = 0f;
            if (aw < 0) {
                for (int k = i; k < j; ) {
                    int cp = text.codePointAt(k);
                    w += advanceOf(f, cp);
                    k += Character.charCount(cp);
                }
            } else {
                w = aw;
            }
            rawDrawBold(g, runFam, size, runText, cx, y, color, bold);
            cx += w + tracking * count;
            i = j;
        }
    }

    public static float mixedWidth(Fam fam, float size, String text, float tracking) {
        return mixedWidth(fam, size, text, tracking, Fam.CN);
    }

    /** v3 全屏终端用：混排宽度计算，CJK 回退族可指定。 */
    public static float mixedWidth(Fam fam, float size, String text, float tracking, Fam cjkFam) {
        if (fam == Fam.CN) return trackedWidth(Fam.CN, size, text, tracking);
        Font latin = of(fam, size);
        if (latin == null) return 0f;
        float w = 0f;
        int i = 0;
        while (i < text.length()) {
            int cp = text.codePointAt(i);
            Font f = latin;
            if (isCjk(cp)) {
                Font cn = of(cjkFam, size);
                if (cn != null) f = cn;
            }
            String one = new String(Character.toChars(cp));
            float aw = awtWidth(f == null ? fam : (isCjk(cp) ? cjkFam : fam), size, one);
            w += (aw >= 0 ? aw : advanceOf(f, cp)) + tracking;
            i += Character.charCount(cp);
        }
        return w - tracking;
    }

    /**
     * 混排 + 加粗：用 AWT 真字重（{@link java.awt.Font#BOLD}）单次绘制。
     *
     * <p>原来是「同一串字画两遍、第二遍右移 0.4px」硬凑粗体，小字号（如 echo 行的 6.5px 数字）
     * 两遍几乎完全重叠，直接糊成一个黑团，数字完全读不出来。改真字重后笔画清晰、宽度也可量。</p>
     */
    public static void drawMixedHeavy(GuiGraphics g, Fam fam, float size, String text,
                                      float x, float y, float tracking, int color) {
        drawMixedRun(g, fam, size, text, x, y, tracking, color, true, Fam.CN);
    }

    /** v3 全屏终端用：加粗混排 + 指定 CJK 回退族。 */
    public static void drawMixedHeavy(GuiGraphics g, Fam fam, float size, String text,
                                      float x, float y, float tracking, int color, Fam cjkFam) {
        drawMixedRun(g, fam, size, text, x, y, tracking, color, true, cjkFam);
    }

    /** 按宽度截断（超出加 …），单次 advance 扫描，避免长材料名截断的 O(n²) 路径。 */
    public static String clip(Fam fam, float size, String text, float maxWidth) {
        if (text == null || text.isEmpty()) return "";
        Font latin = of(fam, size);
        if (latin == null) return text;
        Font cn = fam == Fam.CN ? latin : null;
        float ellipsisWidth = advanceOf(latin, '…');
        StringBuilder out = new StringBuilder(Math.min(text.length(), 64));
        float used = 0f;
        boolean clipped = false;
        for (int i = 0; i < text.length();) {
            int cp = text.codePointAt(i);
            Font f = latin;
            if (fam != Fam.CN && isCjk(cp)) {
                if (cn == null) cn = of(Fam.CN, size);
                if (cn != null) f = cn;
            }
            float advance = advanceOf(f, cp);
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
}
