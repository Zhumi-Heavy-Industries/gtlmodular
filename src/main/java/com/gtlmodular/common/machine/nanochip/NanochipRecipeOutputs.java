package com.gtlmodular.common.machine.nanochip;

import com.gregtechceu.gtceu.api.capability.recipe.FluidRecipeCapability;
import com.gregtechceu.gtceu.api.capability.recipe.ItemRecipeCapability;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.content.Content;
import com.gregtechceu.gtceu.api.recipe.ingredient.FluidIngredient;
import com.gregtechceu.gtceu.api.recipe.ingredient.SizedIngredient;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;

import com.lowdragmc.lowdraglib.side.fluid.FluidStack;
import org.gtlcore.gtlcore.api.recipe.ingredient.LongIngredient;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

public final class NanochipRecipeOutputs {

    private NanochipRecipeOutputs() {}

    public static String firstItemOutputId(GTRecipe recipe) {
        Content content = firstItemOutputContent(recipe);
        if (content == null) {
            return null;
        }
        ItemStack stack = itemStackOfContent(content.content);
        if (stack == null || stack.isEmpty()) {
            return null;
        }
        ResourceLocation id;
        try {
            id = BuiltInRegistries.ITEM.getKey(stack.getItem());
        } catch (RuntimeException e) {
            // 注册表自身异常（理论上不可达）⇒ 收敛成"取不到"，绝不掀翻 Jade 的写数据路径。
            return null;
        }
        return id == null ? null : id.toString();
    }

    public static long firstItemOutputAmount(GTRecipe recipe) {
        Content content = firstItemOutputContent(recipe);
        return content == null ? 0L : producedAmountOfContent(content.content);
    }

    private static Content firstItemOutputContent(GTRecipe recipe) {
        if (recipe == null) {
            return null;
        }
        List<Content> outs;
        try {
            outs = recipe.getOutputContents(ItemRecipeCapability.CAP);
        } catch (RuntimeException e) {
            return null;
        }
        if (outs == null || outs.isEmpty()) {
            return null;
        }
        for (Content c : outs) {
            if (c != null && itemStackOfContent(c.content) != null) {
                return c;
            }
        }
        return null;
    }

    private static ItemStack itemStackOfContent(Object content) {
        if (content instanceof ItemStack stack) {
            return stack.isEmpty() ? null : stack;
        }
        if (content instanceof ItemStack[] stacks) {
            for (ItemStack stack : stacks) {
                if (stack != null && !stack.isEmpty()) {
                    return stack;
                }
            }
            return null;
        }
        if (content instanceof Ingredient ingredient) {
            try {
                ItemStack[] stacks = ingredient.getItems();
                if (stacks != null) {
                    for (ItemStack stack : stacks) {
                        if (stack != null && !stack.isEmpty()) {
                            return stack;
                        }
                    }
                }
            } catch (RuntimeException e) {
                return null;
            }
        }
        return null;
    }

    private static long producedAmountOfContent(Object content) {
        if (content instanceof LongIngredient longIngredient) {
            return longIngredient.getActualAmount();
        }
        if (content instanceof SizedIngredient sized) {
            return sized.getAmount();
        }
        ItemStack stack = itemStackOfContent(content);
        return stack == null ? 1L : Math.max(1L, (long) stack.getCount());
    }

    public static List<OutputView> itemOutputs(GTRecipe recipe) {
        List<OutputView> list = new ArrayList<>();
        if (recipe == null) {
            return list;
        }
        try {
            collectItems(list, recipe.getOutputContents(ItemRecipeCapability.CAP), 1L);
            collectItems(
                list,
                recipe.getTickOutputContents(ItemRecipeCapability.CAP),
                Math.max(1L, recipe.duration)
            );
        } catch (RuntimeException ignored) {}
        return list;
    }

    private static void collectItems(List<OutputView> list, List<Content> outs, long multiplier) {
        if (outs == null) {
            return;
        }
        for (Content c : outs) {
            if (c == null) {
                continue;
            }
            ItemStack stack = itemStackOfContent(c.content);
            if (stack == null || stack.isEmpty()) {
                continue;
            }
            ResourceLocation id = BuiltInRegistries.ITEM.getKey(stack.getItem());
            long amount = scaled(producedAmountOfContent(c.content), multiplier);
            if (id != null && amount > 0L) {
                list.add(new OutputView(id.toString(), amount, false, stack));
            }
        }
    }

    public static List<OutputView> fluidOutputs(GTRecipe recipe) {
        List<OutputView> list = new ArrayList<>();
        if (recipe == null) {
            return list;
        }
        try {
            collectFluids(list, recipe.getOutputContents(FluidRecipeCapability.CAP), 1L);
            collectFluids(
                list,
                recipe.getTickOutputContents(FluidRecipeCapability.CAP),
                Math.max(1L, recipe.duration)
            );
        } catch (RuntimeException ignored) {}
        return list;
    }

    private static void collectFluids(List<OutputView> list, List<Content> outs, long multiplier) {
        if (outs == null) {
            return;
        }
        for (Content c : outs) {
            if (c == null) {
                continue;
            }
            FluidIngredient ing = FluidRecipeCapability.CAP.of(c.content);
            if (ing == null) {
                continue;
            }
            long amount = scaled(ing.getAmount(), multiplier);
            FluidStack[] stacks = ing.getStacks();
            if (amount <= 0L || stacks == null || stacks.length == 0) {
                continue;
            }
            ResourceLocation id = BuiltInRegistries.FLUID.getKey(stacks[0].getFluid());
            if (id != null) {
                // 只送注册名会丢掉流体的 NBT 变体/材质信息，贴图与译名都会走样。
                list.add(new OutputView(id.toString(), amount, true, stacks[0]));
            }
        }
    }

    private static long scaled(long amount, long multiplier) {
        if (multiplier <= 1L || amount <= 0L) {
            return amount;
        }
        long value = amount * multiplier;
        return value < 0L ? Long.MAX_VALUE : value;
    }

    public record OutputView(String id, long amount, boolean fluid, @Nullable Object content) {

        /** 兼容旧用法：不带真实对象。 */
        public OutputView(String id, long amount, boolean fluid) {
            this(id, amount, fluid, null);
        }
    }
}
