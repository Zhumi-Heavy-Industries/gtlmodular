package com.gtlmodular.common.data.nanochip;

import com.gregtechceu.gtceu.api.machine.MultiblockMachineDefinition;

import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLLoadCompleteEvent;

import com.gtlmodular.GTLModular;

import java.util.ArrayList;
import java.util.List;

@Mod.EventBusSubscriber(modid = GTLModular.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class NanochipPreviewSelfCheck {

    private NanochipPreviewSelfCheck() {}

    @SubscribeEvent
    public static void onLoadComplete(FMLLoadCompleteEvent event) {
        List<MultiblockMachineDefinition> defs = new ArrayList<>();
        if (NanochipMachines.NANOCHIP_ASSEMBLY_COMPLEX != null) {
            defs.add(NanochipMachines.NANOCHIP_ASSEMBLY_COMPLEX);
        }
        for (MultiblockMachineDefinition def : NanochipMachines.NANOCHIP_MODULES.values()) {
            if (def != null) {
                defs.add(def);
            }
        }
        if (defs.isEmpty()) {

            return;
        }

        int renderable = 0, withCtrl = 0;
        for (MultiblockMachineDefinition def : defs) {
            boolean render = false;
            int shapes = -1;
            boolean hasController = false;
            String err = null;
            try {
                render = def.isRenderXEIPreview();
            } catch (Throwable t) {
                err = "isRenderXEIPreview 抛异常: " + t;
            }
            try {
                List<?> list = def.getMatchingShapes();
                shapes = list == null ? -1 : list.size();
                hasController = shapes > 0;
            } catch (Throwable t) {
                err = (err == null ? "" : err + "；") + "getMatchingShapes 抛异常: " + t;
            }
            if (render) {
                renderable++;
            }
            if (hasController) {
                withCtrl++;
            }
        }
    }
}
