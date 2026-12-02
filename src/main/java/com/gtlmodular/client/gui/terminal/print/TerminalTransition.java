package com.gtlmodular.client.gui.terminal.print;

import net.minecraft.client.gui.GuiGraphics;

public final class TerminalTransition {

    public static final float CROSSFADE_SEC = 0.5f;

    public float crossfade(float seconds) {
        float age = seconds - startSec;
        if (age <= 0f) return 0f;
        if (age >= CROSSFADE_SEC) return 1f;
        return easeSlot(age / CROSSFADE_SEC);
    }

    private static float easeSlot(float t) {
        return cubicBezier(t, 0.4f, 0.0f, 0.2f, 1.0f);
    }

    public static final float BUSY_SEC = 0.82f;

    private static final float FX_IN_SEC = 0.55f;
    private static final float STAGGER_STEP = 0.012f;
    private static final float STAGGER_MAX = 0.14f;

    private static final float VEIL_SEC = 0.75f;
    private static final float VEIL_PEAK = 0.12f;

    private static final float FRAME_SEC = 0.90f;
    private static final float FRAME_PEAK = 0.28f;
    private static final float[] FRAME_DELAY = { 0.04f, 0.18f, 0.32f };

    private static final float BLOCK_SEC = 0.80f;
    private static final float BLOCK_PEAK = 0.35f;

    private static final float SCAN_SEC = 0.85f;
    private static final float WIPE_SEC = 0.90f;

    public enum Kind {
        SCAN,
        MOSAIC,
        WIPE
    }

    private Kind kind = Kind.SCAN;
    private float startSec = -100f;

    private static final int INK_FRAME = 0x2A3034;

    public void begin(float seconds, int targetPage, int fromPage) {
        this.startSec = seconds;
        this.prevPage = fromPage;
        Kind[] all = Kind.values();
        this.kind = all[Math.floorMod(targetPage, all.length)];
    }

    public boolean active(float seconds) {
        return seconds - startSec < BUSY_SEC;
    }

    public boolean crossfading(float seconds) {
        float age = seconds - startSec;
        return age > 0f && age < CROSSFADE_SEC;
    }

    private int prevPage = -1;

    public int previousPage() {
        return prevPage;
    }

    public float shiftY(float seconds, int itemIndex) {
        float delay = Math.min(itemIndex * STAGGER_STEP, STAGGER_MAX);
        float p = progress(seconds, delay, FX_IN_SEC);
        return (1f - easeFxIn(p)) * 5f;
    }

    public float wash(float seconds, int itemIndex) {
        float delay = Math.min(itemIndex * STAGGER_STEP, STAGGER_MAX);
        float p = progress(seconds, delay, FX_IN_SEC);
        return 1f - easeFxIn(p);
    }

    public void draw(GuiGraphics g, float seconds) {
        float age = seconds - startSec;
        if (age < 0f || age > BUSY_SEC) return;
        drawVeil(g, age);
        for (int f = 0; f < 3; f++) {
            drawFrame(g, age, f);
        }
        switch (kind) {
            case SCAN -> drawScan(g, age);
            case MOSAIC -> drawMosaic(g, age);
            case WIPE -> drawWipe(g, age);
        }
    }

    private void drawVeil(GuiGraphics g, float age) {
        if (age > VEIL_SEC) return;
        float u = age / VEIL_SEC;
        float tri = u < 0.45f ? u / 0.45f : Math.max(0f, (1f - u) / 0.55f);
        float peak = VEIL_PEAK * tri;
        if (peak <= 0.001f) return;
        int strips = 40;
        float w = TerminalTheme.W / (float) strips;
        for (int i = 0; i < strips; i++) {
            float x = i * w;
            float c = (i + 0.5f) / strips;
            float d = Math.abs(c - 0.48f) / 0.52f;
            float k = (float) Math.pow(Math.max(0f, 1f - d), 1.6f);
            if (k <= 0.01f) continue;
            int a = Math.round(255f * peak * k);
            if (a <= 0) continue;
            TerminalDraw.rect(g, x, 0, w + 0.6f, TerminalTheme.H, (a << 24) | 0x3A5BC2);
        }
    }

    private void drawFrame(GuiGraphics g, float age, int f) {
        float a0 = progress(age, FRAME_DELAY[Math.min(f, 2)], FRAME_SEC);
        if (a0 <= 0f || a0 >= 1f) return;
        float alpha = a0 < 0.20f ? FRAME_PEAK * (a0 / 0.20f) : FRAME_PEAK * Math.max(0f, (0.55f - a0) / 0.35f);
        if (alpha <= 0.002f) return;

        int seed = (f * 37 + 11) % 97;
        float sxK = TerminalTheme.W / 100f;
        float syK = TerminalTheme.H / 100f;

        float strokeW = 0.22f * sxK;
        for (int i = 0; i < 5; i++) {
            float x = 8 + (seed * (i + 3)) % 84;
            float y = 10 + (seed * (i + 7)) % 78;
            float r = 1.5f + (seed * (i + 2)) % 6;
            TerminalDraw.ring(
                g,
                x * sxK,
                y * syK,
                r * sxK,
                Math.max(0.5f, strokeW),
                withAlpha(INK_FRAME, alpha * 0.5f)
            );
            if (i > 0) {
                TerminalDraw.line(
                    g,
                    (x - 6) * sxK,
                    y * syK,
                    (x + 8) * sxK,
                    (y - 3) * syK,
                    Math.max(0.5f, 0.16f * sxK),
                    withAlpha(INK_FRAME, alpha * 0.36f)
                );
            }
        }
        TerminalDraw.fillCircle(g, 20 * sxK, 24 * syK, 1.4f * sxK, withAlpha(0x3A5BC2, alpha));
        TerminalFonts.draw(
            g,
            TerminalTheme.Fam.MONO,
            2f * syK,
            "1",
            22 * sxK,
            23 * syK,
            withAlpha(0xEFF1EF, alpha)
        );

        float nx = 60 + (seed % 14);
        float ny = 30 + (seed % 40);
        float fs = (7 + (seed % 9)) * syK;
        TerminalFonts.draw(
            g,
            TerminalTheme.Fam.SERIF,
            fs,
            "N",
            nx * sxK,
            ny * syK - fs * 0.78f,
            withAlpha(INK_FRAME, alpha * 0.62f)
        );
    }

    private void drawScan(GuiGraphics g, float age) {
        if (age > SCAN_SEC) return;
        float u = age / SCAN_SEC;
        float bandH = 4f;
        float top = u * (TerminalTheme.H - bandH);
        float a = u < 0.2f ? u / 0.2f : (u > 0.8f ? Math.max(0f, (1f - u) / 0.2f) : 1f);
        if (a <= 0.01f) return;
        int strips = 28;
        float w = TerminalTheme.W / (float) strips;
        for (int i = 0; i < strips; i++) {
            float c = (i + 0.5f) / strips;
            float k = (float) Math.pow(Math.max(0f, 1f - Math.abs(c - 0.5f) * 2f), 1.2f);
            int alphaA = Math.round(255f * 0.5f * a * k);
            if (alphaA <= 0) continue;
            TerminalDraw.rect(g, i * w, top, w + 0.6f, bandH, (alphaA << 24) | 0x3A5BC2);
        }
    }

    private void drawMosaic(GuiGraphics g, float age) {
        if (age > BLOCK_SEC) return;
        float u = age / BLOCK_SEC;
        float a = u < 0.2f ? BLOCK_PEAK * (u / 0.2f) : BLOCK_PEAK * Math.max(0f, (0.6f - u) / 0.4f);
        if (a <= 0.002f) return;
        float k = TerminalTheme.W / 900f;
        int[] palette = { 0x1F2427, 0x3A5BC2, 0xB43A34, 0xC9CFCC };
        for (int j = 0; j < 12; j++) {
            float s = 12 + (j * 7) % 34;
            float l = 20 + (j * 29) % 72;
            float t = 10 + (j * 17) % 80;
            float x = l / 100f * TerminalTheme.W;
            float y = t / 100f * TerminalTheme.H;
            TerminalDraw.rect(g, x, y, s * k, s * 0.5f * k, withAlpha(palette[j % 4], a));
        }
    }

    private void drawWipe(GuiGraphics g, float age) {
        if (age > WIPE_SEC) return;
        float u = age / WIPE_SEC;
        float pos = -0.6f + 1.2f * u;
        float centerX = pos * TerminalTheme.W;
        float bandW = TerminalTheme.W * 0.26f;
        int strips = 24;
        float w = bandW / strips;
        for (int i = 0; i < strips; i++) {
            float c = (i + 0.5f) / strips;
            float k = (float) Math.pow(Math.max(0f, 1f - Math.abs(c - 0.5f) * 2f), 1.1f);
            int a = Math.round(255f * 0.22f * k);
            if (a <= 0) continue;
            float x = centerX - bandW / 2f + i * w;
            float slant = (x - centerX) * 0.45f;
            TerminalDraw.rect(
                g,
                x,
                slant - TerminalTheme.H * 0.3f,
                w + 0.7f,
                TerminalTheme.H * 1.6f,
                (a << 24) | 0x3A5BC2
            );
        }
    }

    private static float progress(float seconds, float delay, float duration) {
        float t = (seconds - delay) / duration;
        return t <= 0f ? 0f : (t >= 1f ? 1f : t);
    }

    private static float easeFxIn(float t) {
        return cubicBezier(t, 0.2f, 0.8f, 0.3f, 1.0f);
    }

    private static float cubicBezier(float t, float x1, float y1, float x2, float y2) {
        if (t <= 0f) return 0f;
        if (t >= 1f) return 1f;
        float lo = 0f, hi = 1f, s = t;
        for (int i = 0; i < 20; i++) {
            s = (lo + hi) * 0.5f;
            float x = bez(s, x1, x2);
            if (x < t) lo = s;
            else hi = s;
        }
        return bez(s, y1, y2);
    }

    private static float bez(float s, float p1, float p2) {
        float v = 1f - s;
        return 3f * v * v * s * p1 + 3f * v * s * s * p2 + s * s * s;
    }

    private static int withAlpha(int rgb, float alpha) {
        int a = Math.round(255f * Math.max(0f, Math.min(1f, alpha)));
        return (a << 24) | (rgb & 0xFFFFFF);
    }
}
