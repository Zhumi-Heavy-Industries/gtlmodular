package com.gtlmodular.common.machine.engine;

import com.gregtechceu.gtceu.api.capability.recipe.FluidRecipeCapability;
import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.capability.recipe.IRecipeHandler;
import com.gregtechceu.gtceu.api.capability.recipe.ItemRecipeCapability;
import com.gregtechceu.gtceu.api.capability.recipe.RecipeCapability;
import com.gregtechceu.gtceu.api.machine.feature.IRecipeLogicMachine;
import com.gregtechceu.gtceu.api.machine.feature.multiblock.IMultiController;
import com.gregtechceu.gtceu.api.machine.feature.multiblock.IMultiPart;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.content.Content;
import com.gregtechceu.gtceu.api.recipe.ingredient.FluidIngredient;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraftforge.registries.ForgeRegistries;

import appeng.api.crafting.IPatternDetails;
import appeng.api.networking.crafting.ICraftingProvider;
import com.google.common.collect.Table;
import com.lowdragmc.lowdraglib.side.fluid.FluidStack;
import org.gtlcore.gtlcore.api.capability.IMERecipeHandler;
import org.gtlcore.gtlcore.api.machine.trait.MEPart.IMEPatternPartMachine;
import org.gtlcore.gtlcore.common.machine.multiblock.part.ae.MEPatternBufferProxyPartMachine;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

final class BatchSupport {

    private BatchSupport() {}

    static boolean hasMePatternPart(IRecipeLogicMachine machine) {
        try {
            if (machine.self() instanceof IMultiController controller && controller.isFormed()) {
                for (IMultiPart part : controller.getParts()) {
                    if (part instanceof IMEPatternPartMachine) {
                        return true;
                    }
                }
            }
        } catch (Throwable ignored) {}
        return false;
    }

    static boolean hasWaitingMePattern(IRecipeLogicMachine machine) {
        try {
            if (machine.self() instanceof IMultiController controller && controller.isFormed()) {
                for (IMultiPart part : controller.getParts()) {
                    if (part instanceof ICraftingProvider provider && hasAvailablePattern(provider)) {
                        return true;
                    }
                    if (
                        part instanceof MEPatternBufferProxyPartMachine proxy && hasAvailablePattern(proxy.getBuffer())
                    ) {
                        return true;
                    }
                    if (part instanceof IMEPatternPartMachine me && hasActiveMeSlot(me)) {
                        return true;
                    }
                }
            }
        } catch (Throwable ignored) {
            // 拿不到部件表就不拦（宁可多扫，绝不因此把该跑的单挡住）
        }
        return false;
    }

    private static boolean hasAvailablePattern(ICraftingProvider provider) {
        if (provider == null) {
            return false;
        }
        try {
            List<IPatternDetails> patterns = provider.getAvailablePatterns();
            return patterns != null && !patterns.isEmpty();
        } catch (Throwable ignored) {
            return false;
        }
    }

    static boolean hasActiveMeSlot(IMEPatternPartMachine me) {
        try {
            var pair = me.getMERecipeHandlerTraits();
            return pair != null && (hasActiveSlot(pair.left()) || hasActiveSlot(pair.right()));
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static boolean hasActiveSlot(Object handler) {
        if (!(handler instanceof IMERecipeHandler<?, ?> meHandler)) {
            return false;
        }
        try {
            int[] slots = meHandler.getActiveSlots();
            return slots != null && slots.length > 0;
        } catch (Throwable ignored) {
            return false;
        }
    }

    static String describeInputCaps(IRecipeLogicMachine machine) {
        try {
            Table<IO, RecipeCapability<?>, List<IRecipeHandler<?>>> proxy = machine.getCapabilitiesProxy();
            if (proxy == null) {
                return "能力表=null";
            }
            Map<RecipeCapability<?>, List<IRecipeHandler<?>>> in = proxy.row(IO.IN);
            if (in == null) {
                return "IN能力表=null";
            }
            int itemHandlers = 0;
            int fluidHandlers = 0;
            int itemContent = 0;
            int fluidContent = 0;
            for (Map.Entry<RecipeCapability<?>, List<IRecipeHandler<?>>> entry : in.entrySet()) {
                RecipeCapability<?> cap = entry.getKey();
                if (cap != ItemRecipeCapability.CAP && cap != FluidRecipeCapability.CAP) {
                    continue;
                }
                for (IRecipeHandler<?> handler : entry.getValue()) {
                    if (cap == ItemRecipeCapability.CAP) {
                        itemHandlers++;
                    } else {
                        fluidHandlers++;
                    }
                    for (Object content : handler.getContents()) {
                        if (content instanceof ItemStack stack && !stack.isEmpty()) {
                            itemContent++;
                        } else if (content instanceof FluidStack fluid && fluid.getAmount() > 0) {
                            fluidContent++;
                        }
                    }
                }
            }
            return "IN能力=" + in.size() + " 物品仓=" + itemHandlers + " 流体仓=" + fluidHandlers + " 物品条目=" + itemContent +
                " 流体条目=" + fluidContent + " 样板仓=" + (hasMePatternPart(machine) ? "有" : "无");
        } catch (Throwable t) {
            return "输入仓探测异常:" + t.getClass().getSimpleName();
        }
    }

    static String describeOutputs(GTRecipe recipe) {
        if (recipe == null) {
            return "?";
        }
        try {
            List<String> out = new ArrayList<>();
            for (Content c : recipe.getOutputContents(ItemRecipeCapability.CAP)) {
                Object inner = ItemRecipeCapability.CAP.of(c.getContent());
                if (inner instanceof Ingredient ingredient && ingredient.getItems().length > 0) {
                    ItemStack stack = ingredient.getItems()[0];
                    out.add(
                        BuiltInRegistries.ITEM.getKey(stack.getItem()).toString() + "×" + stack.getCount()
                    );
                }
            }
            for (Content c : recipe.getOutputContents(FluidRecipeCapability.CAP)) {
                Object inner = FluidRecipeCapability.CAP.of(c.getContent());
                if (inner instanceof FluidIngredient fluid && fluid.getStacks().length > 0) {
                    out.add(
                        ForgeRegistries.FLUIDS
                            .getKey(fluid.getStacks()[0].getFluid())
                            .toString() + "×" + fluid.getAmount() + "mB"
                    );
                }
            }
            if (out.isEmpty()) {
                return "无";
            }
            if (out.size() <= 4) {
                return String.join(" ", out);
            }
            return String.join(" ", out.subList(0, 4)) + " …(共 " + out.size() + " 项)";
        } catch (Throwable t) {
            return "?";
        }
    }

    static String reasonText(GTRecipe.ActionResult result) {
        try {
            if (result != null && result.reason() != null) {
                Component reason = result.reason().get();
                if (reason != null) {
                    return reason.getString()
                        .replace("gtceu.recipe_logic.insufficient_in", "输入不足")
                        .replace("gtceu.recipe_logic.insufficient_out", "输出不足")
                        .replace("gtceu.recipe_logic.insufficient", "不足")
                        .replace(": item", ": 物品")
                        .replace(": fluid", ": 流体");
                }
            }
        } catch (Throwable ignored) {}
        return null;
    }
}
