package com.gtlmodular.client.renderer.stellar;

import net.minecraft.core.Direction;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import com.mojang.blaze3d.vertex.VertexConsumer;
import org.joml.Matrix4f;

@OnlyIn(Dist.CLIENT)
public final class StellarForgeVortexGeometry {

    private static final float CENTER_UP = 31.0f;
    private static final float CENTER_FORWARD = -2.0f;

    private static final float MAX_RADIUS = 34.0f;

    private static final int ARM_STEPS = 64;

    private static final int ARM_COUNT = 5;

    private StellarForgeVortexGeometry() {}

    public static void draw(
        VertexConsumer consumer, Matrix4f pose, Direction front, float time, float intensity
    ) {
        if (front == null || consumer == null || pose == null) {
            return;
        }
        float brightness = clamp01(intensity);
        if (brightness <= 0.001f) {
            return;
        }
        Direction right = front.getClockWise();
        Direction up = Direction.UP;

        drawCore(consumer, pose, right, up, front, time, brightness);
        drawArms(consumer, pose, right, up, front, time, brightness);
        drawTiltedRings(consumer, pose, right, up, front, time, brightness);
        drawParticles(consumer, pose, right, up, front, time, brightness);
        drawOuterPulse(consumer, pose, right, up, front, time, brightness);
    }

    private static void drawCore(
        VertexConsumer vc,
        Matrix4f pose,
        Direction ax,
        Direction ay,
        Direction az,
        float time,
        float intensity
    ) {
        int rings = 14;
        int segments = 36;
        float maxR = 9.6f;
        for (int i = 0; i < rings; i++) {
            float r0 = 0.55f + i * (maxR / rings);
            float r1 = r0 + maxR / rings;
            float a0 = coreAlpha(r0, maxR) * intensity;
            float a1 = coreAlpha(r1, maxR) * intensity;
            float pulse = 1.0f + 0.15f * (float) Math.sin(time * 2.3);
            a0 *= pulse;
            a1 *= pulse;
            for (int s = 0; s < segments; s++) {
                float t0 = (float) (s * Math.PI * 2.0 / segments);
                float t1 = (float) ((s + 1) * Math.PI * 2.0 / segments);
                float c0 = (float) Math.cos(t0), s0 = (float) Math.sin(t0);
                float c1 = (float) Math.cos(t1), s1 = (float) Math.sin(t1);
                float k = 1.0f - r0 / maxR;
                float red = 0.55f + 0.45f * k;
                float green = 0.30f + 0.55f * k;
                float blue = 1.0f;
                quad(
                    vc, pose, ax, ay, az, r0 * c0, r1 * c0, r1 * c1, r0 * c1, r0 * s0, r1 * s0,
                    r1 * s1, r0 * s1, a0, a1, a1, a0, red, green, blue
                );
            }
        }
    }

    private static float coreAlpha(float r, float maxR) {
        float k = clamp01(1.0f - r / maxR);
        return 0.34f * k * k;
    }

    private static void drawArms(
        VertexConsumer vc,
        Matrix4f pose,
        Direction ax,
        Direction ay,
        Direction az,
        float time,
        float intensity
    ) {
        float spin = time * 0.62f;
        for (int arm = 0; arm < ARM_COUNT; arm++) {
            float baseAngle = arm * (float) (Math.PI * 2.0 / ARM_COUNT) + spin;
            for (int step = 0; step < ARM_STEPS; step++) {
                float f0 = step / (float) ARM_STEPS;
                float f1 = (step + 1) / (float) ARM_STEPS;
                float r0 = 4.0f + f0 * (MAX_RADIUS - 4.0f);
                float r1 = 4.0f + f1 * (MAX_RADIUS - 4.0f);
                float a0 = baseAngle + r0 * 0.30f;
                float a1 = baseAngle + r1 * 0.30f;
                float halfWidth = 0.55f + 0.55f * f0;
                float c0 = (float) Math.cos(a0), s0 = (float) Math.sin(a0);
                float c1 = (float) Math.cos(a1), s1 = (float) Math.sin(a1);
                float nx0 = -s0, ny0 = c0;
                float nx1 = -s1, ny1 = c1;
                float alpha = armAlpha(r0) * intensity;
                float[] rgb = armColor(f0);
                quad(
                    vc,
                    pose,
                    ax,
                    ay,
                    az,
                    r0 * c0 + halfWidth * nx0,
                    r1 * c1 + halfWidth * nx1,
                    r1 * c1 - halfWidth * nx1,
                    r0 * c0 - halfWidth * nx0,
                    r0 * s0 + halfWidth * ny0,
                    r1 * s1 + halfWidth * ny1,
                    r1 * s1 - halfWidth * ny1,
                    r0 * s0 - halfWidth * ny0,
                    alpha,
                    alpha,
                    alpha,
                    alpha,
                    rgb[0],
                    rgb[1],
                    rgb[2]
                );
            }
        }
    }

    private static float armAlpha(float r) {
        float k = clamp01(1.0f - (r - 4.0f) / (MAX_RADIUS - 4.0f));
        return 0.06f + 0.30f * k * k;
    }

    private static float[] armColor(float f) {
        if (f < 0.5f) {
            float k = f / 0.5f;
            return new float[] { lerp(0.62f, 1.0f, k), lerp(0.26f, 0.38f, k), lerp(1.0f, 0.88f, k) };
        }
        float k = (f - 0.5f) / 0.5f;
        return new float[] { lerp(1.0f, 0.45f, k), lerp(0.38f, 0.80f, k), lerp(0.88f, 1.0f, k) };
    }

    private static void drawTiltedRings(
        VertexConsumer vc,
        Matrix4f pose,
        Direction ax,
        Direction ay,
        Direction az,
        float time,
        float intensity
    ) {
        float[] radii = { 20.5f, 26.5f };
        float[] tilts = { 0.32f, -0.26f };
        float[] speeds = { 0.35f, -0.48f };
        float[] reds = { 0.55f, 0.80f };
        float[] greens = { 0.80f, 0.45f };
        float[] blues = { 1.0f, 1.0f };
        int dashes = 56;
        for (int ring = 0; ring < radii.length; ring++) {
            float radius = radii[ring];
            float tilt = tilts[ring];
            float spin = time * speeds[ring];
            float cosTilt = (float) Math.cos(tilt);
            float sinTilt = (float) Math.sin(tilt);
            float alpha = 0.30f * intensity;
            for (int d = 0; d < dashes; d++) {
                if (d % 3 == 2) {
                    continue;
                }
                float a0 = spin + (float) (d * Math.PI * 2.0 / dashes);
                float a1 = spin + (float) ((d + 1) * Math.PI * 2.0 / dashes);
                float c0 = (float) Math.cos(a0), s0 = (float) Math.sin(a0);
                float c1 = (float) Math.cos(a1), s1 = (float) Math.sin(a1);
                float w = 0.35f;
                float y0a = radius * s0 * cosTilt, z0a = radius * s0 * sinTilt;
                float y0b = (radius - w) * s0 * cosTilt, z0b = (radius - w) * s0 * sinTilt;
                float y1a = radius * s1 * cosTilt, z1a = radius * s1 * sinTilt;
                float y1b = (radius - w) * s1 * cosTilt, z1b = (radius - w) * s1 * sinTilt;
                vertex(
                    vc,
                    pose,
                    ax,
                    ay,
                    az,
                    radius * c0,
                    y0a,
                    z0a,
                    reds[ring],
                    greens[ring],
                    blues[ring],
                    alpha
                );
                vertex(
                    vc,
                    pose,
                    ax,
                    ay,
                    az,
                    radius * c1,
                    y1a,
                    z1a,
                    reds[ring],
                    greens[ring],
                    blues[ring],
                    alpha
                );
                vertex(
                    vc,
                    pose,
                    ax,
                    ay,
                    az,
                    (radius - w) * c1,
                    y1b,
                    z1b,
                    reds[ring],
                    greens[ring],
                    blues[ring],
                    alpha
                );
                vertex(
                    vc,
                    pose,
                    ax,
                    ay,
                    az,
                    (radius - w) * c0,
                    y0b,
                    z0b,
                    reds[ring],
                    greens[ring],
                    blues[ring],
                    alpha
                );
            }
        }
    }

    private static void drawParticles(
        VertexConsumer vc,
        Matrix4f pose,
        Direction ax,
        Direction ay,
        Direction az,
        float time,
        float intensity
    ) {
        int count = 42;
        for (int i = 0; i < count; i++) {
            float seed = i * 0.6180339f;
            float radius = 9.0f + fract(seed * 7.13f) * 20.0f;
            float speed = 0.4f + fract(seed * 3.71f) * 0.9f;
            float angle = seed * 6.2831855f + time * speed;
            float bob = (float) Math.sin(time * 1.7f + i * 1.37f) * 2.2f;
            float depth = (float) Math.cos(time * 1.1f + i * 0.77f) * 1.6f;
            float size = 0.18f + fract(seed * 11.3f) * 0.22f;
            float alpha = (0.25f + 0.35f * fract(seed * 5.7f)) * intensity;
            float c = (float) Math.cos(angle), s = (float) Math.sin(angle);
            float px = radius * c, py = radius * s + bob;
            // 面向相机的小四边形（在盘面内绕 z 微旋，避免完全轴对齐）
            float ex = size, ey = size;
            float red = 0.75f, green = 0.55f, blue = 1.0f;
            vertex(vc, pose, ax, ay, az, px - ex, py - ey, depth, red, green, blue, alpha);
            vertex(vc, pose, ax, ay, az, px + ex, py - ey, depth, red, green, blue, alpha);
            vertex(vc, pose, ax, ay, az, px + ex, py + ey, depth, red, green, blue, alpha);
            vertex(vc, pose, ax, ay, az, px - ex, py + ey, depth, red, green, blue, alpha);
        }
    }

    private static void drawOuterPulse(
        VertexConsumer vc,
        Matrix4f pose,
        Direction ax,
        Direction ay,
        Direction az,
        float time,
        float intensity
    ) {
        float radius = 31.5f;
        float pulse = 0.18f + 0.22f * (0.5f + 0.5f * (float) Math.sin(time * 2.0));
        float alpha = pulse * intensity;
        int dashes = 72;
        float spin = time * 0.22f;
        for (int d = 0; d < dashes; d++) {
            float a0 = spin + (float) (d * Math.PI * 2.0 / dashes);
            float a1 = spin + (float) ((d + 1) * Math.PI * 2.0 / dashes);
            float c0 = (float) Math.cos(a0), s0 = (float) Math.sin(a0);
            float c1 = (float) Math.cos(a1), s1 = (float) Math.sin(a1);
            float w = 0.5f;
            vertex(vc, pose, ax, ay, az, radius * c0, radius * s0, 0, 0.45f, 0.72f, 1.0f, alpha);
            vertex(vc, pose, ax, ay, az, radius * c1, radius * s1, 0, 0.45f, 0.72f, 1.0f, alpha);
            vertex(
                vc,
                pose,
                ax,
                ay,
                az,
                (radius - w) * c1,
                (radius - w) * s1,
                0,
                0.45f,
                0.72f,
                1.0f,
                alpha
            );
            vertex(
                vc,
                pose,
                ax,
                ay,
                az,
                (radius - w) * c0,
                (radius - w) * s0,
                0,
                0.45f,
                0.72f,
                1.0f,
                alpha
            );
        }
    }

    private static void quad(
        VertexConsumer vc,
        Matrix4f pose,
        Direction ax,
        Direction ay,
        Direction az,
        float x0,
        float x1,
        float x2,
        float x3,
        float y0,
        float y1,
        float y2,
        float y3,
        float a0,
        float a1,
        float a2,
        float a3,
        float red,
        float green,
        float blue
    ) {
        vertex(vc, pose, ax, ay, az, x0, y0, 0, red, green, blue, a0);
        vertex(vc, pose, ax, ay, az, x1, y1, 0, red, green, blue, a1);
        vertex(vc, pose, ax, ay, az, x2, y2, 0, red, green, blue, a2);
        vertex(vc, pose, ax, ay, az, x3, y3, 0, red, green, blue, a3);
    }

    private static void vertex(
        VertexConsumer vc,
        Matrix4f pose,
        Direction ax,
        Direction ay,
        Direction az,
        float lx,
        float ly,
        float lz,
        float red,
        float green,
        float blue,
        float alpha
    ) {
        float x = 0.5f + lx * ax.getStepX() + ly * ay.getStepX() + (lz + CENTER_FORWARD) * az.getStepX();
        float y = 0.5f + lx * ax.getStepY() + ly * ay.getStepY() + (lz + CENTER_FORWARD) * az.getStepY() + CENTER_UP;
        float z = 0.5f + lx * ax.getStepZ() + ly * ay.getStepZ() + (lz + CENTER_FORWARD) * az.getStepZ();
        vc.vertex(pose, x, y, z)
            .color(clamp01(red), clamp01(green), clamp01(blue), clamp01(alpha))
            .endVertex();
    }

    private static float lerp(float from, float to, float t) {
        return from + (to - from) * t;
    }

    private static float fract(float value) {
        return value - (float) Math.floor(value);
    }

    private static float clamp01(float value) {
        if (!(value > 0.0f)) {
            return 0.0f;
        }
        return Math.min(value, 1.0f);
    }
}
