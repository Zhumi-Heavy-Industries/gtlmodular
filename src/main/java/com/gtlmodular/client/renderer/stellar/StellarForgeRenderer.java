package com.gtlmodular.client.renderer.stellar;

import com.gregtechceu.gtceu.GTCEu;
import com.gregtechceu.gtceu.api.blockentity.MetaMachineBlockEntity;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.machine.multiblock.WorkableElectricMultiblockMachine;
import com.gregtechceu.gtceu.api.pattern.util.RelativeDirection;
import com.gregtechceu.gtceu.client.renderer.machine.WorkableCasingMachineRenderer;

import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import com.lowdragmc.lowdraglib.utils.TrackedDummyWorld;
import com.mojang.blaze3d.vertex.PoseStack;

@OnlyIn(Dist.CLIENT)
public class StellarForgeRenderer extends WorkableCasingMachineRenderer {

    private static final int OFF_D = -2;

    private static final int OFF_U = 31;

    private static final float BAND_ANGLE = 0.3926991F;

    private static final float DECAY_RADIUS = 32.0F;

    private static final float DISAPPEAR_RADIUS = 48.0F;

    public StellarForgeRenderer() {
        super(
            GTCEu.id("block/casings/gcym/atomic_casing"),
            GTCEu.id("block/multiblock/electric_blast_furnace")
        );
    }

    @Override
    public void render(
        BlockEntity blockEntity,
        float partialTicks,
        PoseStack poseStack,
        MultiBufferSource buffer,
        int combinedLight,
        int combinedOverlay
    ) {
        if (!(blockEntity instanceof MetaMachineBlockEntity machineBlockEntity)) {
            return;
        }
        MetaMachine metaMachine = machineBlockEntity.getMetaMachine();
        if (!(metaMachine instanceof WorkableElectricMultiblockMachine machine)) {
            return;
        }
        if (!isStellarForge(machine)) {
            return;
        }
        Level level = blockEntity.getLevel();
        boolean active = machine.isFormed() && machine.getRecipeLogic() != null && machine.getRecipeLogic().isWorking();
        if (!active && !(level instanceof TrackedDummyWorld)) {
            return;
        }
        BlockPos center = RelativeDirection.offsetPos(
            BlockPos.ZERO,
            machine.getFrontFacing(),
            machine.getUpwardsFacing(),
            machine.isFlipped(),
            OFF_U,
            0,
            OFF_D
        );
        if (level != null && !(level instanceof TrackedDummyWorld)) {
            Vec3 vortexCenter = Vec3.atCenterOf(blockEntity.getBlockPos().offset(center));
            StellarForgeVortexFX.Key key = new StellarForgeVortexFX.Key(level.dimension(), blockEntity.getBlockPos());
            StellarFxManager.upsert(
                key,
                () -> new StellarForgeVortexFX(
                    key.dimension(),
                    key.machinePos(),
                    vortexCenter,
                    machine.getFrontFacing(),
                    BAND_ANGLE,
                    DECAY_RADIUS,
                    DISAPPEAR_RADIUS
                ),
                fx -> fx.refresh(
                    vortexCenter,
                    machine.getFrontFacing(),
                    BAND_ANGLE,
                    DECAY_RADIUS,
                    DISAPPEAR_RADIUS
                )
            );
        }
    }

    private static boolean isStellarForge(MetaMachine machine) {
        if (machine.getDefinition() == null) {
            return false;
        }
        ResourceLocation id = machine.getDefinition().getId();
        return id != null && "gtceu".equals(id.getNamespace()) && "stellar_forge".equals(id.getPath());
    }

    @Override
    public boolean hasTESR(BlockEntity blockEntity) {
        return true;
    }

    @Override
    public boolean isGlobalRenderer(BlockEntity blockEntity) {
        return true;
    }

    @Override
    public int getViewDistance() {
        return 256;
    }
}
