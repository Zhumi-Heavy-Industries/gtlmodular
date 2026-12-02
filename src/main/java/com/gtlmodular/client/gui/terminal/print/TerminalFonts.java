package com.gtlmodular.client.gui.terminal.print;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.font.FontSet;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;

import com.gtlmodular.GTLModular;
import com.gtlmodular.client.gui.terminal.print.TerminalTheme.Fam;
import com.mojang.blaze3d.font.TrueTypeGlyphProvider;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.platform.TextureUtil;
import com.mojang.blaze3d.systems.RenderSystem;
import org.joml.Matrix4f;
import org.lwjgl.stb.STBTTFontinfo;
import org.lwjgl.stb.STBTruetype;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.font.FontRenderContext;
import java.awt.font.GlyphVector;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.lang.reflect.Method;
import java.nio.ByteBuffer;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class TerminalFonts {

    private TerminalFonts() {}

    private static final Map<Long, Font> CACHE = new HashMap<>();
    private static final Map<String, ByteBuffer> TTF = new HashMap<>();
    private static final Map<String, FontSet> SETS = new HashMap<>();
    private static final Map<Font, FontSet> FONT_SETS = new IdentityHashMap<>();
    private static boolean logged;

    private record Key(Fam fam, int sizeQ, int color, String text, boolean bold) {}

    private static final class Tex {

        final ResourceLocation rl;
        final int w, h, tw, th;

        /** 描边贴图四周的留白（设计像素）：blit 时要往回退这么多，调用方传的坐标才是字形盒左上。 */
        final int pad;

        Tex(ResourceLocation rl, int w, int h, int tw, int th) {
            this(rl, w, h, tw, th, 0);
        }

        Tex(ResourceLocation rl, int w, int h, int tw, int th, int pad) {
            this.rl = rl;
            this.w = w;
            this.h = h;
            this.tw = tw;
            this.th = th;
            this.pad = pad;
        }
    }

    private static final Map<Key, Tex> TEX = new LinkedHashMap<>(128, 0.75f, true);
    private static final Map<Fam, java.awt.Font> AWTF = new EnumMap<>(Fam.class);

    private record OKey(Fam fam, int px, int color, String text, int strokeQ) {}

    private static final Map<OKey, Tex> OTEX = new LinkedHashMap<>(64, 0.75f, true);
    private static int texSeq;
    private static BufferedImage probeImg;
    private static Graphics2D probeG;

    private record WKey(Fam fam, int px, String text, boolean bold) {}

    private static final Map<WKey, Float> AW = new LinkedHashMap<>(256, 0.75f, true) {

        @Override
        protected boolean removeEldestEntry(Map.Entry<WKey, Float> eldest) {
            return size() > 4096;
        }
    };

    private static float sheetScale = 1f;

    public static void setSheetScale(float s) {
        sheetScale = (s > 0f && s < 8f) ? s : 1f;
    }

    public static float deviceScale() {
        float gs = Math.max(
            1f,
            Math.min(4f, (float) Minecraft.getInstance().getWindow().getGuiScale())
        );
        return gs * sheetScale;
    }

    private static int pixelRatio() {
        float gs = Math.max(
            1f,
            Math.min(4f, (float) Minecraft.getInstance().getWindow().getGuiScale())
        );
        return Math.max(1, Math.min(8, Math.round(gs * sheetScale)));
    }

    private static java.awt.Font awtFont(Fam fam, int px) {
        java.awt.Font base = AWTF.get(fam);
        if (base == null) {
            String file = pickFile(fam);
            if (file == null) return null;
            try {
                base = java.awt.Font.createFont(java.awt.Font.TRUETYPE_FONT, new File(file));
            } catch (Throwable t) {
                return null;
            }
            AWTF.put(fam, base);
        }
        return base.deriveFont((float) px);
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
        java.awt.Font af = awtFont(fam, px);
        if (af == null) return -1f;
        if (bold) af = af.deriveFont(java.awt.Font.BOLD);
        try {
            if (probeG == null) {
                probeImg = new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB);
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

    private static Method RENDER_TEXT;
    private static Method GET_FONT_SET;

    static {
        for (Method m : Font.class.getDeclaredMethods()) {
            Class<?>[] p = m.getParameterTypes();
            if (
                m.getReturnType() == float.class && p.length == 10 && p[0] == String.class && p[5] == Matrix4f.class &&
                    p[6] == MultiBufferSource.class && p[7] == Font.DisplayMode.class
            ) {
                try {
                    m.setAccessible(true);
                    RENDER_TEXT = m;
                } catch (Throwable ignored) {}
            }
            if (p.length == 1 && p[0] == ResourceLocation.class && m.getReturnType() == FontSet.class) {
                try {
                    m.setAccessible(true);
                    GET_FONT_SET = m;
                } catch (Throwable ignored) {}
            }
        }
    }

    private static boolean colorWarned;
    private static boolean awtLogged;
    private static boolean diagLogged;
    private static boolean awtFailed;

    private static void rawDraw(
        GuiGraphics g, Fam fam, float size, String text, float x, float y, int color
    ) {
        rawDrawBold(g, fam, size, text, x, y, color, false);
    }

    private static void rawDrawBold(
        GuiGraphics g,
        Fam fam,
        float size,
        String text,
        float x,
        float y,
        int color,
        boolean bold
    ) {
        if (text.isEmpty()) return;
        if (drawAwt(g, fam, size, text, x, y, color, bold)) return;
        rawDrawMc(g, of(fam, size), text, x, y, size, color);
    }

    public static boolean awtFailed() {
        return awtFailed;
    }

    private static boolean shaderWarned;

    private static void ensureWhiteShaderColor() {
        float[] sc = RenderSystem.getShaderColor();
        if (sc[0] < 0.99f || sc[1] < 0.99f || sc[2] < 0.99f || sc[3] < 0.99f) {
            if (!shaderWarned) {
                shaderWarned = true;
            }
            RenderSystem.setShaderColor(1f, 1f, 1f, 1f);
        }
    }

    private static boolean drawAwt(
        GuiGraphics g, Fam fam, float size, String text, float x, float y, int color
    ) {
        return drawAwt(g, fam, size, text, x, y, color, false);
    }

    private static boolean drawAwt(
        GuiGraphics g,
        Fam fam,
        float size,
        String text,
        float x,
        float y,
        int color,
        boolean bold
    ) {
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
                    base = java.awt.Font.createFont(java.awt.Font.TRUETYPE_FONT, new File(file));
                    AWTF.put(fam, base);
                }
                java.awt.Font af = base.deriveFont((float) px);
                if (bold) af = af.deriveFont(java.awt.Font.BOLD);
                BufferedImage probe = new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB);
                Graphics2D pg = probe.createGraphics();
                pg.setFont(af);
                FontMetrics fm = pg.getFontMetrics();
                int tw = Math.max(1, fm.stringWidth(text) + 2);
                int th = Math.max(1, fm.getAscent() + fm.getDescent());
                pg.dispose();

                // 纹理尺寸取 pixelRatio 的整数倍，blit 到设计像素时正好 1:1，避免非整数缩放发糊
                int outW = Math.max(1, (tw + k - 1) / k);
                int outH = Math.max(1, (th + k - 1) / k);
                int finalW = outW * k;
                int finalH = outH * k;
                BufferedImage img = new BufferedImage(finalW, finalH, BufferedImage.TYPE_INT_ARGB);
                Graphics2D g2 = img.createGraphics();
                g2.setRenderingHint(
                    RenderingHints.KEY_TEXT_ANTIALIASING,
                    RenderingHints.VALUE_TEXT_ANTIALIAS_ON
                );
                g2.setRenderingHint(
                    RenderingHints.KEY_FRACTIONALMETRICS,
                    RenderingHints.VALUE_FRACTIONALMETRICS_ON
                );
                g2.setFont(af);
                g2.setColor(new Color(color, true));
                g2.drawString(text, 1, Math.round(fm.getAscent()));
                g2.dispose();

                NativeImage ni = new NativeImage(NativeImage.Format.RGBA, finalW, finalH, false);
                // 批量取 ARGB，避免逐像素 getRGB 的色彩模型转换（首帧主要开销之一）
                int[] argbPixels = ((DataBufferInt) img.getRaster().getDataBuffer()).getData();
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
                DynamicTexture dyn = new DynamicTexture(ni);
                // 必须关掉双线性：DynamicTexture 默认 blur=true，文字贴图被线性采样后
                dyn.setFilter(false, false);
                ResourceLocation rl = Minecraft.getInstance()
                    .getTextureManager()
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
                }
            }
            float e = deviceScale();
            float ax = Math.round(x * e) / e;
            float ay = Math.round(y * e) / e;
            int dx = (int) Math.floor(ax), dy = (int) Math.floor(ay);
            float fx = ax - dx, fy = ay - dy;
            if (!diagLogged && text.indexOf('鲸') >= 0) {
                diagLogged = true;
                var m = g.pose().last().pose();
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

    public static void drawOutlined(
        GuiGraphics g,
        Fam fam,
        float size,
        String text,
        float x,
        float y,
        int color,
        float stroke
    ) {
        if (text == null || text.isEmpty()) return;
        try {
            ensureWhiteShaderColor();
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
                FontRenderContext frc = new FontRenderContext(null, true, true);
                GlyphVector gv = af.createGlyphVector(frc, text);
                Shape shape = gv.getOutline();
                Rectangle2D b = shape.getBounds2D();
                float sw = Math.max(0.6f, stroke * k);
                int pad = (int) Math.ceil(sw) + 2;
                int tw = Math.max(1, (int) Math.ceil(b.getWidth()) + pad * 2);
                int th = Math.max(1, (int) Math.ceil(b.getHeight()) + pad * 2);
                // 纹理尺寸取 pixelRatio 的整数倍，blit 到设计像素时正好 1:1，避免非整数缩放发糊
                int outW = Math.max(1, (tw + k - 1) / k);
                int outH = Math.max(1, (th + k - 1) / k);
                int finalW = outW * k;
                int finalH = outH * k;
                BufferedImage img = new BufferedImage(finalW, finalH, BufferedImage.TYPE_INT_ARGB);
                Graphics2D g2 = img.createGraphics();
                g2.setRenderingHint(
                    RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON
                );
                g2.translate(pad - b.getX(), pad - b.getY());
                g2.setColor(new Color(color, true));
                g2.setStroke(new BasicStroke(sw));
                g2.draw(shape);
                g2.dispose();
                int[] argb = ((DataBufferInt) img.getRaster().getDataBuffer()).getData();
                NativeImage ni = new NativeImage(NativeImage.Format.RGBA, finalW, finalH, false);
                int idx = 0;
                // 必须按贴图真实尺寸 finalW×finalH 遍历：图像是按 finalW 定宽分配的行序，
                for (int yy = 0; yy < finalH; yy++) {
                    for (int xx = 0; xx < finalW; xx++) {
                        int c = argb[idx++];
                        int a = (c >>> 24) & 0xFF,
                            r = (c >>> 16) & 0xFF,
                            gg = (c >>> 8) & 0xFF,
                            bb = c & 0xFF;
                        ni.setPixelRGBA(xx, yy, (a << 24) | (bb << 16) | (gg << 8) | r);
                    }
                }
                DynamicTexture dyn = new DynamicTexture(ni);
                dyn.setFilter(false, false); // 同 drawAwt：描边更要保持硬边，否则轮廓糊成一团
                ResourceLocation rl = Minecraft.getInstance()
                    .getTextureManager()
                    .register("gtl_term_outline_" + (texSeq++), dyn);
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

    private static void rawDrawMc(
        GuiGraphics g, Font font, String text, float x, float y, float size, int color
    ) {
        if (text.isEmpty()) return;
        float[] sc = RenderSystem.getShaderColor();
        if (sc[0] < 0.99f || sc[1] < 0.99f || sc[2] < 0.99f || sc[3] < 0.99f) {
            RenderSystem.setShaderColor(1f, 1f, 1f, 1f);
        }
        if (RENDER_TEXT != null) {
            try {
                RENDER_TEXT.invoke(
                    font,
                    text,
                    x,
                    y,
                    color,
                    false,
                    g.pose().last().pose(),
                    g.bufferSource(),
                    Font.DisplayMode.NORMAL,
                    0xF000F0,
                    0
                );
                return;
            } catch (Throwable ignored) {}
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
            } catch (Throwable ignored) {}
        }
        return null;
    }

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
            TrueTypeGlyphProvider provider = new TrueTypeGlyphProvider(data, info, size, oversample, 0f, 0f, "");
            ResourceLocation id = new ResourceLocation(
                GTLModular.MOD_ID,
                "terminal/" + fam.name().toLowerCase() + "_" + key.replace('.', '_').replace('|', '_')
            );
            FontSet set = new FontSet(mc.getTextureManager(), id);
            set.reload(List.of(provider));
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
    }

    private static String pickFile(Fam fam) {
        String[] candidates = switch (fam) {
            case CN -> TerminalTheme.CN_FONTS;
            case SERIF -> TerminalTheme.SERIF_FONTS;
            case SERIF_IT -> TerminalTheme.SERIF_IT_FONTS;
            case MONO -> TerminalTheme.MONO_FONTS;
        };
        for (String path : candidates) {
            if (!new File(path).isFile()) continue;
            if (path.toLowerCase().endsWith(".ttc")) continue;
            return path;
        }
        return null;
    }

    private static ByteBuffer read(String path) {
        try (InputStream in = new FileInputStream(path)) {
            ByteBuffer buf = TextureUtil.readResource(in);
            buf.flip();
            return buf;
        } catch (Exception e) {
            return null;
        }
    }

    public static void drawInkMc(
        GuiGraphics g, Fam fam, float size, String text, float x, float y, int color
    ) {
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
            // 量宽必须用同一字族；否则中文标签的底色条会比实际文字窄一半
            Fam use = isCjk(cp) ? Fam.CN : fam;
            if (use == Fam.CN && cn == null) cn = of(Fam.CN, size);
            Font f = (use == Fam.CN && cn != null) ? cn : font;
            float aw = awtWidth(use, size, one);
            w += (aw >= 0 ? aw : advance(f, one)) + tracking;
            i += n;
        }
        return w - tracking;
    }

    public static void draw(
        GuiGraphics g, Fam fam, float size, String text, float x, float y, int color
    ) {
        Font font = of(fam, size);
        if (font == null) return;
        rawDraw(g, fam, size, text, x, y, color);
    }

    public static void drawTracked(
        GuiGraphics g,
        Fam fam,
        float size,
        String text,
        float x,
        float y,
        float tracking,
        int color
    ) {
        drawTrackedRun(g, fam, size, text, x, y, tracking, color, false);
    }

    private static void drawTrackedRun(
        GuiGraphics g,
        Fam fam,
        float size,
        String text,
        float x,
        float y,
        float tracking,
        int color,
        boolean bold
    ) {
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

    public static void drawCentered(
        GuiGraphics g, Fam fam, float size, String text, float centerX, float y, int color
    ) {
        draw(g, fam, size, text, centerX - width(fam, size, text) / 2f, y, color);
    }

    public static void drawCenteredMixed(
        GuiGraphics g, Fam fam, float size, String text, float centerX, float y, int color
    ) {
        drawMixed(g, fam, size, text, centerX - mixedWidth(fam, size, text, 0f) / 2f, y, 0f, color);
    }

    public static void drawRightMixed(
        GuiGraphics g, Fam fam, float size, String text, float rightX, float y, int color
    ) {
        drawMixed(g, fam, size, text, rightX - mixedWidth(fam, size, text, 0f), y, 0f, color);
    }

    public static void drawRight(
        GuiGraphics g, Fam fam, float size, String text, float rightX, float y, int color
    ) {
        draw(g, fam, size, text, rightX - width(fam, size, text), y, color);
    }

    public static void drawVertical(
        GuiGraphics g,
        Fam fam,
        float size,
        String text,
        float x,
        float y,
        float tracking,
        int color
    ) {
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

    public static void drawHeavy(
        GuiGraphics g, Fam fam, float size, String text, float x, float y, int color
    ) {
        draw(g, fam, size, text, x, y, color);
        draw(g, fam, size, text, x + 0.45f, y, color);
    }

    public static boolean isCjk(int cp) {
        return cp >= 0x2E80 && cp <= 0x9FFF || cp >= 0xF900 && cp <= 0xFAFF || cp >= 0xFF01 && cp <= 0xFF60 ||
            cp >= 0x3000 && cp <= 0x303F;
    }

    public static void drawMixed(
        GuiGraphics g,
        Fam fam,
        float size,
        String text,
        float x,
        float y,
        float tracking,
        int color
    ) {
        drawMixedRun(g, fam, size, text, x, y, tracking, color, false);
    }

    private static void drawMixedRun(
        GuiGraphics g,
        Fam fam,
        float size,
        String text,
        float x,
        float y,
        float tracking,
        int color,
        boolean bold
    ) {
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
                if (cn == null) cn = of(Fam.CN, size);
                if (cn != null) f = cn;
                runFam = Fam.CN;
            }
            String runText = run.toString();
            float aw = awtWidth(runFam, size, runText, bold);
            float w = 0f;
            if (aw < 0) {
                for (int k = i; k < j;) {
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
        if (fam == Fam.CN) return trackedWidth(Fam.CN, size, text, tracking);
        Font latin = of(fam, size);
        if (latin == null) return 0f;
        float w = 0f;
        int i = 0;
        while (i < text.length()) {
            int cp = text.codePointAt(i);
            Font f = latin;
            if (isCjk(cp)) {
                Font cn = of(Fam.CN, size);
                if (cn != null) f = cn;
            }
            String one = new String(Character.toChars(cp));
            float aw = awtWidth(f == null ? fam : (isCjk(cp) ? Fam.CN : fam), size, one);
            w += (aw >= 0 ? aw : advanceOf(f, cp)) + tracking;
            i += Character.charCount(cp);
        }
        return w - tracking;
    }

    public static void drawMixedHeavy(
        GuiGraphics g,
        Fam fam,
        float size,
        String text,
        float x,
        float y,
        float tracking,
        int color
    ) {
        drawMixedRun(g, fam, size, text, x, y, tracking, color, true);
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
