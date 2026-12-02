package com.gtlmodular.common.item.terminal;

import com.gregtechceu.gtceu.api.block.MetaMachineBlock;
import com.gregtechceu.gtceu.api.data.RotationState;
import com.gregtechceu.gtceu.api.machine.feature.multiblock.IMultiController;
import com.gregtechceu.gtceu.api.pattern.BlockPattern;
import com.gregtechceu.gtceu.api.pattern.MultiblockState;
import com.gregtechceu.gtceu.api.pattern.error.PatternError;
import com.gregtechceu.gtceu.api.pattern.error.PatternStringError;
import com.gregtechceu.gtceu.api.pattern.error.SinglePredicateError;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import com.gtladd.gtladditions.api.machine.feature.IStructureTierMachine;
import com.gtladd.gtladditions.api.pattern.StructureTierLayout;
import com.gtladd.gtladditions.common.machine.trait.StructureTierTrait;
import com.gtlmodular.common.item.ShanhaiUltimateTerminalConfig;
import com.gtlmodular.network.ShanhaiStructureHighlightPacket;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;

public final class ShanhaiStructureDetector {

    /** 与上游一致：超过 8 格不检测，避免隔空逐面重扫巨型结构。 */
    private static final double MAX_DISTANCE_SQR = 64.0;

    private static final int MAX_HIGHLIGHTS = 256;
    private static final int MAX_CHAT_LINES = 8;
    private static final int HIGHLIGHT_COLOR = 0xFF5555;
    private static final long HIGHLIGHT_MILLIS = 15000L;

    private static boolean running;

    private static final String SCOPE_CLASS = "org.gtlcore.gtlcore.api.pattern.StructureDetectionScope";
    private static Method scopeBegin;
    private static Method scopeClose;
    private static boolean scopeResolved;

    private ShanhaiStructureDetector() {}

    private static Component tr(String key, Object... args) {
        return Component.translatable("message.gtlmodular.whale_terminal.detect." + key, args);
    }

    public static void detect(
        ServerPlayer player, IMultiController controller, ItemStack terminal
    ) {
        if (controller.isFormed()) {
            player.sendSystemMessage(tr("formed"));
            return;
        }
        Level level = controller.self().getLevel();
        if (!(level instanceof ServerLevel serverLevel) || serverLevel.getServer() == null) return;
        BlockPos pos = controller.self().getPos();
        if (player.position().distanceToSqr(Vec3.atCenterOf(pos)) > MAX_DISTANCE_SQR) {
            player.sendSystemMessage(tr("too_far"));
            return;
        }
        if (running) {
            player.sendSystemMessage(tr("running"));
            return;
        }
        running = true;
        boolean mirrored = ShanhaiUltimateTerminalConfig.isMirrored(terminal);
        int repeatCount = ShanhaiUltimateTerminalConfig.getRepeatCount(terminal);
        serverLevel
            .getServer()
            .execute(
                () -> {
                    try {
                        report(
                            player,
                            controller,
                            check(controller, mirrored, repeatCount),
                            mirrored
                        );
                    } catch (RuntimeException e) {
                        player.sendSystemMessage(
                            Component.literal("§c[哦鲸鲸终端] 结构检测失败: " + e.getMessage())
                        );
                    } finally {
                        running = false;
                    }
                }
            );
    }

    private static List<PatternError> check(
        IMultiController controller, boolean mirrored, int repeatCount
    ) {
        List<PatternError> errors = new ArrayList<>();
        BlockPattern pattern = controller.getPattern();
        if (pattern == null) {
            errors.add(new PatternStringError("no pattern found"));
            return errors;
        }
        // 否则未搭的二级扩展段会被误报成缺口。
        pattern = tierAwarePattern(controller, pattern);
        Direction front = controller.self().getFrontFacing();
        Direction[] facings = controller.hasFrontFacing() ? new Direction[] { front } : new Direction[] {
            Direction.SOUTH, Direction.NORTH, Direction.EAST, Direction.WEST
        };
        BlockState controllerState = controller.self().getBlockState();
        if (
            controllerState.getBlock() instanceof MetaMachineBlock machineBlock &&
                machineBlock.getRotationState() == RotationState.NONE
        ) {
            facings = new Direction[] { front };
        }
        Direction upwards = controller.self().getUpwardsFacing();
        BlockPos center = controller.self().getPos();
        for (Direction facing : facings) {
            MultiblockState state = new MultiblockState(controller.self().getLevel(), center);
            AutoCloseable scope = openRepeatScope(state, repeatCount);
            try {
                pattern.checkPatternAt(state, center, facing, upwards, mirrored, false);
            } finally {
                closeQuietly(scope);
            }
            if (state.hasError()) {
                errors.add(state.error);
            }
        }
        return errors;
    }

    private static BlockPattern tierAwarePattern(
        IMultiController controller, BlockPattern fallback
    ) {
        if (!(controller.self() instanceof IStructureTierMachine tierMachine)) return fallback;
        try {
            StructureTierTrait trait = tierMachine.getStructureTierTrait();
            StructureTierLayout layout = trait.getLayout();
            int unlocked = Math.max(layout.getMinTier(), trait.getUnlockedTier());
            return layout.template(tier -> tier <= unlocked);
        } catch (RuntimeException | LinkageError e) {
            return fallback;
        }
    }

    private static AutoCloseable openRepeatScope(Object state, int repeatCount) {
        if (repeatCount <= 0) return null;
        resolveScope();
        if (scopeBegin == null || scopeClose == null) return null;
        try {
            Object scope = scopeBegin.invoke(null, state, repeatCount);
            return () -> {
                try {
                    scopeClose.invoke(scope);
                } catch (ReflectiveOperationException | LinkageError ignored) {}
            };
        } catch (ReflectiveOperationException | LinkageError ignored) {
            return null;
        }
    }

    private static synchronized void resolveScope() {
        if (scopeResolved) return;
        scopeResolved = true;
        try {
            Class<?> type = Class.forName(SCOPE_CLASS);
            scopeBegin = type.getMethod("begin", Object.class, int.class);
            scopeClose = type.getMethod("close");
        } catch (ReflectiveOperationException | LinkageError ignored) {
            scopeBegin = null;
            scopeClose = null;
        }
    }

    private static void closeQuietly(AutoCloseable scope) {
        if (scope == null) return;
        try {
            scope.close();
        } catch (Exception ignored) {}
    }

    private static void report(
        ServerPlayer player,
        IMultiController controller,
        List<PatternError> errors,
        boolean mirrored
    ) {
        if (errors.isEmpty()) {
            player.sendSystemMessage(tr("clean"));
            return;
        }
        Component mode = tr(mirrored ? "mode.mirrored" : "mode.normal");
        List<ShanhaiStructureHighlightPacket.Marker> markers = new ArrayList<>();
        int shown = 0;
        for (PatternError error : errors) {
            if (error instanceof PatternStringError) {
                player.sendSystemMessage(error.getErrorInfo());
                continue;
            }
            BlockPos pos = error.getPos();
            if (pos == null) {
                player.sendSystemMessage(error.getErrorInfo());
                continue;
            }
            if (markers.size() < MAX_HIGHLIGHTS) {
                markers.add(new ShanhaiStructureHighlightPacket.Marker(pos, HIGHLIGHT_COLOR));
            }
            if (shown < MAX_CHAT_LINES) {
                player.sendSystemMessage(tr("error", pos.toShortString(), describe(error), mode));
            }
            shown++;
        }
        ShanhaiStructureHighlightPacket.sendTo(
            player,
            controller.self().getLevel().dimension(),
            System.currentTimeMillis() + HIGHLIGHT_MILLIS,
            markers
        );
        player.sendSystemMessage(tr("summary", shown).copy().withStyle(ChatFormatting.AQUA));
    }

    private static Component describe(PatternError error) {
        MutableComponent names = Component.empty();
        boolean first = true;
        List<List<ItemStack>> groups;
        try {
            groups = error.getCandidates();
        } catch (RuntimeException e) {
            groups = null;
        }
        if (groups != null) {
            for (List<ItemStack> group : groups) {
                if (group == null) continue;
                for (ItemStack stack : group) {
                    if (stack == null || stack.isEmpty()) continue;
                    if (!first) names.append(Component.literal(" / "));
                    names.append(stack.getHoverName());
                    first = false;
                }
            }
        }
        if (!first) return names;
        if (
            error instanceof SinglePredicateError single && single.predicate != null &&
                single.predicate.getCandidates() != null
        ) {
            for (ItemStack stack : single.predicate.getCandidates()) {
                if (stack == null || stack.isEmpty()) continue;
                if (!first) names.append(Component.literal(" / "));
                names.append(stack.getHoverName());
                first = false;
            }
            if (!first) return names;
        }
        Component info = error.getErrorInfo();
        return info == null ? Component.empty() : info.copy().withStyle(ChatFormatting.GRAY);
    }
}
