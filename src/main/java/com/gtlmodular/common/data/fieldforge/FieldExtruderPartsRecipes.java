package com.gtlmodular.common.data.fieldforge;

import com.gregtechceu.gtceu.api.GTCEuAPI;
import com.gregtechceu.gtceu.api.data.chemical.ChemicalHelper;
import com.gregtechceu.gtceu.api.data.chemical.material.Material;
import com.gregtechceu.gtceu.api.data.tag.TagPrefix;
import com.gregtechceu.gtceu.api.recipe.GTRecipeType;
import com.gregtechceu.gtceu.data.recipe.builder.GTRecipeBuilder;

import net.minecraft.data.recipes.FinishedRecipe;
import net.minecraft.world.item.ItemStack;

import com.gtlmodular.GTLModular;

import java.util.function.Consumer;

public final class FieldExtruderPartsRecipes {

    private static final TagPrefix[] PART_FORMS = {
        TagPrefix.rod,
        TagPrefix.plate,
        TagPrefix.bolt,
        TagPrefix.screw,
        TagPrefix.ring,
        TagPrefix.gear,
        TagPrefix.gearSmall,
        TagPrefix.spring,
        TagPrefix.springSmall,
        TagPrefix.foil,
        TagPrefix.frameGt,
        TagPrefix.rotor,
    };

    private static final long INGOTS_PER_FORM = 4L;

    private static final int DURATION = 800;

    private static final long EUT = 491520L;

    private static final long MB_PER_INGOT = 144L;

    private FieldExtruderPartsRecipes() {}

    public static void addRecipes(Consumer<FinishedRecipe> provider) {
        GTRecipeType type = FieldExtruderPartsRecipeTypes.RECIPES();
        if (type == null) {
            GTLModular.LOGGER.warn("[gtlmodular] 零部件加工：配方表尚未注册，跳过配方生成");
            return;
        }

        int generated = 0;
        int noInput = 0;
        int noForm = 0;

        for (Material material : GTCEuAPI.materialManager.getRegisteredMaterials()) {
            if (material == null) {
                continue;
            }
            long ingotAmount = TagPrefix.ingot.getMaterialAmount(material);
            if (ingotAmount <= 0L) {
                continue;
            }

            ItemStack[] outputs = new ItemStack[PART_FORMS.length];
            int formCount = 0;
            for (TagPrefix prefix : PART_FORMS) {
                ItemStack part = ChemicalHelper.get(prefix, material);
                if (part.isEmpty()) {
                    continue;
                }
                long partAmount = prefix.getMaterialAmount(material);
                if (partAmount <= 0L) {
                    continue;
                }
                long count = INGOTS_PER_FORM * ingotAmount / partAmount;
                if (count <= 0L) {
                    continue;
                }
                outputs[formCount++] = part.copyWithCount((int) Math.min(count, 64L));
            }
            if (formCount == 0) {
                noForm++;
                continue;
            }

            long ingots = INGOTS_PER_FORM * formCount;
            ItemStack inputItem = ItemStack.EMPTY;
            long inputFluid = 0L;

            ItemStack ingot = ChemicalHelper.get(TagPrefix.ingot, material);
            if (!ingot.isEmpty()) {
                inputItem = ingot.copyWithCount((int) Math.min(ingots, 64L));
            } else {
                ItemStack gem = ChemicalHelper.get(TagPrefix.gem, material);
                long gemAmount = TagPrefix.gem.getMaterialAmount(material);
                if (!gem.isEmpty() && gemAmount > 0L) {
                    long gemCount = ingots * ingotAmount / gemAmount;
                    if (gemCount > 0L) {
                        inputItem = gem.copyWithCount((int) Math.min(gemCount, 64L));
                    }
                }
            }
            if (inputItem.isEmpty()) {
                // IllegalArgumentException，不是返回 null；必须用 hasFluid() 先判。
                if (!material.hasFluid()) {
                    noInput++;
                    continue;
                }
                inputFluid = ingots * MB_PER_INGOT;
            }

            try {
                GTRecipeBuilder builder = type.recipeBuilder("parts_" + material.getName());
                if (inputFluid > 0L) {
                    builder.inputFluids(material.getFluid(inputFluid));
                } else {
                    builder.inputItems(inputItem);
                }
                for (int i = 0; i < formCount; i++) {
                    builder.outputItems(outputs[i]);
                }
                builder.EUt(EUT).duration(DURATION).save(provider);
                generated++;
            } catch (Throwable t) {
                GTLModular.LOGGER.warn(
                    "[gtlmodular] 零部件加工：生成 {} 的配方失败（已跳过）：{}", material.getName(), t.toString()
                );
            }
        }
    }
}
