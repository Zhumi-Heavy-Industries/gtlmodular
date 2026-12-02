package com.gtlmodular.client.renderer.stellar;

import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.VertexConsumer;
import org.joml.Matrix4f;

@OnlyIn(Dist.CLIENT)
public final class StellarVortexNebula {

    public static final ResourceLocation TEXTURE = new ResourceLocation(
        "gtlmodular", "textures/effect/stellar_vortex_nebula.png"
    );

    private static final float INNER_RADIUS = 10.0f;

    private static final float OUTER_RADIUS = 46.0f;

    private static final int RINGS = 18;

    private static final int SEGMENTS = 96;

    private static final float CENTER_UP = 31.0f;
    private static final float CENTER_FORWARD = -2.0f;

    private StellarVortexNebula() {}

    public static void bindTexture() {
        RenderSystem.setShaderTexture(0, TEXTURE);
    }

    public static void draw(
        VertexConsumer consumer, Matrix4f pose, Direction front, float time, float intensity
    ) {
        if (consumer == null || pose == null || front == null) {
            return;
        }
        float brightness = Math.max(0.0f, Math.min(intensity, 2.0f));
        if (brightness <= 0.001f) {
            return;
        }
        Direction right = front.getClockWise();
        Direction up = Direction.UP;
        float spin = time * 0.055f;
        for (int ring = 0; ring < RINGS; ring++) {
            float f0 = ring / (float) RINGS;
            float f1 = (ring + 1) / (float) RINGS;
            float r0 = INNER_RADIUS + f0 * (OUTER_RADIUS - INNER_RADIUS);
            float r1 = INNER_RADIUS + f1 * (OUTER_RADIUS - INNER_RADIUS);
            float a0 = ringAlpha(f0) * brightness;
            float a1 = ringAlpha(f1) * brightness;
            for (int seg = 0; seg < SEGMENTS; seg++) {
                float t0 = (float) (seg * Math.PI * 2.0 / SEGMENTS);
                float t1 = (float) ((seg + 1) * Math.PI * 2.0 / SEGMENTS);
                float c0 = (float) Math.cos(t0);
                float s0 = (float) Math.sin(t0);
                float c1 = (float) Math.cos(t1);
                float s1 = (float) Math.sin(t1);
                float u0 = angleU(seg, spin + f0 * 0.35f);
                float u1 = angleU(seg + 1, spin + f0 * 0.35f);
                float u0b = angleU(seg, spin + f1 * 0.35f);
                float u1b = angleU(seg + 1, spin + f1 * 0.35f);
                float v0 = f0;
                float v1 = f1;
                vertex(consumer, pose, right, up, front, r0 * c0, r0 * s0, a0, u0, v0);
                vertex(consumer, pose, right, up, front, r1 * c0, r1 * s0, a1, u0b, v1);
                vertex(consumer, pose, right, up, front, r1 * c1, r1 * s1, a1, u1b, v1);
                vertex(consumer, pose, right, up, front, r0 * c1, r0 * s1, a0, u1, v0);
            }
        }
    }

    private static float angleU(int segment, float phase) {
        float u = segment / (float) SEGMENTS + phase;
        return u - (float) Math.floor(u);
    }

    private static float ringAlpha(float f) {
        float inner = Math.min(1.0f, f / 0.18f);
        float outer = 1.0f - Math.min(1.0f, Math.max(0.0f, (f - 0.62f) / 0.38f));
        return inner * outer * 1.0f;
    }

    private static void vertex(
        VertexConsumer vc,
        Matrix4f pose,
        Direction right,
        Direction up,
        Direction front,
        float lx,
        float ly,
        float alpha,
        float u,
        float v
    ) {
        float x = 0.5f + lx * right.getStepX() + ly * up.getStepX() + CENTER_FORWARD * front.getStepX();
        float y = 0.5f + lx * right.getStepY() + ly * up.getStepY() + CENTER_FORWARD * front.getStepY() + CENTER_UP;
        float z = 0.5f + lx * right.getStepZ() + ly * up.getStepZ() + CENTER_FORWARD * front.getStepZ();
        vc.vertex(pose, x, y, z)
            .color(1.0f, 1.0f, 1.0f, Math.max(0.0f, Math.min(alpha, 1.0f)))
            .uv(u, v)
            .endVertex();
    }
}
