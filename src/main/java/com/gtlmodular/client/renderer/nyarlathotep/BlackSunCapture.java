package com.gtlmodular.client.renderer.nyarlathotep;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;

@OnlyIn(Dist.CLIENT)
public final class BlackSunCapture {

    private static TextureTarget sceneTarget;
    private static boolean sceneCopiedThisFrame;
    private static boolean loggedCapture;

    private BlackSunCapture() {}

    public static void beginFrame() {
        sceneCopiedThisFrame = false;
    }

    public static TextureTarget capture(LevelRenderer levelRenderer) {
        RenderTarget mainTarget = Minecraft.getInstance().getMainRenderTarget();
        if (mainTarget == null) {
            return null;
        }
        return captureTarget(mainTarget);
    }

    private static TextureTarget captureTarget(RenderTarget outputTarget) {
        ensureSceneTarget();
        if (sceneTarget == null) {
            return null;
        }
        if (sceneCopiedThisFrame) {
            return sceneTarget;
        }
        Minecraft minecraft = Minecraft.getInstance();
        int boundFbo = boundDrawFramebuffer();
        int sourceFbo = boundFbo != 0 ? boundFbo : outputTarget.frameBufferId;
        int sourceWidth = outputTarget.width;
        int sourceHeight = outputTarget.height;
        sceneTarget.clear(Minecraft.ON_OSX);
        int error = blitColor(sourceFbo, sourceWidth, sourceHeight);
        if (error != 0 && sourceFbo != outputTarget.frameBufferId) {
            error = blitColor(outputTarget.frameBufferId, outputTarget.width, outputTarget.height);
        }
        if (boundFbo != 0) {
            GlStateManager._glBindFramebuffer(36160, boundFbo);
        } else {
            outputTarget.bindWrite(true);
        }
        RenderSystem.viewport(
            0, 0, minecraft.getWindow().getWidth(), minecraft.getWindow().getHeight()
        );
        if (!loggedCapture) {
            loggedCapture = true;
        }
        sceneCopiedThisFrame = true;
        return sceneTarget;
    }

    private static int boundDrawFramebuffer() {
        try {
            return GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);
        } catch (Throwable ignored) {
            return 0;
        }
    }

    private static int blitColor(int sourceFbo, int sourceWidth, int sourceHeight) {
        GlStateManager._glBindFramebuffer(36008, sourceFbo);
        GlStateManager._glBindFramebuffer(36009, sceneTarget.frameBufferId);
        GlStateManager._glBlitFrameBuffer(
            0,
            0,
            sourceWidth,
            sourceHeight,
            0,
            0,
            sceneTarget.width,
            sceneTarget.height,
            16384,
            9728
        );
        int error = GL11.glGetError();
        GlStateManager._glBindFramebuffer(36160, sourceFbo);
        return error;
    }

    public static void release() {
        if (sceneTarget != null) {
            sceneTarget.destroyBuffers();
            sceneTarget = null;
        }
        sceneCopiedThisFrame = false;
    }

    private static void ensureSceneTarget() {
        Minecraft minecraft = Minecraft.getInstance();
        RenderTarget mainTarget = minecraft.getMainRenderTarget();
        if (mainTarget.width <= 0 || mainTarget.height <= 0) {
            release();
            return;
        }
        if (sceneTarget == null || sceneTarget.width != mainTarget.width || sceneTarget.height != mainTarget.height) {
            release();
            sceneTarget = new TextureTarget(mainTarget.width, mainTarget.height, true, Minecraft.ON_OSX);
            sceneTarget.setClearColor(0.0F, 0.0F, 0.0F, 0.0F);
            sceneTarget.setFilterMode(9729);
        }
    }
}
