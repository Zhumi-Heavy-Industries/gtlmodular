package com.gtlmodular.client.renderer.nyarlathotep;

import com.gregtechceu.gtceu.api.pattern.util.RelativeDirection;

import net.minecraft.client.Camera;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import com.gtlmodular.GTLModular;
import com.gtlmodular.common.config.GTLModularConfig;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexBuffer;
import com.mojang.blaze3d.vertex.VertexFormat;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.List;

@OnlyIn(Dist.CLIENT)
public final class BlackSunRenderer {

    public record Target(
        BlockPos pos, Direction front, Direction upwards, boolean flipped, boolean active
    ) {}

    private static final Matrix4f IDENTITY = new Matrix4f();

    private static VertexBuffer batchBuffer;

    private static final Vector3f FRAME_LOOK = new Vector3f(0, 0, -1);
    private static final Vector3f FRAME_UP = new Vector3f(0, 1, 0);
    private static final Vector3f FRAME_LEFT = new Vector3f(-1, 0, 0);
    private static Vec3 frameCameraPos = Vec3.ZERO;
    private static Matrix4f frameProjection;
    private static boolean frameValid;

    private static boolean failureLogged;
    private static boolean shaderMissingLogged;

    private BlackSunRenderer() {}

    public static boolean shaderReady() {
        return BlackSunRenderTypes.getShader() != null;
    }

    public static void captureFrame(Camera camera, Matrix4f projection) {
        if (camera == null || projection == null) {
            frameValid = false;
            return;
        }
        FRAME_LOOK.set(camera.getLookVector());
        FRAME_UP.set(camera.getUpVector());
        FRAME_LEFT.set(camera.getLeftVector());
        frameCameraPos = camera.getPosition();
        frameProjection = new Matrix4f(projection);
        frameValid = true;
    }

    /** 是否已抓到本帧相机快照（AFTER_LEVEL 画之前必须为 true）。 */
    public static boolean hasFrame() {
        return frameValid && frameProjection != null;
    }

    public static void drawAll(
        Level level, LevelRenderer levelRenderer, float partialTick, List<Target> targets
    ) {
        if (targets == null || targets.isEmpty() || level == null || !hasFrame()) {
            return;
        }
        if (!GTLModularConfig.isNyarlathotepFxEnabled()) {
            return;
        }
        float intensity = (float) Math.max(0.0, Math.min(4.0, GTLModularConfig.getNyarlathotepFxIntensity()));
        if (intensity <= 0.001f) {
            return;
        }
        double radius = Math.max(3.0, Math.min(10.0, GTLModularConfig.getNyarlathotepFxCoreRadius()));

        ShaderInstance shader = BlackSunRenderTypes.getShader();
        if (shader == null) {
            if (!shaderMissingLogged) {
                shaderMissingLogged = true;
            }
            return;
        }

        try {
            BlackSunCapture.beginFrame();
            TextureTarget scene = BlackSunCapture.capture(levelRenderer);
            if (scene == null) {
                return;
            }
            Vec3 cameraPos = frameCameraPos;
            Vector3f look = FRAME_LOOK;
            Vector3f up = FRAME_UP;
            Vector3f left = FRAME_LEFT;
            double time = (level.getGameTime() + partialTick) / 20.0;

            BufferBuilder builder = Tesselator.getInstance().getBuilder();
            builder.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
            int quads = 0;
            for (Target target : targets) {
                if (target == null || target.pos() == null || target.front() == null || target.upwards() == null) {
                    continue;
                }
                Vec3 sunWorld = sunWorldCenter(target);
                double dx = sunWorld.x - cameraPos.x;
                double dy = sunWorld.y - cameraPos.y;
                double dz = sunWorld.z - cameraPos.z;
                Vector3f center = new Vector3f(
                    (float) (-(dx * left.x + dy * left.y + dz * left.z)),
                    (float) (dx * up.x + dy * up.y + dz * up.z),
                    (float) (-(dx * look.x + dy * look.y + dz * look.z))
                );
                float half = (float) (radius * 2.2);
                float alpha = target.active() ? 1.0f : 0.8f;
                vertex(builder, center.x - half, center.y - half, center.z, -1.0f, -1.0f, alpha);
                vertex(builder, center.x + half, center.y - half, center.z, 1.0f, -1.0f, alpha);
                vertex(builder, center.x + half, center.y + half, center.z, 1.0f, 1.0f, alpha);
                vertex(builder, center.x - half, center.y + half, center.z, -1.0f, 1.0f, alpha);
                quads++;
            }
            if (quads == 0) {
                builder.discard();
                return;
            }

            if (batchBuffer == null) {
                batchBuffer = new VertexBuffer(VertexBuffer.Usage.DYNAMIC);
            }
            batchBuffer.bind();
            batchBuffer.upload(builder.end());
            VertexBuffer.unbind();

            RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
            BlackSunRenderTypes.BLACK_SUN.setupRenderState();
            try {
                shader.setSampler("DiffuseSampler", scene.getColorTextureId());
                shader.safeGetUniform("ScreenSize").set((float) scene.width, (float) scene.height);
                shader.safeGetUniform("Time").set((float) time);
                shader.safeGetUniform("Intensity").set(intensity);
                RenderSystem.setShader(() -> shader);
                batchBuffer.bind();
                batchBuffer.drawWithShader(IDENTITY, frameProjection, shader);
            } finally {
                VertexBuffer.unbind();
                RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
                BlackSunRenderTypes.BLACK_SUN.clearRenderState();
            }
        } catch (Throwable failure) {
            if (!failureLogged) {
                failureLogged = true;
                GTLModular.LOGGER.error("[gtlmodular] 奈亚中央黑日：绘制失败，本次会话不再绘制" + "（机器本身不受影响）", failure);
            }
        }
    }

    private static Vec3 sunWorldCenter(Target target) {
        Direction x = RelativeDirection.LEFT.getRelativeFacing(
            target.front(), target.upwards(), target.flipped()
        );
        if (target.front() == Direction.DOWN) {
            x = x.getOpposite();
        }
        Direction y = RelativeDirection.UP.getRelativeFacing(
            target.front(), target.upwards(), target.flipped()
        );
        Direction z = RelativeDirection.FRONT.getRelativeFacing(
            target.front(), target.upwards(), target.flipped()
        );
        double lx = 0, ly = 0, lz = -24;
        return new Vec3(
            target.pos().getX() + 0.5 + lx * x.getStepX() + ly * y.getStepX() + lz * z.getStepX(),
            target.pos().getY() + 0.5 + lx * x.getStepY() + ly * y.getStepY() + lz * z.getStepY(),
            target.pos().getZ() + 0.5 + lx * x.getStepZ() + ly * y.getStepZ() + lz * z.getStepZ()
        );
    }

    private static void vertex(
        BufferBuilder builder, float x, float y, float z, float u, float v, float alpha
    ) {
        builder.vertex(x, y, z).uv(u, v).color(1.0f, 1.0f, 1.0f, alpha).endVertex();
    }
}
