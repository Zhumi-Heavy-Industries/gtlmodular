package com.gtlmodular.common.data.hpfc;

import com.gregtechceu.gtceu.api.data.RotationState;
import com.gregtechceu.gtceu.api.machine.MultiblockMachineDefinition;
import com.gregtechceu.gtceu.api.recipe.GTRecipeType;
import com.gregtechceu.gtceu.api.recipe.OverclockingLogic;
import com.gregtechceu.gtceu.api.registry.GTRegistries;
import com.gregtechceu.gtceu.common.data.GTBlocks;
import com.gregtechceu.gtceu.common.data.GTRecipeModifiers;
import com.gregtechceu.gtceu.utils.FormattingUtil;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraftforge.registries.ForgeRegistries;

import com.gtlmodular.GTLModular;
import com.gtlmodular.common.data.GTLModularMachines;
import com.gtlmodular.common.machine.hpfc.HyperdimensionalPlasmaFusionCoreMachine;

import java.util.ArrayList;
import java.util.List;

public final class HpfcMachines {

    private HpfcMachines() {}

    /** GTO 原机的两张配方表（按 id 现取，避免本模组硬依赖 gtlcore 的类）。 */
    private static final ResourceLocation[] RECIPE_TYPE_IDS = {
        new ResourceLocation("gtceu", "dimensionally_transcendent_plasma_forge"),
        new ResourceLocation("gtceu", "stellar_forge"),
    };

    public static final ResourceLocation CASING_TEXTURE = new ResourceLocation(
        "gtlcore", "block/casings/dimensionally_transcendent_casing"
    );
    public static final ResourceLocation OVERLAY_TEXTURE = new ResourceLocation(
        "gtceu", "block/multiblock/dimensionally_transcendent_plasma_forge"
    );

    public static MultiblockMachineDefinition HYPERDIMENSIONAL_PLASMA_FUSION_CORE;

    /** 注册（仅在 GTM 机器注册窗口内调用）。 */
    public static void register() {
        List<GTRecipeType> types = new ArrayList<>();
        for (ResourceLocation id : RECIPE_TYPE_IDS) {
            GTRecipeType type = GTRegistries.RECIPE_TYPES.get(id);
            if (type == null) {
                GTLModular.warnOnce("[gtlmodular] 高维等离子聚变核心：配方表 {} 未注册，跳过", id);
            } else {
                types.add(type);
            }
        }
        if (types.isEmpty()) {

            return;
        }

        HpfcBlocks.init();

        HYPERDIMENSIONAL_PLASMA_FUSION_CORE = GTLModularMachines.REGISTRATE
            .multiblock(
                "hyperdimensional_plasma_fusion_core",
                HyperdimensionalPlasmaFusionCoreMachine::new
            )
            .langValue("高维等离子聚变核心")
            .rotationState(RotationState.NON_Y_AXIS)
            .allowExtendedFacing(false)
            .recipeTypes(types.toArray(new GTRecipeType[0]))
            .tooltips(tooltips())
            // 这里**不再**挂 GTRecipeModifiers.PARALLEL_HATCH —— 否则「修改器 × 引擎」会重复放大。
            .recipeModifier(
                GTRecipeModifiers.ELECTRIC_OVERCLOCK.apply(
                    OverclockingLogic.PERFECT_OVERCLOCK_SUBTICK
                )
            )
            .appearanceBlock(
                () -> blockOr(
                    "gtlcore",
                    "dimensionally_transcendent_casing",
                    GTBlocks.HIGH_POWER_CASING.get()
                )
            )
            .pattern(HpfcStructures::build)
            .additionalDisplay(
                (controller, components) -> {
                    if (controller.isFormed() && controller instanceof HyperdimensionalPlasmaFusionCoreMachine core) {
                        components.add(
                            Component.translatable(
                                "gtceu.multiblock.blast_furnace.max_temperature",
                                Component.literal(
                                    FormattingUtil
                                        .formatNumbers(
                                            core
                                                .coilTemperature()
                                        ) + "K"
                                )
                                    .withStyle(ChatFormatting.BLUE)
                            )
                        );
                    }
                }
            )
            .workableCasingRenderer(CASING_TEXTURE, OVERLAY_TEXTURE)
            .register();
    }

    private static final int TOOLTIP_LINES = 3;

    private static Component[] tooltips() {
        Component[] lines = new Component[TOOLTIP_LINES];
        for (int i = 0; i < lines.length; i++) {
            lines[i] = Component.translatable(
                "gtlmodular.hyperdimensional_plasma_fusion_core.tooltip." + i
            );
        }
        return lines;
    }

    private static Block blockOr(String namespace, String path, Block fallback) {
        Block block = ForgeRegistries.BLOCKS.getValue(new ResourceLocation(namespace, path));
        if (block == null) {

            return fallback;
        }
        return block;
    }
}
