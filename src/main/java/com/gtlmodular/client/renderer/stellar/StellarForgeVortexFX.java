package com.gtlmodular.client.renderer.stellar;

import com.gregtechceu.gtceu.api.blockentity.MetaMachineBlockEntity;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.machine.multiblock.MultiblockControllerMachine;

import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.client.event.RenderLevelStageEvent;

import com.gtlmodular.common.machine.stellar.StellarForgeMachine;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexBuffer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.math.Axis;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

@OnlyIn(Dist.CLIENT)
public class StellarForgeVortexFX extends AbstractStellarFx {

    private static final int STALE_TICKS = 12;

    private static final int STARTUP_FADE_TICKS = 12;

    private static final float MIN_VISIBLE_RADIUS = 0.001F;

    private static final VortexMesh MESH = new VortexMesh(24, 96);

    private static final List<Submission> BATCH = new ArrayList<>();

    /** 单位模型视图矩阵（顶点已是「世界坐标 - 相机坐标」，所以模型视图必须是单位阵）。 */
    private static final Matrix4f IDENTITY = new Matrix4f();

    private static Matrix4f frameProjection;

    public static void setFrameProjection(Matrix4f projection) {
        frameProjection = projection == null ? null : new Matrix4f(projection);
    }

    private static Matrix4f frameCameraMatrix;
    private static Vec3 frameCameraPos;

    public static void setFrameCamera(Matrix4f poseMatrix, Vec3 cameraPos) {
        frameCameraMatrix = poseMatrix == null ? null : new Matrix4f(poseMatrix);
        frameCameraPos = cameraPos;
    }

    private static VertexBuffer batchBuffer;

    private static final float TIME_SCALE = 6000.0F;

    private static final long LOAD = System.currentTimeMillis();

    private final ResourceKey<Level> dimension;
    private final BlockPos machinePos;

    private Vec3 center;
    private Direction facing;
    private float bandAngle;
    private float decayRadius;
    private float disappearRadius;
    private int lastRefreshAge;

    public StellarForgeVortexFX(
        ResourceKey<Level> dimension,
        BlockPos machinePos,
        Vec3 center,
        Direction facing,
        float bandAngle,
        float decayRadius,
        float disappearRadius
    ) {
        this.dimension = dimension;
        this.machinePos = machinePos.immutable();
        this.refresh(center, facing, bandAngle, decayRadius, disappearRadius);
    }

    public void refresh(
        Vec3 center,
        Direction facing,
        float bandAngle,
        float decayRadius,
        float disappearRadius
    ) {
        this.center = center;
        this.facing = facing;
        // 与 GTO 相同：三个半径都夹到合法区间，避免除零 / 半径倒挂
        this.bandAngle = Math.max(bandAngle, 0.001F);
        this.decayRadius = Math.max(decayRadius, 0.0F);
        this.disappearRadius = Math.max(disappearRadius, this.decayRadius + 0.001F);
        this.lastRefreshAge = this.age;
    }

    @Override
    public boolean shouldDiscard() {
        if (this.age - this.lastRefreshAge > STALE_TICKS) {
            return true;
        }
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null || !level.dimension().equals(this.dimension)) {
            return true;
        }
        BlockEntity blockEntity = level.getBlockEntity(this.machinePos);
        if (!(blockEntity instanceof MetaMachineBlockEntity machineBlockEntity)) {
            return true;
        }
        MetaMachine machine = machineBlockEntity.getMetaMachine();
        return !isStellarForge(machine) || !isFormed(machine) || !isRunning(machine);
    }

    public static void beginBatchFrame() {
        BATCH.clear();
    }

    public static void flushBatch(LevelRenderer levelRenderer) {
        if (BATCH.isEmpty()) {
            return;
        }
        ShaderInstance shader = GtlRenderTypes.getStellarForgeVortexShader();
        if (shader == null) {
            return;
        }
        TextureTarget sceneTarget = ScreenSpaceSceneCapture.capture(levelRenderer);
        if (sceneTarget == null) {
            return;
        }
        Submission first = BATCH.get(0);
        shader.setSampler("DiffuseSampler", sceneTarget.getColorTextureId());
        shader.safeGetUniform("ScreenSize")
            .set((float) sceneTarget.width, (float) sceneTarget.height);
        float time = (float) (System.currentTimeMillis() - LOAD) / TIME_SCALE;
        shader.safeGetUniform("Time").set(time);
        shader.safeGetUniform("BandAngle").set(first.bandAngle());
        shader.safeGetUniform("DecayRadius").set(first.decayRadius());
        shader.safeGetUniform("DisappearRadius").set(first.disappearRadius());
        shader.safeGetUniform("VortexIntensity").set(1.0F);

        BufferBuilder bufferBuilder = Tesselator.getInstance().getBuilder();
        bufferBuilder.begin(VertexFormat.Mode.TRIANGLES, DefaultVertexFormat.POSITION_COLOR_NORMAL);
        for (Submission submission : BATCH) {
            MESH.appendTo(bufferBuilder, submission);
        }
        if (batchBuffer == null) {
            batchBuffer = new VertexBuffer(VertexBuffer.Usage.DYNAMIC);
        }
        GtlRenderTypes.STELLAR_FORGE_VORTEX.setupRenderState();
        try {
            RenderSystem.setShader(() -> shader);
            RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
            batchBuffer.bind();
            batchBuffer.upload(bufferBuilder.end());
            Matrix4f projection = frameProjection != null ? frameProjection : RenderSystem.getProjectionMatrix();
            batchBuffer.drawWithShader(IDENTITY, projection, shader);
        } finally {
            VertexBuffer.unbind();
            RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
            GtlRenderTypes.STELLAR_FORGE_VORTEX.clearRenderState();
        }
    }

    @Override
    public void render(
        RenderLevelStageEvent.Stage stage,
        LevelRenderer levelRenderer,
        PoseStack poseStack,
        Matrix4f projectionMatrix,
        float partialTick,
        Camera camera,
        Frustum frustum
    ) {
        if (stage != RenderLevelStageEvent.Stage.AFTER_LEVEL || this.center == null || this.facing == null) {
            return;
        }
        if (this.disappearRadius <= MIN_VISIBLE_RADIUS) {
            return;
        }
        if (
            frustum != null && !frustum.isVisible(
                new AABB(
                    this.center.x - (double) this.disappearRadius,
                    this.center.y - (double) this.disappearRadius,
                    this.center.z - (double) this.disappearRadius,
                    this.center.x + (double) this.disappearRadius,
                    this.center.y + (double) this.disappearRadius,
                    this.center.z + (double) this.disappearRadius
                )
            )
        ) {
            return;
        }
        PoseStack worldStack = new PoseStack();
        if (frameCameraMatrix != null) {
            worldStack.mulPoseMatrix(frameCameraMatrix);
        } else {
            worldStack.mulPose(camera.rotation());
        }
        Vec3 cameraPos = frameCameraPos != null ? frameCameraPos : camera.getPosition();
        worldStack.translate(
            this.center.x - cameraPos.x,
            this.center.y - cameraPos.y,
            this.center.z - cameraPos.z
        );
        rotateFromLocalUpToFacing(worldStack, this.facing);
        worldStack.scale(this.disappearRadius, this.disappearRadius, this.disappearRadius);
        // 开场 12 tick 淡入，避免机器刚启动时整块球壳突然出现
        float startupFade = Mth.clamp((this.age + partialTick) / (float) STARTUP_FADE_TICKS, 0.0F, 1.0F);
        BATCH.add(
            new Submission(
                new Matrix4f(worldStack.last().pose()),
                this.bandAngle,
                this.decayRadius,
                this.disappearRadius,
                0.9F * startupFade
            )
        );
    }

    private static void rotateFromLocalUpToFacing(PoseStack poseStack, Direction facing) {
        switch (facing) {
            case DOWN -> poseStack.mulPose(Axis.XP.rotationDegrees(180.0F));
            case NORTH -> poseStack.mulPose(Axis.XP.rotationDegrees(-90.0F));
            case SOUTH -> poseStack.mulPose(Axis.XP.rotationDegrees(90.0F));
            case EAST -> poseStack.mulPose(Axis.ZP.rotationDegrees(-90.0F));
            case WEST -> poseStack.mulPose(Axis.ZP.rotationDegrees(90.0F));
            default -> {}
        }
    }

    private static boolean isStellarForge(MetaMachine machine) {
        if (machine == null || machine.getDefinition() == null) {
            return false;
        }
        ResourceLocation id = machine.getDefinition().getId();
        return id != null && "gtceu".equals(id.getNamespace()) && "stellar_forge".equals(id.getPath());
    }

    private static boolean isFormed(MetaMachine machine) {
        return machine instanceof MultiblockControllerMachine controller && controller.isFormed();
    }

    private static boolean isRunning(MetaMachine machine) {
        if (!(machine instanceof StellarForgeMachine forge)) {
            return false;
        }
        return forge.getRecipeLogic() != null && forge.getRecipeLogic().isWorking();
    }

    public record Key(ResourceKey<Level> dimension, BlockPos machinePos) {

        public Key {
            machinePos = machinePos.immutable();
        }
    }

    private record Submission(
        Matrix4f matrix,
        float bandAngle,
        float decayRadius,
        float disappearRadius,
        float alpha
    ) {}

    private record TemplateVertex(float x, float y, float z, float alpha) {}

    private static final class VortexMesh {

        private final int radialSegments;
        private final int angularSegments;
        private float cachedBandAngle = Float.NaN;
        private List<TemplateVertex> vertices = Collections.emptyList();

        private VortexMesh(int radialSegments, int angularSegments) {
            this.radialSegments = radialSegments;
            this.angularSegments = angularSegments;
        }

        private void appendTo(BufferBuilder bufferBuilder, Submission submission) {
            for (TemplateVertex vertex : this.getVertices(submission.bandAngle())) {
                Vector3f transformed = submission
                    .matrix()
                    .transformPosition(
                        vertex.x(), vertex.y(), vertex.z(), new Vector3f()
                    );
                bufferBuilder
                    .vertex(
                        (double) transformed.x(),
                        (double) transformed.y(),
                        (double) transformed.z()
                    )
                    .color(1.0F, 1.0F, 1.0F, vertex.alpha() * submission.alpha())
                    .normal(vertex.x(), vertex.y(), vertex.z())
                    .endVertex();
            }
        }

        private List<TemplateVertex> getVertices(float bandAngle) {
            if (Float.compare(this.cachedBandAngle, bandAngle) != 0) {
                this.vertices = this.buildVertices(bandAngle);
                this.cachedBandAngle = bandAngle;
            }
            return this.vertices;
        }

        private List<TemplateVertex> buildVertices(float bandAngle) {
            List<TemplateVertex> builtVertices = new ArrayList<>();
            float safeBandAngle = Math.max(bandAngle, 0.001F);
            float phiStep = 0.5F;
            float phi = Mth.lerp(phiStep, -safeBandAngle, safeBandAngle);
            float layer = 1.0F - Math.abs(phi / safeBandAngle);
            float alpha = 0.018F + layer * 0.028F;
            for (int radialIndex = 0; radialIndex < this.radialSegments; ++radialIndex) {
                float r0 = (float) radialIndex / (float) this.radialSegments;
                float r1 = (float) (radialIndex + 1) / (float) this.radialSegments;
                for (int angularIndex = 0; angularIndex < this.angularSegments; ++angularIndex) {
                    float theta0 = (float) (Math.PI * 2.0 * (double) angularIndex / (double) this.angularSegments);
                    float theta1 = (float) (Math.PI * 2.0 * (double) (angularIndex + 1) /
                        (double) this.angularSegments);
                    putVertex(builtVertices, r0, theta0, phi, alpha);
                    putVertex(builtVertices, r1, theta0, phi, alpha);
                    putVertex(builtVertices, r1, theta1, phi, alpha);
                    putVertex(builtVertices, r0, theta0, phi, alpha);
                    putVertex(builtVertices, r1, theta1, phi, alpha);
                    putVertex(builtVertices, r0, theta1, phi, alpha);
                }
            }
            return builtVertices;
        }

        private static void putVertex(
            List<TemplateVertex> vertices, float r, float theta, float phi, float alpha
        ) {
            float planeRadius = Mth.cos(phi) * r;
            float x = Mth.cos(theta) * planeRadius;
            float y = Mth.sin(phi) * r;
            float z = Mth.sin(theta) * planeRadius;
            vertices.add(new TemplateVertex(x, y, z, alpha));
        }
    }
}
