package com.gtlmodular.common.machine.nanochip;

import com.gregtechceu.gtceu.api.blockentity.MetaMachineBlockEntity;
import com.gregtechceu.gtceu.api.machine.IMachineBlockEntity;
import com.gregtechceu.gtceu.api.machine.MetaMachine;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;

import com.lowdragmc.lowdraglib.syncdata.annotation.DescSynced;
import com.lowdragmc.lowdraglib.syncdata.field.ManagedFieldHolder;

public class NanochipPipeMachine extends MetaMachine {

    public static final ManagedFieldHolder MANAGED_FIELD_HOLDER = new ManagedFieldHolder(
        NanochipPipeMachine.class, MetaMachine.MANAGED_FIELD_HOLDER
    );

    @Override
    public ManagedFieldHolder getFieldHolder() {
        return MANAGED_FIELD_HOLDER;
    }

    public static final int TINT_BAR = 3;

    @DescSynced
    private int colorIndex = NanochipColor.INDEX_UNPAINTED;

    public NanochipPipeMachine(IMachineBlockEntity holder) {
        super(holder);
    }

    public NanochipColor color() {
        return NanochipColor.fromIndex(colorIndex);
    }

    public boolean isPainted() {
        return colorIndex >= 0;
    }

    public void setColor(NanochipColor color) {
        setColor(color, true);
    }

    public void setColor(NanochipColor color, boolean manual) {
        int before = colorIndex;
        int next = color == null ? NanochipColor.INDEX_UNPAINTED : color.ordinal();
        this.colorIndex = next;
        syncPaintingColor();
        if (before != next) {
            scheduleRenderUpdate();
            NanochipPipeGraph.bumpTopologyEpoch();
        }
    }

    @Override
    public int tintColor(int index) {
        if (index == TINT_BAR) {
            NanochipColor c = color();
            // （isDyeIndex 的字节码是 `0 <= i && i <= 15`）⇒ 落到 fallback = MACHINE_METAL
            return c == null ? -1 : c.paintArgb();
        }
        return -1;
    }

    public static int bit(Direction side) {
        return 1 << side.ordinal();
    }

    public int connectionMask() {
        int mask = 0;
        for (Direction side : Direction.values()) {
            if (connectsTo(side)) {
                mask |= bit(side);
            }
        }
        return mask;
    }

    public boolean connectsTo(Direction side) {
        Level level = getLevel();
        if (level == null) {
            return false;
        }
        if (!isPainted()) {
            return false;
        }
        BlockPos neighbour = getPos().relative(side);
        if (!level.isLoaded(neighbour)) {
            return false;
        }
        NanochipColor mine = color();
        if (level.getBlockEntity(neighbour) instanceof MetaMachineBlockEntity be) {
            MetaMachine other = be.getMetaMachine();
            if (other instanceof NanochipPipeMachine pipe) {
                return pipe.isPainted() && pipe.color() == mine;
            }
            if (other instanceof NanochipVacuumHatchMachine hatch) {
                return hatch.isPainted() && hatch.color() == mine && hatch.canConnectOnSide(side.getOpposite());
            }
            return false;
        }
        return false;
    }

    @Override
    public void onLoad() {
        super.onLoad();
        Level level = getLevel();
        if (level != null && !level.isClientSide) {
            syncPaintingColor();
            NanochipPipeGraph.bumpTopologyEpoch();
        }
    }

    private void syncPaintingColor() {
        try {
            NanochipColor c = color();
            super.setPaintingColor(c == null ? 0xFFFFFFFF : c.paintArgb());
        } catch (Throwable ignored) {}
    }

    @Override
    public void onUnload() {
        // 换来的是"拆掉管道后一定重算"这条硬保证（否则会留下一条幽灵通路 ✗）。
        NanochipPipeGraph.bumpTopologyEpoch();
        super.onUnload();
    }

    @Override
    public InteractionResult onScrewdriverClick(
        Player player, InteractionHand hand, Direction gridSide, BlockHitResult hitResult
    ) {
        Level level = getLevel();
        if (level != null && !level.isClientSide) {
            NanochipColor current = color();
            NanochipColor next = current == null ? NanochipColor.WHITE : current.next();
            setColor(next, true);
            if (player != null) {
                player.displayClientMessage(
                    Component.literal("[真空传送管道] 颜色 → ")
                        .append(
                            Component.literal(next.nameZh())
                                .withStyle(
                                    style -> style.withColor(next.textColor())
                                )
                        ),
                    true
                );
            }
        }
        return InteractionResult.sidedSuccess(level != null && level.isClientSide);
    }

    @Override
    public void saveCustomPersistedData(CompoundTag tag, boolean forDrop) {
        super.saveCustomPersistedData(tag, forDrop);
        tag.putInt("GTLModularPipeColor", colorIndex);
        tag.putBoolean("GTLModularPipeManual", isPainted());
    }

    @Override
    public void loadCustomPersistedData(CompoundTag tag) {
        super.loadCustomPersistedData(tag);
        boolean painted = tag.getBoolean("GTLModularPipeManual");
        int stored = tag.getInt("GTLModularPipeColor");
        colorIndex = (painted && stored >= 0 && stored < NanochipColor.values().length) ? stored :
            NanochipColor.INDEX_UNPAINTED;
        syncPaintingColor();
    }

    @Override
    public void setPaintingColor(int argb) {
        NanochipColor mapped = NanochipColor.ofArgb(argb);
        if (mapped != null) {
            setColor(mapped, true);
        }
        syncPaintingColor();
    }
}
