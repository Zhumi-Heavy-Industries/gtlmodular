package com.gtlmodular.common.compat;

import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;

import com.gtlmodular.common.item.ShanhaiUltimateTerminalConfig;

import java.lang.reflect.Method;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;

public final class EcoSubsystemBridge {

    private static final String UI_TYPE = "cn.dancingsnow.neoecoae.platform.ui.runtime.gui.factory.BlockUIMenuType";
    private static final String UI_INTERFACE = UI_TYPE + "$BlockUI";
    private static final String COMPUTATION_BE = "cn.dancingsnow.neoecoae.blocks.entity.computation.ECOComputationSystemBlockEntity";
    private static final String INTERFACE_BE = "cn.dancingsnow.neoecoae.blocks.entity.ECOMachineInterfaceBlockEntity";
    private static final int SCAN_RADIUS = 32;

    private static Method openUi;
    private static boolean resolved;

    private EcoSubsystemBridge() {}

    private static synchronized void resolve() {
        if (resolved) return;
        resolved = true;
        try {
            Class<?> type = Class.forName(UI_TYPE);
            openUi = type.getMethod("openUI", ServerPlayer.class, BlockPos.class);
        } catch (ReflectiveOperationException | LinkageError ignored) {
            openUi = null;
        }
    }

    private static boolean blockHasUi(Block block) {
        for (Class<?> c = block.getClass(); c != null; c = c.getSuperclass()) {
            for (Class<?> i : c.getInterfaces()) {
                if (i.getName().equals(UI_INTERFACE)) return true;
                for (Class<?> parent : i.getInterfaces()) {
                    if (parent.getName().equals(UI_INTERFACE)) return true;
                }
            }
        }
        return false;
    }

    private static boolean isFormed(BlockEntity be) {
        try {
            Method formed = be.getClass().getMethod("isFormed");
            Object value = formed.invoke(be);
            return value instanceof Boolean b && b;
        } catch (ReflectiveOperationException | LinkageError ignored) {
            return false;
        }
    }

    public static boolean open(ServerPlayer player, BlockPos pos) {
        resolve();
        if (openUi == null) return false;
        try {
            Object result = openUi.invoke(null, player, pos);
            return result instanceof Boolean b && b;
        } catch (ReflectiveOperationException | LinkageError ignored) {
            return false;
        }
    }

    public static boolean isComputationInterface(ServerLevel level, BlockPos pos) {
        BlockEntity be = level.getBlockEntity(pos);
        if (be == null || !be.getClass().getName().equals(INTERFACE_BE)) return false;
        try {
            Method supports = be.getClass().getMethod("supportsComputationInterfaceUi");
            Object value = supports.invoke(be);
            return value instanceof Boolean b && b;
        } catch (ReflectiveOperationException | LinkageError ignored) {
            return false;
        }
    }

    public static boolean tryBindComputationInterface(
        ServerPlayer player, ItemStack terminal, BlockPos pos
    ) {
        if (!(player.level() instanceof ServerLevel level)) return false;
        if (!isComputationInterface(level, pos)) return false;
        ShanhaiUltimateTerminalConfig.setBoundEco(
            terminal, GlobalPos.of(level.dimension(), pos.immutable())
        );
        return true;
    }

    public static boolean openBound(ServerPlayer player, GlobalPos bound) {
        if (bound == null) return false;
        if (!(player.level() instanceof ServerLevel level)) return false;
        if (!bound.dimension().equals(level.dimension())) return false;
        if (player.blockPosition().distSqr(bound.pos()) > 64.0) {

            return false;
        }
        int cx = bound.pos().getX() >> 4;
        int cz = bound.pos().getZ() >> 4;
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                level.getChunk(cx + dx, cz + dz);
            }
        }
        BlockEntity be = level.getBlockEntity(bound.pos());
        if (be == null) {

            return false;
        }

        HostTarget target = hostTarget(be);
        if (target == null) {

            return false;
        }

        boolean opened = open(player, target.pos());
        if (!opened) {}
        return opened;
    }

    private record HostTarget(BlockPos pos, List<Long> chunks) {}

    private static HostTarget hostTarget(BlockEntity be) {
        try {
            Object cluster = be.getClass().getMethod("getCluster").invoke(be);
            if (cluster == null) return null;
            Object controller = cluster.getClass().getMethod("getController").invoke(cluster);
            if (!(controller instanceof BlockEntity controllerBe)) return null;
            BlockPos host = controllerBe.getBlockPos();

            LinkedHashSet<Long> chunks = new LinkedHashSet<>();
            chunks.add(chunkKey(host));
            try {
                Object iterator = cluster.getClass().getMethod("getBlockEntities").invoke(cluster);
                if (iterator instanceof Iterator<?> it) {
                    while (it.hasNext() && chunks.size() < 64) {
                        Object next = it.next();
                        if (next instanceof BlockEntity clusterBe) {
                            chunks.add(chunkKey(clusterBe.getBlockPos()));
                        }
                    }
                }
            } catch (ReflectiveOperationException ignored) {}
            return new HostTarget(host, List.copyOf(chunks));
        } catch (ReflectiveOperationException | LinkageError ignored) {}
        return null;
    }

    private static long chunkKey(BlockPos pos) {
        return ((long) (pos.getX() >> 4) << 32) | ((pos.getZ() >> 4) & 0xFFFFFFFFL);
    }

    public static boolean tryOpen(ServerPlayer player, Level level, BlockPos pos) {
        if (!(level instanceof ServerLevel)) return false;
        BlockEntity be = level.getBlockEntity(pos);
        if (be == null || !isFormed(be)) return false;
        if (!blockHasUi(level.getBlockState(pos).getBlock())) return false;
        return open(player, pos);
    }

    public static BlockPos findNearestComputation(ServerPlayer player, int radius) {
        if (!(player.level() instanceof ServerLevel level)) return null;
        BlockPos center = player.blockPosition();
        int minChunkX = (center.getX() - radius) >> 4;
        int maxChunkX = (center.getX() + radius) >> 4;
        int minChunkZ = (center.getZ() - radius) >> 4;
        int maxChunkZ = (center.getZ() + radius) >> 4;
        BlockPos best = null;
        double bestDist = Double.MAX_VALUE;
        for (int cx = minChunkX; cx <= maxChunkX; cx++) {
            for (int cz = minChunkZ; cz <= maxChunkZ; cz++) {
                if (!level.hasChunk(cx, cz)) continue;
                LevelChunk chunk = level.getChunk(cx, cz);
                for (BlockEntity be : chunk.getBlockEntities().values()) {
                    if (!be.getClass().getName().equals(COMPUTATION_BE)) continue;
                    if (!isFormed(be)) continue;
                    BlockPos pos = be.getBlockPos();
                    double dist = pos.distSqr(center);
                    if (dist <= (double) radius * radius && dist < bestDist) {
                        bestDist = dist;
                        best = pos;
                    }
                }
            }
        }
        return best;
    }

    public static int scanRadius() {
        return SCAN_RADIUS;
    }

    public static boolean openNearestComputation(ServerPlayer player) {
        BlockPos pos = findNearestComputation(player, SCAN_RADIUS);
        if (pos == null) return false;
        return open(player, pos);
    }

    public static boolean isEcoPresent() {
        resolve();
        return openUi != null;
    }
}
