package com.gtlmodular.common.data.tentacle;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.data.RotationState;
import com.gregtechceu.gtceu.api.machine.MultiblockMachineDefinition;
import com.gregtechceu.gtceu.api.recipe.GTRecipeType;
import com.gregtechceu.gtceu.api.recipe.OverclockingLogic;
import com.gregtechceu.gtceu.api.registry.GTRegistries;
import com.gregtechceu.gtceu.common.data.GTRecipeModifiers;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.registries.ForgeRegistries;

import com.gtlmodular.GTLModular;
import com.gtlmodular.common.data.GTLModularMachines;
import com.gtlmodular.common.machine.tentacle.NyarlathotepsTentacleMachine;

import java.util.ArrayList;
import java.util.List;

public final class NyarlathotepsTentacleMachines {

    private static final ResourceLocation[] RECIPE_TYPE_IDS = {
        new ResourceLocation("gtceu", "suprachronal_assembly_line"),
        new ResourceLocation("gtceu", "assembly_line"),
        new ResourceLocation("gtceu", "circuit_assembly_line"),
    };

    public static final ResourceLocation CASING_TEXTURE = new ResourceLocation("gtlcore", "block/molecular_casing");
    public static final ResourceLocation OVERLAY_TEXTURE = new ResourceLocation(
        "gtceu", "block/multiblock/fusion_reactor"
    );

    public static MultiblockMachineDefinition NYARLATHOTEPS_TENTACLE;

    private NyarlathotepsTentacleMachines() {}

    public static void register() {
        List<GTRecipeType> types = new ArrayList<>();
        for (ResourceLocation id : RECIPE_TYPE_IDS) {
            GTRecipeType type = GTRegistries.RECIPE_TYPES.get(id);
            if (type == null) {
                GTLModular.LOGGER.warn("[gtlmodular] 奈亚拉托提普之触：配方表 {} 未注册，跳过", id);
            } else {
                types.add(type);
            }
        }
        if (types.isEmpty()) {

            return;
        }

        NYARLATHOTEPS_TENTACLE = GTLModularMachines.REGISTRATE
            .multiblock("nyarlathoteps_tentacle", NyarlathotepsTentacleMachine::new)
            .rotationState(RotationState.ALL)
            .tier(GTValues.UEV)
            .recipeTypes(types.toArray(new GTRecipeType[0]))
            .recipeModifier(
                GTRecipeModifiers.ELECTRIC_OVERCLOCK.apply(
                    new OverclockingLogic(
                        1.0,
                        OverclockingLogic.PERFECT_DURATION_FACTOR,
                        false
                    )
                )
            )
            .appearanceBlock(NyarlathotepsTentacleMachines::appearanceBlock)
            .pattern(NyarlathotepsTentacleStructures::build)
            .workableCasingRenderer(CASING_TEXTURE, OVERLAY_TEXTURE)
            .langValue("奈亚拉托提普之触")
            .tooltips(tooltips())
            .register();
    }

    private static Component[] tooltips() {
        Component[] lines = new Component[TOOLTIP_LINES];
        for (int i = 0; i < lines.length; i++) {
            lines[i] = Component.translatable("gtlmodular.nyarlathoteps_tentacle.tooltip." + i);
        }
        return lines;
    }

    private static final int TOOLTIP_LINES = 4;

    private static Block appearanceBlock() {
        Block block = ForgeRegistries.BLOCKS.getValue(
            new ResourceLocation("gtlcore", "molecular_casing")
        );
        if (block == null || block == Blocks.AIR) {

            return TentacleBlocks.LASER_CASING.get();
        }
        return block;
    }
}
