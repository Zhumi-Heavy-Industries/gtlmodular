package com.gtlmodular.common.compat.structuretier;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraftforge.registries.ForgeRegistries;
import org.jetbrains.annotations.Nullable;

/**
 * 结构升级的单项材料成本：物品 id + 数量。
 *
 * <p>3.3-fix15 的 ADD 没有结构分级子系统，这里是本模组自己的原生实现（不再是 3.6 的降级替身）。
 * 物品在注册表运行期才解析，因此 {@link #getIngredient()} 惰性求值并缓存；
 * 解析不到时返回 {@code null}，调用方必须按「这项付不了」处理而不是当作空气。
 */
public final class TierCost {

    public static final Companion Companion = new Companion();

    private final String itemId;
    private final long amount;

    /** 惰性缓存：注册表在机器构造期可能还没填完，不能在构造器里解析。 */
    private Ingredient ingredient;
    private boolean ingredientResolved;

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
        if (!ingredientResolved) {
            ingredientResolved = true;
            Item item = ForgeRegistries.ITEMS.getValue(new ResourceLocation(itemId));
            ingredient = item == null ? null : Ingredient.of(item);
        }
        return ingredient;
    }

    /** 成本物品的展示栈（给 UI 画图标 / 显示名称用）；解析不到返回空栈。 */
    public ItemStack displayStack() {
        Item item = ForgeRegistries.ITEMS.getValue(new ResourceLocation(itemId));
        return item == null ? ItemStack.EMPTY : new ItemStack(item);
    }

    /** 物品是否已注册；未注册的成本项永远付不清，UI 应显式标出而不是静默卡住玩家。 */
    public boolean isResolvable() {
        return getIngredient() != null;
    }

    public static final class Companion {
        private Companion() {
        }

        public TierCost of(String itemId, long amount) {
            return new TierCost(itemId, amount);
        }
    }
}
