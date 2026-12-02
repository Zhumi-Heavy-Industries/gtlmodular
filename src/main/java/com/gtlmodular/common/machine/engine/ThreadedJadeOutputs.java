package com.gtlmodular.common.machine.engine;

import com.gregtechceu.gtceu.api.machine.trait.RecipeLogic;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.utils.GTUtil;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;

import com.gtlmodular.common.machine.nanochip.NanochipRecipeOutputs;
import com.lowdragmc.lowdraglib.side.fluid.FluidStack;

import java.util.LinkedHashMap;
import java.util.Map;

public final class ThreadedJadeOutputs {

    private static final String KEY_OUTPUT_ITEMS = "OutputItems";
    private static final String KEY_OUTPUT_FLUIDS = "OutputFluids";

    private ThreadedJadeOutputs() {}

    private static final class Total {

        long amount;
        final String id;
        final Object sample;

        Total(long amount, String id, Object sample) {
            this.amount = amount;
            this.id = id;
            this.sample = sample;
        }
    }

    public static void rewrite(CompoundTag data, RecipeLogic recipeLogic) {
        if (data == null || !(recipeLogic instanceof IThreadBatchLogic batchLogic)) {
            return;
        }
        if (batchLogic.runningBatches() <= 0) {
            return;
        }

        Map<String, Total> items = new LinkedHashMap<>();
        Map<String, Total> fluids = new LinkedHashMap<>();
        try {
            for (ThreadedRecipeLogic.BatchView view : batchLogic.snapshotBatches()) {
                GTRecipe recipe = view == null ? null : view.recipe();
                if (recipe == null) {
                    continue;
                }
                for (NanochipRecipeOutputs.OutputView out : NanochipRecipeOutputs.itemOutputs(recipe)) {
                    merge(items, out, out.content());
                }
                for (NanochipRecipeOutputs.OutputView out : NanochipRecipeOutputs.fluidOutputs(recipe)) {
                    merge(fluids, out, out.content());
                }
            }
        } catch (Throwable t) {
            return;
        }
        if (items.isEmpty() && fluids.isEmpty()) {
            return;
        }

        ListTag itemTags = itemTags(items);
        ListTag fluidTags = fluidTags(fluids);
        data.remove(KEY_OUTPUT_ITEMS);
        data.remove(KEY_OUTPUT_FLUIDS);
        if (!itemTags.isEmpty()) {
            data.put(KEY_OUTPUT_ITEMS, itemTags);
        }
        if (!fluidTags.isEmpty()) {
            data.put(KEY_OUTPUT_FLUIDS, fluidTags);
        }
    }

    private static void merge(
        Map<String, Total> map, NanochipRecipeOutputs.OutputView out, Object content
    ) {
        if (out == null || out.id() == null || out.id().isEmpty() || out.amount() <= 0L) {
            return;
        }
        String key = out.id() + '|' + contentKey(content);
        Total total = map.get(key);
        if (total == null) {
            map.put(key, new Total(out.amount(), out.id(), content));
            return;
        }
        long sum = total.amount + out.amount();
        total.amount = sum < 0L ? Long.MAX_VALUE : sum;
    }

    /** NBT 串（没有就是空串）—— 用来区分「同注册名、不同材质/NBT」的产物。 */
    private static String contentKey(Object content) {
        try {
            if (content instanceof ItemStack stack) {
                return String.valueOf(stack.getTag());
            }
            if (content instanceof FluidStack fluid) {
                return String.valueOf(fluid.getTag());
            }
        } catch (Throwable ignored) {
            // 取不到 NBT 就按「无 NBT」归组
        }
        return "";
    }

    private static ListTag itemTags(Map<String, Total> items) {
        ListTag tags = new ListTag();
        for (Total total : items.values()) {
            try {
                ItemStack stack = null;
                if (total.sample instanceof ItemStack sample && !sample.isEmpty()) {
                    stack = sample.copy();
                } else {
                    ResourceLocation id = ResourceLocation.tryParse(total.id);
                    Item item = id == null ? null : BuiltInRegistries.ITEM.get(id);
                    if (item != null) {
                        stack = new ItemStack(item);
                        if (stack.isEmpty()) {
                            stack = null;
                        }
                    }
                }
                if (stack == null || stack.isEmpty()) {
                    continue;
                }
                stack.setCount(
                    (int) Math.max(1L, Math.min((long) Integer.MAX_VALUE, total.amount))
                );
                CompoundTag tag = new CompoundTag();
                GTUtil.saveItemStack(stack, tag);
                tags.add(tag);
            } catch (Throwable ignored) {}
        }
        return tags;
    }

    private static ListTag fluidTags(Map<String, Total> fluids) {
        ListTag tags = new ListTag();
        for (Total total : fluids.values()) {
            try {
                long amount = Math.max(1L, total.amount);
                FluidStack stack = null;
                if (total.sample instanceof FluidStack sample && !sample.isEmpty()) {
                    stack = FluidStack.create(sample.getRawFluid(), amount, sample.getTag());
                } else {
                    ResourceLocation id = ResourceLocation.tryParse(total.id);
                    Fluid fluid = id == null ? null : BuiltInRegistries.FLUID.get(id);
                    if (fluid != null && fluid != Fluids.EMPTY) {
                        stack = FluidStack.create(fluid, amount);
                    }
                }
                if (stack == null || stack.isEmpty()) {
                    continue;
                }
                tags.add(stack.saveToTag(new CompoundTag()));
            } catch (Throwable ignored) {}
        }
        return tags;
    }
}
