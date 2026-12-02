package com.gtlmodular.client.gui.terminal.print;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;

import com.gtlmodular.GTLModular;
import com.mojang.blaze3d.platform.NativeImage;

import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;

import javax.imageio.ImageIO;

public final class TerminalIcons {

    private TerminalIcons() {}

    private static final int SRC = 128;

    public static final int BOX = 0;
    public static final int SUN = 7;
    public static final int CHECK = 14;
    public static final int CROSS = 15;
    public static final int NO = 16;
    public static final int STAR4 = 20;
    public static final int BOLT = 24;
    public static final int EYE = 28;
    public static final int OK = 29;

    private record Key(int id, int px, boolean white) {}

    private static final Map<Key, ResourceLocation> TEX = new HashMap<>();
    private static final Map<Integer, BufferedImage> SRCIMG = new HashMap<>();
    private static int seq;
    private static boolean bakeWarned;

    public static void draw(GuiGraphics g, int id, float x, float y, float size, float alpha) {
        paint(g, id, x, y, size, alpha, false);
    }

    /** 深底上的图标（墨黑底按钮）：用 alpha 生成纯白剪影，否则乘色乘不白。 */
    public static void drawOnDark(
        GuiGraphics g, int id, float x, float y, float size, float alpha
    ) {
        paint(g, id, x, y, size, alpha, true);
    }

    private static void paint(
        GuiGraphics g, int id, float x, float y, float size, float alpha, boolean white
    ) {
        int dest = Math.max(2, Math.round(size));
        int px = Math.max(4, Math.round(size * TerminalFonts.deviceScale()));
        Key key = new Key(id, px, white);
        ResourceLocation rl = TEX.get(key);
        if (rl == null) {
            rl = bake(id, px, white);
            if (rl == null) return;
            TEX.put(key, rl);
        }
        g.setColor(1f, 1f, 1f, alpha);
        try {
            g.blit(rl, Math.round(x), Math.round(y), dest, dest, 0f, 0f, px, px, px, px);
        } finally {
            g.setColor(1f, 1f, 1f, 1f);
        }
    }

    private static ResourceLocation bake(int id, int px, boolean white) {
        try {
            BufferedImage src = source(id);
            if (src == null) return null;
            BufferedImage out = new BufferedImage(px, px, BufferedImage.TYPE_INT_ARGB);
            Graphics2D g2 = out.createGraphics();
            g2.setRenderingHint(
                RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC
            );
            g2.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.drawImage(src, 0, 0, px, px, null);
            g2.dispose();

            int[] argb = ((DataBufferInt) out.getRaster().getDataBuffer()).getData();
            NativeImage ni = new NativeImage(NativeImage.Format.RGBA, px, px, false);
            int idx = 0;
            for (int yy = 0; yy < px; yy++) {
                for (int xx = 0; xx < px; xx++) {
                    int c = argb[idx++];
                    int a = (c >>> 24) & 0xFF;
                    int r = white ? 0xFF : ((c >>> 16) & 0xFF);
                    int gg = white ? 0xFF : ((c >>> 8) & 0xFF);
                    int b = white ? 0xFF : (c & 0xFF);
                    ni.setPixelRGBA(xx, yy, (a << 24) | (b << 16) | (gg << 8) | r);
                }
            }
            DynamicTexture dyn = new DynamicTexture(ni);
            // 已经烘成目标尺寸，采样必须最近邻，否则又被插值糊一层
            dyn.setFilter(false, false);
            return Minecraft.getInstance().getTextureManager().register("gtl_icon_" + (seq++), dyn);
        } catch (Throwable t) {
            if (!bakeWarned) {
                bakeWarned = true;
            }
            return null;
        }
    }

    private static BufferedImage source(int id) throws IOException {
        if (SRCIMG.containsKey(id)) return SRCIMG.get(id);
        ResourceLocation rl = new ResourceLocation(
            GTLModular.MOD_ID,
            String.format("textures/gui/terminal/icons/%04d.png", id)
        );
        var res = Minecraft.getInstance().getResourceManager().getResource(rl);
        if (res.isEmpty()) return null;
        try (var in = res.get().open()) {
            BufferedImage img = ImageIO.read(in);
            if (img != null) SRCIMG.put(id, img);
            return img;
        }
    }
}
