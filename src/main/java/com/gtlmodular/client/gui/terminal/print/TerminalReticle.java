package com.gtlmodular.client.gui.terminal.print;

import net.minecraft.client.gui.GuiGraphics;

import com.gtlmodular.client.gui.terminal.print.TerminalTheme.Fam;

import java.util.ArrayList;
import java.util.List;

public final class TerminalReticle {

    public record Target(float x, float y, float w, float h, String label, boolean ink) {}

    private record Ripple(float x, float y, float t0, String label, boolean ink) {}

    private final List<Ripple> ripples = new ArrayList<>();
    private float bx, by, bw, bh;
    private boolean primed;

    /** 上一次是否处于吸附态：从自由态切到吸附态时直接落位，避免框在 0.2s 内与真实点击范围错位。 */
    private boolean wasLocked;

    private float lastSec = Float.NaN;

    public void click(float x, float y, String label, boolean ink) {
        // 时间基准必须与 draw() 的 seconds 一致（打开界面后的相对秒）：
        float t = Float.isNaN(lastSec) ? 0f : lastSec;
        ripples.add(new Ripple(x, y, t, label, ink));
        if (ripples.size() > 8) ripples.remove(0);
    }

    public void draw(GuiGraphics g, float mx, float my, float seconds, Target target) {
        float tx, ty, tw, th;
        boolean locked = target != null;
        if (locked) {
            tx = target.x;
            ty = target.y;
            tw = Math.max(6f, target.w);
            th = Math.max(6f, target.h);
        } else {
            tx = mx - 15f;
            ty = my - 15f;
            tw = 30f;
            th = 30f;
        }
        boolean snap = locked && !wasLocked;
        wasLocked = locked;
        if (!primed || snap) {
            bx = tx;
            by = ty;
            bw = tw;
            bh = th;
            primed = true;
        }
        float dt = Float.isNaN(lastSec) ? 0.016f : Math.max(0f, Math.min(0.1f, seconds - lastSec));
        lastSec = seconds;
        float k = 1f - (float) Math.exp(-dt / 0.076f);
        bx += (tx - bx) * k;
        by += (ty - by) * k;
        bw += (tw - bw) * k;
        bh += (th - bh) * k;

        int color = locked ? TerminalTheme.COBALT : TerminalTheme.INK;
        float arm = locked ? 10f : 7f;
        float thick = 1.3f;
        corner(g, bx, by, arm, arm, color, thick);
        corner(g, bx + bw, by, -arm, arm, color, thick);
        corner(g, bx, by + bh, arm, -arm, color, thick);
        corner(g, bx + bw, by + bh, -arm, -arm, color, thick);

        TerminalDraw.rect(g, mx - 2, my - 2, 4, 4, TerminalTheme.COBALT);

        String label = target != null ? target.label() : String.format("X %04d  Y %04d", (int) mx, (int) my);
        String shown = TerminalFonts.clip(Fam.MONO, 6f, label, 220f);
        float tw2 = TerminalFonts.trackedWidth(Fam.MONO, 6f, shown, 0.8f);
        float lx = Math.max(6f, Math.min(bx, 548f - (tw2 + 6f)));
        float ly = by + bh + 4f;
        if (ly + 10f <= TerminalTheme.H + 1f) {
            int bg = locked ? TerminalTheme.COBALT : 0xD9EFF1EF;
            int fg = locked ? TerminalTheme.PAPER : TerminalTheme.INK;
            TerminalDraw.rect(g, lx, ly, tw2 + 6, 10, bg);
            g.flush();
            TerminalFonts.drawTracked(g, Fam.MONO, 6f, shown, lx + 3, ly + 2, 0.8f, fg);
        }

        for (int i = ripples.size() - 1; i >= 0; i--) {
            Ripple r = ripples.get(i);
            float age = seconds - r.t0;
            if (age < 0 || age > 0.9f) {
                ripples.remove(i);
                continue;
            }
            float p = age / 0.9f;
            float rad = 3.5f + p * 25.9f;
            int alpha = (int) ((1 - p) * 255);
            int c = TerminalTheme.COBALT & 0x00FFFFFF | (alpha << 24);
            TerminalDraw.ring(g, r.x, r.y, rad, 1f, c);
            g.flush();
            TerminalFonts.drawTracked(
                g,
                Fam.MONO,
                6f,
                "+ " + r.label,
                r.x + 16,
                r.y - 6,
                0.8f,
                (c & 0x00FFFFFF) | (((int) ((1 - p) * 210)) << 24)
            );
            TerminalFonts.drawTracked(
                g,
                Fam.MONO,
                5f,
                String.format("%04d · %04d", (int) r.x, (int) r.y),
                r.x + 16,
                r.y + 6,
                0.6f,
                (c & 0x00FFFFFF) | (((int) ((1 - p) * 160)) << 24)
            );
        }
    }

    private static void corner(
        GuiGraphics g, float x, float y, float dx, float dy, int color, float thick
    ) {
        // 水平臂（下缘角画在框内，避免伸到框外）
        float hy = y - (dy < 0 ? thick : 0);
        TerminalDraw.rect(g, Math.min(x, x + dx), hy, Math.abs(dx), thick, color);
        float vx = x - (dx < 0 ? thick : 0);
        TerminalDraw.rect(g, vx, Math.min(y, y + dy), thick, Math.abs(dy), color);
    }
}
