package com.gtlmodular.client.renderer.stellar;

import net.minecraft.client.Camera;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.client.event.RenderLevelStageEvent;

import com.mojang.blaze3d.vertex.PoseStack;
import org.joml.Matrix4f;

@OnlyIn(Dist.CLIENT)
public abstract class AbstractStellarFx {

    private boolean discarded;

    protected int age;

    public void tick() {
        ++this.age;
    }

    public boolean shouldDiscard() {
        return false;
    }

    protected void onDiscard() {
        this.discarded = true;
    }

    public void render(
        RenderLevelStageEvent.Stage stage,
        LevelRenderer levelRenderer,
        PoseStack poseStack,
        Matrix4f projectionMatrix,
        float partialTick,
        Camera camera,
        Frustum frustum
    ) {}

    public boolean isDiscarded() {
        return this.discarded;
    }

    public int getAge() {
        return this.age;
    }
}
