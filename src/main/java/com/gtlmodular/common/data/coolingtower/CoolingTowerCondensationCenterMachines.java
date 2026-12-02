package com.gtlmodular.common.data.coolingtower;

import com.gregtechceu.gtceu.api.capability.IParallelHatch;
import com.gregtechceu.gtceu.api.data.RotationState;
import com.gregtechceu.gtceu.api.machine.MultiblockMachineDefinition;
import com.gregtechceu.gtceu.api.machine.feature.multiblock.IMultiController;
import com.gregtechceu.gtceu.api.machine.feature.multiblock.IMultiPart;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.GTRecipeType;
import com.gregtechceu.gtceu.common.data.GTRecipeModifiers;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.registries.ForgeRegistries;

import com.gtladd.gtladditions.common.recipe.GTLAddRecipesTypes;
import com.gtlmodular.client.renderer.CoolingTowerCasingRenderer;
import com.gtlmodular.common.data.GTLModularMachines;
import com.gtlmodular.common.machine.coolingtower.CoolingTowerCondensationCenterMachine;
import com.gtlmodular.common.machine.fuel.OverclockProfiles;

public final class CoolingTowerCondensationCenterMachines {

    private CoolingTowerCondensationCenterMachines() {}

    public static final ResourceLocation CASING_TEXTURE = new ResourceLocation("gtlcore", "block/cold_ice_casing");
    public static final ResourceLocation OVERLAY_TEXTURE = new ResourceLocation(
        "gtceu", "block/multiblock/vacuum_freezer"
    );

    public static MultiblockMachineDefinition COOLING_TOWER_CONDENSATION_CENTER;

    /** 注册（仅在 GTM 机器注册窗口内调用）。 */
    public static void register() {
        GTRecipeType antientropy = GTLAddRecipesTypes.INSTANCE.getANTIENTROPY_CONDENSATION();

        COOLING_TOWER_CONDENSATION_CENTER = GTLModularMachines.REGISTRATE
            .multiblock(
                "cooling_tower_condensation_center",
                CoolingTowerCondensationCenterMachine::new
            )
            .langValue("超级大冰箱")
            .rotationState(RotationState.NON_Y_AXIS)
            .allowExtendedFacing(false)
            .recipeType(antientropy)
            .tooltips(tooltips())
            // 否则「修改器 × 引擎」会重复放大。
            .recipeModifier(
                (machine, recipe, params, result) -> {
                    GTRecipe processed = OverclockProfiles.apply(
                        machine, recipe, params, result
                    );
                    if (processed == null) {
                        return null;
                    }
                    processed = CoolingTowerCondensationCenterMachine
                        .applyTimeOverclockForFreeRecipes(
                            processed, machine
                        );
                    if (machine instanceof CoolingTowerCondensationCenterMachine tower) {
                        if (tower.hasRelativisticHeatCapacitor()) {
                            processed = CoolingTowerCondensationCenterMachine
                                .applyHeatCapacitorEu(processed);
                        }
                        if (tower.threadHatchThreads() > 0) {
                            return processed;
                        }
                    }
                    if (machine instanceof IMultiController controller) {
                        boolean hasParallelHatch = false;
                        int maxParallel = 0;
                        for (IMultiPart part : controller.getParts()) {
                            if (part instanceof IParallelHatch hatch) {
                                hasParallelHatch = true;
                                maxParallel = Math.max(
                                    maxParallel,
                                    hatch.getCurrentParallel()
                                );
                            }
                        }
                        if (hasParallelHatch && maxParallel <= 0) {
                            return processed;
                        }
                    }
                    return GTRecipeModifiers.PARALLEL_HATCH.apply(
                        machine, processed, params, result
                    );
                }
            )
            .appearanceBlock(
                () -> blockOr("gtlcore", "cold_ice_casing", Blocks.IRON_BLOCK)
            )
            .pattern(CoolingTowerCondensationCenterStructures::build)
            .renderer(
                () -> new CoolingTowerCasingRenderer(
                    CASING_TEXTURE, OVERLAY_TEXTURE
                )
            )
            .register();
    }

    private static final int TOOLTIP_LINES = 4;

    private static Component[] tooltips() {
        Component[] lines = new Component[TOOLTIP_LINES];
        for (int i = 0; i < lines.length; i++) {
            lines[i] = Component.translatable(
                "gtlmodular.cooling_tower_condensation_center.tooltip." + i
            );
        }
        return lines;
    }

    private static Block blockOr(String namespace, String path, Block fallback) {
        Block block = ForgeRegistries.BLOCKS.getValue(new ResourceLocation(namespace, path));
        if (block == null || block == Blocks.AIR) {

            return fallback;
        }
        return block;
    }
}
