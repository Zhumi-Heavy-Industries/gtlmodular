package com.gtlmodular.common.data.stellar;

import com.gregtechceu.gtceu.GTCEu;
import com.gregtechceu.gtceu.api.machine.MachineDefinition;
import com.gregtechceu.gtceu.api.machine.MultiblockMachineDefinition;
import com.gregtechceu.gtceu.api.recipe.GTRecipeType;
import com.gregtechceu.gtceu.api.registry.GTRegistries;

import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.fml.event.lifecycle.FMLLoadCompleteEvent;

import com.gtlmodular.GTLModular;
import com.gtlmodular.client.renderer.stellar.StellarForgeFxClient;
import com.gtlmodular.common.machine.stellar.StellarForgeMachine;
import org.gtlcore.gtlcore.common.data.GTLRecipeTypes;

public final class StellarForgeDefinitionSetup {

    private static final String[] TOOLTIP_KEYS = {
        "gtlmodular.machine.stellar_forge.tooltip.section",
        "gtlmodular.machine.stellar_forge.tooltip.tier",
        "gtlmodular.machine.stellar_forge.tooltip.continuous",
        "gtlmodular.machine.stellar_forge.tooltip.explode",
        "gtlmodular.machine.stellar_forge.tooltip.laser",
        "gtlmodular.machine.stellar_forge.tooltip.laser_desc",
        "gtlmodular.machine.stellar_forge.tooltip.recipe",
        "gtlmodular.machine.stellar_forge.tooltip.source",
    };

    /** 幂等闸门：早窗口（机器注册）配置成功后，FMLLoadComplete 的兜底不再重复执行。 */
    private static boolean configured;

    private StellarForgeDefinitionSetup() {}

    public static void configureNow(boolean attachRenderer) {
        if (configured) {
            return;
        }
        MachineDefinition definition = GTRegistries.MACHINES.get(GTCEu.id("stellar_forge"));
        if (!(definition instanceof MultiblockMachineDefinition stellarForge)) {
            GTLModular.LOGGER.warn(
                "[gtlmodular] 找不到 gtceu:stellar_forge（gtlcore 未加载？）⇒ 恒星炎炀锻炉换机/换描述跳过"
            );
            return;
        }
        configured = true;

        stellarForge.setMachineSupplier(StellarForgeMachine::new);

        stellarForge.setRecipeTypes(
            new GTRecipeType[] {
                GTLRecipeTypes.STELLAR_FORGE_RECIPES, GTLRecipeTypes.MAGIC_MANUFACTURER_RECIPES,
            }
        );

        stellarForge.setTooltipBuilder(
            (stack, tooltip) -> {
                for (String key : TOOLTIP_KEYS) {
                    tooltip.add(Component.translatable(key));
                }
            }
        );

        if (attachRenderer) {
            DistExecutor.safeRunWhenOn(Dist.CLIENT, () -> StellarForgeFxClient::attachRenderer);
        }
    }

    @SubscribeEvent
    public static void onLoadComplete(FMLLoadCompleteEvent event) {
        if (configured) {
            return;
        }

        event.enqueueWork(() -> StellarForgeDefinitionSetup.configureNow(false));
    }
}
