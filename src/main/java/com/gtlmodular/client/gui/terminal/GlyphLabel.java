package com.gtlmodular.client.gui.terminal;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;

import com.gtlmodular.GTLModular;
import com.lowdragmc.lowdraglib.gui.widget.Widget;

import java.util.function.Supplier;

final class GlyphLabel extends Widget {

    private static final ResourceLocation ATLAS = new ResourceLocation(
        GTLModular.MOD_ID, "textures/gui/terminal/nameglyphs.png"
    );

    private static final int CELL_W = 99;
    private static final int CELL_H = 114;
    private static final int COLS = 16;
    private static final int IMG_W = 1584;
    private static final int IMG_H = 684;
    private static final float SHRINK = 1f / 2f;

    private static final int[] ADVANCE = {
        22, 28, 37, 59, 43, 82, 72, 19, 43, 43, 43, 59, 24, 28, 28, 25,
        43, 43, 43, 43, 43, 43, 43, 43, 43, 43, 28, 28, 59, 59, 59, 33,
        81, 67, 61, 57, 67, 61, 61, 57, 72, 43, 52, 72, 57, 85, 72, 57,
        61, 57, 61, 52, 61, 72, 67, 85, 72, 72, 57, 43, 25, 43, 37, 44,
        29, 43, 38, 33, 43, 33, 28, 38, 43, 28, 28, 43, 24, 67, 48, 38,
        44, 38, 31, 33, 24, 48, 38, 57, 43, 39, 33, 42, 46, 42, 59
    };

    private final Supplier<String> text;
    private final int maxWidth;

    GlyphLabel(int x, int y, int w, int h, Supplier<String> text, int maxWidth) {
        super(x, y, w, h);
        this.text = text;
        this.maxWidth = maxWidth;
        setClientSideWidget();
    }

    private static boolean isAscii(String s) {
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c < 32 || c > 126) {
                return false;
            }
        }
        return true;
    }

    @Override
    public void drawInBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTicks) {
        String value = text.get();
        if (value == null || value.isEmpty()) {
            return;
        }
        if (!isAscii(value)) {
            graphics.drawString(
                Minecraft.getInstance().font,
                value,
                getPositionX(),
                getPositionY() + 6,
                0xFF3A5BC2,
                false
            );
            return;
        }
        float unit = SHRINK;
        float pen = 0f;
        float limit = Math.max(0, maxWidth);

        graphics.pose().pushPose();
        graphics.pose().translate(getPositionX(), getPositionY(), 0);
        graphics.pose().scale(unit, unit, 1f);

        for (int i = 0; i < value.length(); i++) {
            char ch = value.charAt(i);
            if (ch < 32 || ch > 126) {
                pen += CELL_W * 0.5f;
                continue;
            }
            int index = ch - 32;
            int adv = ADVANCE[index];
            if ((pen + adv) * unit > limit) {
                break;
            }
            int col = index % COLS;
            int row = index / COLS;
            graphics.blit(
                ATLAS, (int) pen, 0, col * CELL_W, row * CELL_H, CELL_W, CELL_H, IMG_W, IMG_H
            );
            pen += adv;
        }
        graphics.pose().popPose();
    }
}
