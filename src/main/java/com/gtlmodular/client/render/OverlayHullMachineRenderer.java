package com.gtlmodular.client.render;

import com.gregtechceu.gtceu.api.machine.MachineDefinition;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.client.renderer.machine.MachineRenderer;
import com.lowdragmc.lowdraglib.client.renderer.impl.IModelRenderer;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.ModelState;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * 「机壳模型 + 正面覆层」渲染器。
 *
 * <p>3.6 的 gtladditions 自带 {@code OverlayHullMachineRenderer}；3.3-fix15 没有这个类，
 * 这里按同一用途在本地实现：默认画机壳模型，正面（{@code side == frontFacing}）再叠一层覆层模型。
 *
 * <p>只影响客户端外观，不参与任何逻辑/存档；3.6 恢复时可直接换回上游类。
 */
@OnlyIn(Dist.CLIENT)
public class OverlayHullMachineRenderer extends MachineRenderer {

    private final IModelRenderer overlayModel;

    public OverlayHullMachineRenderer(ResourceLocation hull, ResourceLocation overlay) {
        super(hull);
        this.overlayModel = new IModelRenderer(overlay);
    }

    public OverlayHullMachineRenderer(ResourceLocation hull, ResourceLocation overlay,
                                      ResourceLocation ignoredA, ResourceLocation ignoredB) {
        this(hull, overlay);
    }

    @Override
    public void renderMachine(List<BakedQuad> quads, MachineDefinition definition, @Nullable MetaMachine machine,
                              Direction frontFacing, @Nullable Direction side, RandomSource rand,
                              @Nullable Direction modelFacing, ModelState modelState) {
        super.renderMachine(quads, definition, machine, frontFacing, side, rand, modelFacing, modelState);
        if (side != null && side == frontFacing && machine != null) {
            quads.addAll(overlayModel.renderModel(
                    machine.getLevel(), machine.getPos(), machine.getBlockState(), side, rand));
        }
    }

    @Override
    public TextureAtlasSprite getParticleTexture() {
        return overlayModel.getParticleTexture();
    }
}
