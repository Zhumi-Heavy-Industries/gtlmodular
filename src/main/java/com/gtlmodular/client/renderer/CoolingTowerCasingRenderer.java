package com.gtlmodular.client.renderer;

import com.gregtechceu.gtceu.client.renderer.machine.WorkableCasingMachineRenderer;

import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

@OnlyIn(Dist.CLIENT)
public class CoolingTowerCasingRenderer extends WorkableCasingMachineRenderer {

    public CoolingTowerCasingRenderer(ResourceLocation baseCasing, ResourceLocation overlayModel) {
        super(baseCasing, overlayModel);
    }

    @Override
    public boolean reBakeCustomQuads() {
        return true;
    }
}
