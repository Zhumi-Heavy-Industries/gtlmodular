package com.gtlmodular.common.compat.structuretier;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraftforge.registries.ForgeRegistries;
import org.jetbrains.annotations.Nullable;

/**
 * 3.6 {@code TierCost} 的本地替身：只承载「物品 id + 数量」。
 *
 * <p>3.3 下结构等级恒定 1 级，成本不会真的被扣除；保留结构是为了将来能接回 3.6 的升级页。
 */
public final class TierCost {

    public static final Companion Companion = new Companion();

    private final String itemId;
    private final long amount;

    private TierCost(String itemId, long amount) {
        this.itemId = itemId;
        this.amount = amount;
    }

    public String getItemId() {
        return itemId;
    }

    public long getAmount() {
        return amount;
    }

    @Nullable
    public Ingredient getIngredient() {
        Item item = ForgeRegistries.ITEMS.getValue(new ResourceLocation(itemId));
        return item == null ? null : Ingredient.of(item);
    }

    public static final class Companion {
        private Companion() {
        }

        public TierCost of(String itemId, long amount) {
            return new TierCost(itemId, amount);
        }
    }
}
