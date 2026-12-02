package com.gtlmodular.common.machine.engine;

import com.gregtechceu.gtceu.api.capability.recipe.EURecipeCapability;
import com.gregtechceu.gtceu.api.capability.recipe.RecipeCapability;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.RecipeHelper;
import com.gregtechceu.gtceu.api.recipe.content.Content;
import com.gregtechceu.gtceu.data.recipe.builder.GTRecipeBuilder;

import net.minecraft.nbt.CompoundTag;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

final class RecipeMerger {

    private RecipeMerger() {}

    static GTRecipe merge(List<GTRecipe> recipes) {
        if (recipes == null || recipes.isEmpty()) {
            return null;
        }
        GTRecipe first = null;
        for (GTRecipe r : recipes) {
            if (r != null) {
                first = r;
                break;
            }
        }
        if (first == null || first.recipeType == null) {
            return null;
        }
        GTRecipeBuilder builder = new GTRecipeBuilder(first, first.recipeType);
        GTRecipe merged = builder.buildRawRecipe();
        merged.id = first.id;
        // 否则第一条会被算两遍（输入翻倍 ⇒ 又变「合并后输入不足」）。
        merged.inputs.clear();
        merged.outputs.clear();
        merged.tickInputs.clear();
        merged.tickOutputs.clear();
        // 合并体不该继承第一条的（否则第一条的温度/等级条件会卡住整条合并配方）。
        merged.conditions.clear();
        merged.data = new CompoundTag();
        int duration = 0;
        long totalEu = 0L;
        boolean hasEu = false;
        for (GTRecipe recipe : recipes) {
            if (recipe == null) {
                continue;
            }
            mergeContents(merged.inputs, recipe.inputs);
            mergeContents(merged.outputs, recipe.outputs);
            mergeContents(merged.tickOutputs, recipe.tickOutputs);
            mergeTickInputsSkippingEu(merged.tickInputs, recipe.tickInputs);
            duration += recipe.duration;
            long eut = RecipeHelper.getInputEUt(recipe);
            if (eut != 0L) {
                totalEu += eut * (long) recipe.duration;
                hasEu = true;
            }
        }
        if (merged.inputs.isEmpty() && merged.outputs.isEmpty()) {
            return null;
        }
        if (duration <= 0) {
            duration = 1;
        }
        merged.duration = duration;
        if (hasEu) {
            long flatEut = Math.max(1L, totalEu / (long) duration);
            merged.tickInputs.put(
                EURecipeCapability.CAP,
                List.of(new Content(flatEut, 10000, 10000, 0, null, null))
            );
        }
        return merged;
    }

    private static void mergeTickInputsSkippingEu(
        Map<RecipeCapability<?>, List<Content>> target,
        Map<RecipeCapability<?>, List<Content>> source
    ) {
        for (Map.Entry<RecipeCapability<?>, List<Content>> entry : source.entrySet()) {
            if (entry.getKey() == EURecipeCapability.CAP) {
                continue;
            }
            mergeOneCapability(target, entry);
        }
    }

    private static void mergeContents(
        Map<RecipeCapability<?>, List<Content>> target,
        Map<RecipeCapability<?>, List<Content>> source
    ) {
        for (Map.Entry<RecipeCapability<?>, List<Content>> entry : source.entrySet()) {
            mergeOneCapability(target, entry);
        }
    }

    private static void mergeOneCapability(
        Map<RecipeCapability<?>, List<Content>> target,
        Map.Entry<RecipeCapability<?>, List<Content>> entry
    ) {
        List<Content> list = target.computeIfAbsent(entry.getKey(), k -> new ArrayList<>());
        List<Content> incoming = entry.getValue();
        if (incoming == null || incoming.isEmpty()) {
            return;
        }
        for (Content content : incoming) {
            if (content != null) {
                list.add(copyContent(entry.getKey(), content));
            }
        }
    }

    /** Content 里可能持有可变对象（ItemStack / FluidStack），合并时必须复制一份，不能共用引用。 */
    private static Content copyContent(RecipeCapability<?> capability, Content content) {
        Object inner = content.content;
        Object copy = inner == null ? null : capability.copyContent(inner);
        return new Content(
            copy,
            content.chance,
            content.maxChance,
            content.tierChanceBoost,
            content.slotName,
            content.uiName
        );
    }
}
