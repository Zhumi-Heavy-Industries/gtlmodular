package com.gtlmodular.common.compat;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;
import org.jetbrains.annotations.Nullable;

/**
 * 3.6 独有物品的按 id 引用。
 *
 * <p>3.3-fix15 的 {@code GTLAddItems} 里没有「相对论级热容」这个物品（3.6 才加），
 * 但冷却塔那台机器的热容嵌入机制本身与 ADD 版本无关。这里改成注册表按 id 现取：
 * 物品不存在 ⇒ 返回 {@code null}，调用方静默跳过该分支（3.3 下就是「没有这个机制」）。
 */
public final class AddItemRefs {

    private static final ResourceLocation RELATIVISTIC_HEAT_CAPACITOR =
            new ResourceLocation("gtladditions", "relativistic_heat_capacitor");

    private AddItemRefs() {
    }

    @Nullable
    public static Item relativisticHeatCapacitor() {
        return ForgeRegistries.ITEMS.getValue(RELATIVISTIC_HEAT_CAPACITOR);
    }

    public static boolean isRelativisticHeatCapacitor(ItemStack stack) {
        Item item = relativisticHeatCapacitor();
        return item != null && stack.is(item);
    }
}
