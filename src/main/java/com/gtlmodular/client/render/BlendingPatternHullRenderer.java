package com.gtlmodular.client.render;

import com.gregtechceu.gtceu.api.machine.MachineDefinition;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.machine.feature.multiblock.IMultiController;
import com.gregtechceu.gtceu.api.machine.feature.multiblock.IMultiPart;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelState;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;

import com.gtladd.gtladditions.client.render.machine.OverlayHullMachineRenderer;
import com.gtlmodular.common.machine.MoltenPatternAssemblyPartMachine;

import java.util.List;

public class BlendingPatternHullRenderer extends OverlayHullMachineRenderer {

    public BlendingPatternHullRenderer(ResourceLocation hull, ResourceLocation overlay) {
        super(hull, overlay);
    }

    @Override
    public void renderMachine(
        List<BakedQuad> quads,
        MachineDefinition definition,
        MetaMachine machine,
        Direction frontFacing,
        Direction side,
        RandomSource rand,
        Direction facing,
        ModelState modelState
    ) {
        try {
            if (
                MoltenPatternAssemblyPartMachine.BLEND_WITH_CASING &&
                    machine instanceof MoltenPatternAssemblyPartMachine part && part.isFormed()
            ) {
                BlockState casing = resolveCasingState(part, side);
                if (casing != null) {
                    BakedModel model = Minecraft.getInstance().getBlockRenderer().getBlockModel(casing);
                    if (model != null) {
                        quads.addAll(model.getQuads(casing, side, rand));
                        if (side != null && frontFacing != null && side == frontFacing) {
                            try {
                                BakedModel own = getRotatedModel(side);
                                if (own != null) {
                                    quads.addAll(own.getQuads(null, side, rand));
                                }
                            } catch (Throwable ignored) {}
                        }
                        return;
                    }
                }
            }
        } catch (Throwable ignored) {}
        super.renderMachine(
            quads, definition, machine, frontFacing, side, rand, facing, modelState
        );
    }

    private static BlockState resolveCasingState(
        MoltenPatternAssemblyPartMachine part, Direction side
    ) {
        try {
            for (IMultiController controller : part.getControllers()) {
                try {
                    BlockState st = controller.getPartAppearance(
                        (IMultiPart) part, side, part.getBlockState(), part.getPos()
                    );
                    if (st != null && !st.isAir()) {
                        return st;
                    }
                } catch (Throwable ignored) {}
            }
        } catch (Throwable ignored) {}
        return null;
    }
}
