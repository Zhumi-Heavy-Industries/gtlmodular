package com.gtlmodular.client.renderer.stellar;

import com.gregtechceu.gtceu.GTCEu;
import com.gregtechceu.gtceu.api.machine.IMachineBlockEntity;
import com.gregtechceu.gtceu.api.machine.MachineDefinition;
import com.gregtechceu.gtceu.api.machine.MultiblockMachineDefinition;
import com.gregtechceu.gtceu.api.pattern.util.RelativeDirection;
import com.gregtechceu.gtceu.api.registry.GTRegistries;

import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.client.event.RegisterShadersEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;

import com.gtlmodular.GTLModular;
import com.gtlmodular.client.renderer.preview.ShanhaiInstabilityRenderTypes;
import com.gtlmodular.common.machine.stellar.StellarForgeMachine;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@OnlyIn(Dist.CLIENT)
public final class StellarForgeFxClient {

    private static final ResourceLocation STELLAR_FORGE = GTCEu.id("stellar_forge");

    private static final ResourceLocation VORTEX_SHADER = new ResourceLocation("gtlmodular", "stellar_forge_vortex");

    private static final int OFF_U = 31;
    private static final int OFF_D = -2;

    private static final float BAND_ANGLE = 0.3926991F;
    private static final float DECAY_RADIUS = 32.0F;
    private static final float DISAPPEAR_RADIUS = 48.0F;

    private static final int SECTION_SIZE = 16;

    private static final int SCAN_RADIUS = 64;

    private static final int SECTIONS_PER_TICK = 48;

    private static final int SCAN_INTERVAL_TICKS = 20;

    private static final int FALLBACK_DRAW_DISTANCE = 192;

    private record Cached(BlockPos pos, Direction front, Direction upwards, boolean flipped) {}

    private static final Map<BlockPos, Cached> CONTROLLERS = new HashMap<>();
    private static final Set<BlockPos> SEEN = new HashSet<>();

    private static boolean initialized;
    private static boolean rendererAttached;

    private static boolean sweeping;
    private static int cursor;
    private static int baseSectionX;
    private static int baseSectionY;
    private static int baseSectionZ;
    private static int sectionRadius;
    private static int sectionsPerAxis;
    private static int sectionsTotal;
    private static int ticks;

    private static boolean loggedFirstUpsert;
    private static boolean loggedScanFailure;
    private static boolean loggedFallbackDraw;
    private static boolean loggedFallbackFailure;
    private static boolean loggedShaderMissing;
    private static boolean loggedNebulaDraw;
    private static boolean loggedNebulaFailure;

    private static Block controllerBlockCache;

    private StellarForgeFxClient() {}

    public static void init() {
        if (initialized) {
            return;
        }
        initialized = true;
        try {
            IEventBus modBus = FMLJavaModLoadingContext.get().getModEventBus();
            modBus.addListener(StellarForgeFxClient::onRegisterShaders);
        } catch (Throwable throwable) {
            GTLModular.LOGGER.warn("[gtlmodular] 恒星炎炀锻炉漩涡特效：shader 注册接线失败，将退化为几何兜底", throwable);
        }
        try {
            IEventBus gameBus = MinecraftForge.EVENT_BUS;
            gameBus.addListener(StellarFxManager::dispatch);
            gameBus.addListener(StellarForgeFxClient::onClientTick);
            gameBus.addListener(StellarForgeFxClient::onLevelUnload);
            gameBus.addListener(StellarForgeFxClient::onRenderLevelStageFallback);

        } catch (Throwable throwable) {
            GTLModular.LOGGER.error("[gtlmodular] 恒星炎炀锻炉漩涡特效：客户端事件接线失败，特效将不显示", throwable);
        }
    }

    public static void attachRenderer() {
        try {
            MachineDefinition definition = GTRegistries.MACHINES.get(STELLAR_FORGE);
            if (definition == null) {
                GTLModular.LOGGER.warn(
                    "[gtlmodular] 找不到机器定义 {} ⇒ 恒星炎炀锻炉外观渲染器未挂载" + "（gtlcore 未加载？）",
                    STELLAR_FORGE
                );
                return;
            }
            if (!(definition instanceof MultiblockMachineDefinition)) {}

            definition.setRenderer(new StellarForgeRenderer());
            rendererAttached = true;

        } catch (Throwable throwable) {
            GTLModular.LOGGER.error("[gtlmodular] 挂载恒星炎炀锻炉外观渲染器失败（只影响外观）", throwable);
        }
    }

    public static boolean isInitialized() {
        return initialized;
    }

    public static boolean isRendererAttached() {
        return rendererAttached;
    }

    public static int cachedControllerCount() {
        return CONTROLLERS.size();
    }

    private static void onRegisterShaders(RegisterShadersEvent event) {
        try {
            event.registerShader(
                new ShaderInstance(
                    event.getResourceProvider(),
                    VORTEX_SHADER,
                    DefaultVertexFormat.POSITION_COLOR_NORMAL
                ),
                GtlRenderTypes::setStellarForgeVortexShader
            );

        } catch (Throwable throwable) {
            GTLModular.LOGGER.warn(
                "[gtlmodular] 编译 shader {} 失败 ⇒ 漩涡特效退化为几何兜底", VORTEX_SHADER, throwable
            );
        }
    }

    private static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        try {
            ticks++;
            StellarFxManager.tick();
            refreshCachedFx();
            if (!sweeping) {
                if (ticks % SCAN_INTERVAL_TICKS != 0) {
                    return;
                }
                if (!beginSweep()) {
                    return;
                }
            }
            for (int i = 0; i < SECTIONS_PER_TICK && sweeping; i++) {
                scanNextSection();
            }
        } catch (Throwable failure) {
            sweeping = false;
            if (!loggedScanFailure) {
                loggedScanFailure = true;
            }
        }
    }

    private static void refreshCachedFx() {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null || CONTROLLERS.isEmpty()) {
            return;
        }
        ResourceKey<Level> dimension = level.dimension();
        for (Cached cached : CONTROLLERS.values()) {
            if (!(level.getBlockEntity(cached.pos()) instanceof IMachineBlockEntity holder)) {
                continue;
            }
            if (
                !(holder.getMetaMachine() instanceof StellarForgeMachine machine) || !machine.isFormed() ||
                    machine.getRecipeLogic() == null || !machine.getRecipeLogic().isWorking()
            ) {
                continue;
            }
            BlockPos offset = RelativeDirection.offsetPos(
                BlockPos.ZERO,
                cached.front(),
                cached.upwards(),
                cached.flipped(),
                OFF_U,
                0,
                OFF_D
            );
            Vec3 center = Vec3.atCenterOf(cached.pos().offset(offset));
            StellarFxManager.upsert(
                new StellarForgeVortexFX.Key(dimension, cached.pos()),
                () -> new StellarForgeVortexFX(
                    dimension,
                    cached.pos(),
                    center,
                    cached.front(),
                    BAND_ANGLE,
                    DECAY_RADIUS,
                    DISAPPEAR_RADIUS
                ),
                fx -> fx.refresh(
                    center,
                    cached.front(),
                    BAND_ANGLE,
                    DECAY_RADIUS,
                    DISAPPEAR_RADIUS
                )
            );
            if (!loggedFirstUpsert) {
                loggedFirstUpsert = true;
            }
        }
    }

    private static boolean beginSweep() {
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        if (level == null || minecraft.player == null) {
            return false;
        }
        sectionRadius = Math.max(1, SCAN_RADIUS / SECTION_SIZE);
        sectionsPerAxis = sectionRadius * 2 + 1;
        sectionsTotal = sectionsPerAxis * sectionsPerAxis * sectionsPerAxis;
        BlockPos eye = minecraft.player.blockPosition();
        baseSectionX = eye.getX() >> 4;
        baseSectionY = eye.getY() >> 4;
        baseSectionZ = eye.getZ() >> 4;
        cursor = 0;
        SEEN.clear();
        sweeping = true;
        return true;
    }

    private static void scanNextSection() {
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        if (level == null) {
            sweeping = false;
            return;
        }
        Block controller = controllerBlock();
        if (controller == null) {
            sweeping = false;
            return;
        }
        int index = cursor++;
        int sideSq = sectionsPerAxis * sectionsPerAxis;
        int sx = index / sideSq;
        int sy = (index % sideSq) / sectionsPerAxis;
        int sz = index % sectionsPerAxis;
        int sectionX = baseSectionX + sx - sectionRadius;
        int sectionY = baseSectionY + sy - sectionRadius;
        int sectionZ = baseSectionZ + sz - sectionRadius;

        LevelChunk chunk = level.getChunkSource().getChunkNow(sectionX, sectionZ);
        if (chunk != null && !chunk.isEmpty()) {
            LevelChunkSection[] sections = chunk.getSections();
            int sectionIndex = (sectionY * SECTION_SIZE - chunk.getMinBuildHeight()) >> 4;
            LevelChunkSection section = sectionIndex >= 0 && sectionIndex < sections.length ? sections[sectionIndex] :
                null;
            if (section != null && !section.hasOnlyAir()) {
                int originX = sectionX << 4;
                int originY = sectionY << 4;
                int originZ = sectionZ << 4;
                for (int y = 0; y < SECTION_SIZE; y++) {
                    for (int z = 0; z < SECTION_SIZE; z++) {
                        for (int x = 0; x < SECTION_SIZE; x++) {
                            BlockState state = section.getBlockState(x, y, z);
                            if (state.getBlock() != controller) {
                                continue;
                            }
                            remember(level, new BlockPos(originX + x, originY + y, originZ + z));
                        }
                    }
                }
            }
        }
        finishSweepIfDone();
    }

    private static void remember(ClientLevel level, BlockPos pos) {
        if (!(level.getBlockEntity(pos) instanceof IMachineBlockEntity holder)) {
            return;
        }
        if (!(holder.getMetaMachine() instanceof StellarForgeMachine machine)) {
            return;
        }
        SEEN.add(pos);
        CONTROLLERS.put(
            pos,
            new Cached(
                pos,
                machine.getFrontFacing(),
                machine.getUpwardsFacing(),
                machine.isFlipped()
            )
        );
    }

    private static void finishSweepIfDone() {
        if (cursor < sectionsTotal) {
            return;
        }
        sweeping = false;
        CONTROLLERS.keySet().removeIf(pos -> !SEEN.contains(pos));
        SEEN.clear();
    }

    private static Block controllerBlock() {
        if (controllerBlockCache != null) {
            return controllerBlockCache;
        }
        try {
            MachineDefinition definition = GTRegistries.MACHINES.get(STELLAR_FORGE);
            if (definition == null) {
                return null;
            }
            controllerBlockCache = definition.getBlock();
        } catch (Throwable ignored) {
            return null;
        }
        return controllerBlockCache;
    }

    private static void onLevelUnload(LevelEvent.Unload event) {
        CONTROLLERS.clear();
        SEEN.clear();
        sweeping = false;
        cursor = 0;
        controllerBlockCache = null;
        StellarFxManager.clear();
    }

    // 几何兜底（仅 shader 不可用时画）

    private static void onRenderNebula(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_CUTOUT_BLOCKS) {
            return;
        }
        if (CONTROLLERS.isEmpty()) {
            return;
        }
        BufferBuilder builder = null;
        try {
            Minecraft minecraft = Minecraft.getInstance();
            ClientLevel level = minecraft.level;
            PoseStack poses = event.getPoseStack();
            if (level == null || poses == null || event.getCamera() == null) {
                return;
            }
            Vec3 eye = event.getCamera().getPosition();
            double maxDistanceSq = (double) FALLBACK_DRAW_DISTANCE * FALLBACK_DRAW_DISTANCE;
            float time = (Util.getMillis() % 3_600_000L) / 1000.0f;

            List<Cached> drawable = new ArrayList<>();
            for (Cached cached : CONTROLLERS.values()) {
                if (
                    !(level.getBlockEntity(cached.pos()) instanceof IMachineBlockEntity holder) ||
                        !(holder.getMetaMachine() instanceof StellarForgeMachine machine) || !machine.isFormed()
                ) {
                    continue;
                }
                BlockPos pos = cached.pos();
                if (eye.distanceToSqr(pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D) > maxDistanceSq) {
                    continue;
                }
                drawable.add(cached);
            }
            if (drawable.isEmpty()) {
                return;
            }
            minecraft.getTextureManager().getTexture(StellarVortexNebula.TEXTURE);

            builder = Tesselator.getInstance().getBuilder();
            builder.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR_TEX);
            poses.pushPose();
            try {
                poses.translate(-eye.x, -eye.y, -eye.z);
                for (Cached cached : drawable) {
                    poses.pushPose();
                    try {
                        poses.translate(
                            cached.pos().getX(), cached.pos().getY(), cached.pos().getZ()
                        );
                        StellarVortexNebula.draw(
                            builder, poses.last().pose(), cached.front(), time, 1.0f
                        );
                    } finally {
                        poses.popPose();
                    }
                }
            } finally {
                poses.popPose();
            }

            RenderSystem.enableBlend();
            RenderSystem.blendFuncSeparate(
                GlStateManager.SourceFactor.SRC_ALPHA,
                GlStateManager.DestFactor.ONE,
                GlStateManager.SourceFactor.ONE,
                GlStateManager.DestFactor.ONE
            );
            RenderSystem.disableCull();
            RenderSystem.depthMask(false);
            RenderSystem.disableDepthTest();
            RenderSystem.setShader(GameRenderer::getPositionColorTexShader);
            RenderSystem.setShaderTexture(0, StellarVortexNebula.TEXTURE);
            BufferUploader.drawWithShader(builder.end());
            RenderSystem.enableDepthTest();
            RenderSystem.depthMask(true);
            RenderSystem.enableCull();
            RenderSystem.disableBlend();
            RenderSystem.defaultBlendFunc();

            if (!loggedNebulaDraw) {
                loggedNebulaDraw = true;
                StringBuilder detail = new StringBuilder();
                for (Cached cached : drawable) {
                    detail.append(cached.pos())
                        .append(" front=")
                        .append(cached.front())
                        .append("; ");
                }
            }
        } catch (Throwable failure) {
            if (builder != null) {
                try {
                    builder.discard();
                } catch (Throwable ignored) {}
            }
            if (!loggedNebulaFailure) {
                loggedNebulaFailure = true;
                GTLModular.LOGGER.error("[gtlmodular] 恒星炎炀锻炉特效：星云层绘制失败", failure);
            }
        }
    }

    private static void onRenderLevelStageFallback(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_BLOCK_ENTITIES) {
            return;
        }
        if (CONTROLLERS.isEmpty()) {
            return;
        }
        if (GtlRenderTypes.getStellarForgeVortexShader() != null) {
            return;
        }
        if (!loggedShaderMissing) {
            loggedShaderMissing = true;
        }
        try {
            Minecraft minecraft = Minecraft.getInstance();
            ClientLevel level = minecraft.level;
            PoseStack poses = event.getPoseStack();
            if (level == null || poses == null || event.getCamera() == null) {
                return;
            }
            Vec3 eye = event.getCamera().getPosition();
            double maxDistanceSq = (double) FALLBACK_DRAW_DISTANCE * FALLBACK_DRAW_DISTANCE;
            MultiBufferSource.BufferSource buffers = minecraft.renderBuffers().bufferSource();
            float time = (Util.getMillis() % 3_600_000L) / 1000.0f;
            RenderType glow = ShanhaiInstabilityRenderTypes.GLOW;
            poses.pushPose();
            boolean any = false;
            try {
                poses.translate(-eye.x, -eye.y, -eye.z);
                for (Cached cached : CONTROLLERS.values()) {
                    if (
                        !(level.getBlockEntity(cached.pos()) instanceof IMachineBlockEntity holder) ||
                            !(holder.getMetaMachine() instanceof StellarForgeMachine machine) || !machine.isFormed()
                    ) {
                        continue;
                    }
                    BlockPos pos = cached.pos();
                    if (eye.distanceToSqr(pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D) > maxDistanceSq) {
                        continue;
                    }
                    boolean working = machine.getRecipeLogic() != null && machine.getRecipeLogic().isWorking();
                    VertexConsumer consumer = buffers.getBuffer(glow);
                    poses.pushPose();
                    try {
                        poses.translate(pos.getX(), pos.getY(), pos.getZ());
                        StellarForgeVortexGeometry.draw(
                            consumer,
                            poses.last().pose(),
                            cached.front(),
                            time,
                            working ? 1.0f : 0.45f
                        );
                    } finally {
                        poses.popPose();
                    }
                    any = true;
                    if (!loggedFallbackDraw) {
                        loggedFallbackDraw = true;
                    }
                }
            } finally {
                poses.popPose();
            }
            if (any) {
                buffers.endBatch(glow);
            }
        } catch (Throwable failure) {
            if (!loggedFallbackFailure) {
                loggedFallbackFailure = true;
            }
        }
    }
}
