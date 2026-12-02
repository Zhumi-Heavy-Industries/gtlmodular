package com.gtlmodular.common.machine.pattern.wide;

import com.gregtechceu.gtceu.api.recipe.ingredient.FluidIngredient;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;

import appeng.api.networking.IGrid;
import appeng.api.networking.energy.IEnergyService;
import appeng.api.networking.security.IActionSource;
import appeng.api.networking.storage.IStorageService;
import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.storage.MEStorage;
import appeng.api.storage.StorageHelper;
import com.lowdragmc.lowdraglib.side.fluid.FluidStack;
import it.unimi.dsi.fastutil.objects.Object2LongMap;
import it.unimi.dsi.fastutil.objects.Object2LongOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2ObjectMap;
import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectIterator;
import it.unimi.dsi.fastutil.objects.ObjectList;
import org.gtlcore.gtlcore.api.recipe.ingredient.LongIngredient;
import org.gtlcore.gtlcore.utils.datastructure.Int128;

import java.util.ArrayList;
import java.util.List;

public final class WideAmounts {

    private WideAmounts() {}

    /** 槽内宽表在 NBT 里的键名（与上游同名，便于互导）。 */
    public static final String TAG_WIDE_INPUT = "wideInput";

    public static void add(Object2ObjectMap<AEKey, Int128> map, AEKey key, long amount) {
        if (map == null || key == null || amount <= 0L) {
            return;
        }
        Int128 cur = map.get(key);
        if (cur == null) {
            map.put(key, new Int128(amount));
            return;
        }
        Int128 sum = Int128.sum(cur, new Int128(amount));
        if (sum.compareTo(cur) < 0) {
            sum = Int128.MAX_VALUE;
        }
        map.put(key, sum);
    }

    public static Int128 get(Object2ObjectMap<AEKey, Int128> map, AEKey key) {
        return map == null || key == null ? null : map.get(key);
    }

    public static boolean covers(Int128 have, long need) {
        if (need <= 0L) {
            return true;
        }
        return have != null && have.compareTo(new Int128(need)) >= 0;
    }

    public static void subtract(Object2ObjectMap<AEKey, Int128> map, AEKey key, long amount) {
        if (map == null || key == null || amount <= 0L) {
            return;
        }
        Int128 cur = map.get(key);
        if (cur == null) {
            return;
        }
        Int128 left = cur.subtract(new Int128(amount));
        if (left.compareTo(Int128.ZERO()) <= 0) {
            map.remove(key);
        } else {
            map.put(key, left);
        }
    }

    public static Object2LongOpenHashMap<AEItemKey> itemLongs(Object2ObjectMap<AEKey, Int128> map) {
        Object2LongOpenHashMap<AEItemKey> out = new Object2LongOpenHashMap<>();
        if (map == null) {
            return out;
        }
        for (var entry : map.entrySet()) {
            if (entry.getKey() instanceof AEItemKey itemKey && entry.getValue() != null) {
                long amount = entry.getValue().longValue();
                if (amount > 0L) {
                    out.put(itemKey, amount);
                }
            }
        }
        return out;
    }

    public static Object2LongOpenHashMap<AEFluidKey> fluidLongs(
        Object2ObjectMap<AEKey, Int128> map
    ) {
        Object2LongOpenHashMap<AEFluidKey> out = new Object2LongOpenHashMap<>();
        if (map == null) {
            return out;
        }
        for (var entry : map.entrySet()) {
            if (entry.getKey() instanceof AEFluidKey fluidKey && entry.getValue() != null) {
                long amount = entry.getValue().longValue();
                if (amount > 0L) {
                    out.put(fluidKey, amount);
                }
            }
        }
        return out;
    }

    public static ListTag write(Object2ObjectMap<AEKey, Int128> map) {
        ListTag list = new ListTag();
        if (map == null) {
            return list;
        }
        for (var entry : map.entrySet()) {
            Int128 value = entry.getValue();
            if (entry.getKey() == null || value == null || value.compareTo(Int128.ZERO()) <= 0) {
                continue;
            }
            CompoundTag tag = new CompoundTag();
            tag.put("key", entry.getKey().toTag());
            tag.putLong("high", value.getHigh());
            tag.putLong("low", value.getLow());
            list.add(tag);
        }
        return list;
    }

    public static Object2ObjectOpenHashMap<AEKey, Int128> read(ListTag list) {
        Object2ObjectOpenHashMap<AEKey, Int128> map = new Object2ObjectOpenHashMap<>();
        if (list == null) {
            return map;
        }
        for (Tag element : list) {
            try {
                if (!(element instanceof CompoundTag tag) || !tag.contains("key")) {
                    continue;
                }
                AEKey key = AEKey.fromTagGeneric(tag.getCompound("key"));
                if (key == null) {
                    continue;
                }
                map.put(key, new Int128(tag.getLong("high"), tag.getLong("low")));
            } catch (Throwable ignored) {}
        }
        return map;
    }

    public static boolean flushToNetwork(
        Object2ObjectMap<AEKey, Int128> pending, IGrid grid, IActionSource source, int limit
    ) {
        if (pending == null || pending.isEmpty() || grid == null) {
            return false;
        }
        IStorageService storageService = grid.getStorageService();
        if (storageService == null) {
            return true;
        }
        MEStorage inventory = storageService.getInventory();
        IEnergyService energy = grid.getEnergyService();
        if (inventory == null || energy == null) {
            return true;
        }
        int callLimit = Math.max(1, Math.min(1024, limit));
        boolean didWork = false;
        int consecutiveFailures = 0;
        int calls = 0;
        ObjectIterator<Object2ObjectMap.Entry<AEKey, Int128>> it = pending.object2ObjectEntrySet().iterator();
        while (it.hasNext() && calls < callLimit && consecutiveFailures < 5) {
            Object2ObjectMap.Entry<AEKey, Int128> entry = it.next();
            AEKey key = entry.getKey();
            Int128 value = entry.getValue();
            if (key == null || value == null) {
                continue;
            }
            while (value.compareTo(Int128.ZERO()) > 0 && calls < callLimit) {
                long inserted;
                try {
                    inserted = StorageHelper.poweredInsert(
                        energy, inventory, key, value.longValue(), source
                    );
                } catch (Throwable t) {
                    return true;
                }
                calls++;
                if (inserted <= 0L) {
                    consecutiveFailures++;
                    break;
                }
                didWork = true;
                consecutiveFailures = 0;
                value.add(-inserted); // Int128.add(long) 原地修改；与上游字节码 add(-inserted) 一致
            }
            if (value.compareTo(Int128.ZERO()) <= 0) {
                it.remove();
            }
        }
        return didWork;
    }

    public static void refundSlot(
        Object2ObjectMap<AEKey, Int128> target, Object2ObjectMap<AEKey, Int128> inputs
    ) {
        if (target == null || inputs == null || inputs.isEmpty()) {
            return;
        }
        for (AEKey key : new ArrayList<>(inputs.keySet())) {
            Int128 value = inputs.get(key);
            if (key == null || value == null) {
                continue;
            }
            long amount = value.longValue();
            if (amount > 0L) {
                add(target, key, amount);
            }
        }
        inputs.clear();
    }

    public static AEItemKey bestItemMatch(
        Ingredient ingredient, Object2ObjectMap<AEKey, Int128> inputs, long need
    ) {
        if (ingredient == null || inputs == null || inputs.isEmpty()) {
            return null;
        }
        for (ItemStack stack : ingredient.getItems()) {
            if (stack == null || stack.isEmpty()) {
                continue;
            }
            AEItemKey key = AEItemKey.of(stack);
            if (key != null && covers(inputs.get(key), need)) {
                return key;
            }
        }
        return null;
    }

    public static AEItemKey bestItemMatchSimulate(
        Ingredient ingredient,
        Object2ObjectMap<AEKey, Int128> inputs,
        Object2LongMap<AEItemKey> catalyst,
        long need
    ) {
        AEItemKey fromInputs = bestItemMatch(ingredient, inputs, need);
        if (fromInputs != null || catalyst == null || catalyst.isEmpty()) {
            return fromInputs;
        }
        for (ItemStack stack : ingredient.getItems()) {
            if (stack == null || stack.isEmpty()) {
                continue;
            }
            AEItemKey key = AEItemKey.of(stack);
            if (key != null && catalyst.getLong(key) >= need) {
                return key;
            }
        }
        return null;
    }

    public static AEFluidKey bestFluidMatch(
        FluidIngredient ingredient, Object2ObjectMap<AEKey, Int128> inputs, long need
    ) {
        if (ingredient == null || inputs == null || inputs.isEmpty()) {
            return null;
        }
        for (FluidStack stack : ingredient.getStacks()) {
            if (stack == null || stack.isEmpty()) {
                continue;
            }
            AEFluidKey key = AEFluidKey.of(stack.getFluid());
            if (key != null && covers(inputs.get(key), need)) {
                return key;
            }
        }
        return null;
    }

    public static AEFluidKey bestFluidMatchSimulate(
        FluidIngredient ingredient,
        Object2ObjectMap<AEKey, Int128> inputs,
        Object2LongMap<AEFluidKey> catalyst,
        long need
    ) {
        AEFluidKey fromInputs = bestFluidMatch(ingredient, inputs, need);
        if (fromInputs != null || catalyst == null || catalyst.isEmpty()) {
            return fromInputs;
        }
        for (FluidStack stack : ingredient.getStacks()) {
            if (stack == null || stack.isEmpty()) {
                continue;
            }
            AEFluidKey key = AEFluidKey.of(stack.getFluid());
            if (key != null && catalyst.getLong(key) >= need) {
                return key;
            }
        }
        return null;
    }

    public static ObjectList<ItemStack> limitItems(Object2ObjectMap<AEKey, Int128> inputs) {
        ObjectList<ItemStack> out = new ObjectArrayList<>();
        if (inputs == null) {
            return out;
        }
        for (var entry : inputs.entrySet()) {
            if (entry.getKey() instanceof AEItemKey itemKey && entry.getValue() != null) {
                long amount = entry.getValue().longValue();
                if (amount > 0L) {
                    out.add(itemKey.toStack((int) Math.min(amount, Integer.MAX_VALUE)));
                }
            }
        }
        return out;
    }

    public static ObjectList<FluidStack> limitFluids(Object2ObjectMap<AEKey, Int128> inputs) {
        ObjectList<FluidStack> out = new ObjectArrayList<>();
        if (inputs == null) {
            return out;
        }
        for (var entry : inputs.entrySet()) {
            if (entry.getKey() instanceof AEFluidKey fluidKey && entry.getValue() != null) {
                long amount = entry.getValue().longValue();
                if (amount > 0L) {
                    out.add(FluidStack.create(fluidKey.getFluid(), Math.max(1L, amount)));
                }
            }
        }
        return out;
    }

    public static long outputAmount(Ingredient ingredient, ItemStack stack) {
        try {
            if (ingredient instanceof LongIngredient longIngredient) {
                return longIngredient.getActualAmount();
            }
        } catch (Throwable ignored) {}
        return stack == null ? 1L : Math.max(1, stack.getCount());
    }

    public static void collectItemOutput(
        Object2ObjectMap<AEKey, Int128> out, List<? extends Ingredient> left
    ) {
        if (out == null || left == null) {
            return;
        }
        for (Ingredient ingredient : left) {
            if (ingredient == null) {
                continue;
            }
            ItemStack[] items = ingredient.getItems();
            if (items.length == 0 || items[0].isEmpty()) {
                continue;
            }
            AEItemKey key = AEItemKey.of(items[0]);
            if (key != null) {
                add(out, key, outputAmount(ingredient, items[0]));
            }
        }
    }

    public static void collectFluidOutput(
        Object2ObjectMap<AEKey, Int128> out, List<? extends FluidIngredient> left
    ) {
        if (out == null || left == null) {
            return;
        }
        for (FluidIngredient ingredient : left) {
            if (ingredient == null) {
                continue;
            }
            FluidStack[] stacks = ingredient.getStacks();
            if (stacks.length == 0 || stacks[0] == null || stacks[0].isEmpty()) {
                continue;
            }
            AEFluidKey key = AEFluidKey.of(stacks[0].getFluid());
            if (key != null) {
                add(out, key, Math.max(1L, ingredient.getAmount()));
            }
        }
    }
}
