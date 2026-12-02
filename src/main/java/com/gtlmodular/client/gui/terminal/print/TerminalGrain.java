package com.gtlmodular.client.gui.terminal.print;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;

import com.gtlmodular.GTLModular;

public final class TerminalGrain {

    private static final ResourceLocation TILE = new ResourceLocation(
        GTLModular.MOD_ID, "textures/gui/terminal/paper_tile.png"
    );

    private static final int SRC = 128;

    private TerminalGrain() {}

    /** 纸面贴图是否可用（缓存一次结果，避免每帧查资源管理器）。 */
    private static Boolean usable;

    public static boolean usable() {
        if (usable == null) {
            boolean ok;
            try {
                ok = Minecraft.getInstance().getResourceManager().getResource(TILE).isPresent();
            } catch (Throwable t) {
                ok = false;
            }
            usable = ok;
        }
        return usable;
    }

    public static void drawPaper(GuiGraphics g) {
        for (int y = 0; y < TerminalTheme.H; y += SRC) {
            int h = Math.min(SRC, TerminalTheme.H - y);
            for (int x = 0; x < TerminalTheme.W; x += SRC) {
                int w = Math.min(SRC, TerminalTheme.W - x);
                // 边缘块按剩余尺寸裁源区，避免纸面溢出到纸张之外
                g.blit(TILE, x, y, w, h, 0f, 0f, w, h, SRC, SRC);
            }
        }
    }
}
