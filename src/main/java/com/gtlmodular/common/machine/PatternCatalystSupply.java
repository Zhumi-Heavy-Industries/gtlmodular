package com.gtlmodular.common.machine;

import com.gregtechceu.gtceu.api.capability.recipe.FluidRecipeCapability;
import com.gregtechceu.gtceu.api.capability.recipe.ItemRecipeCapability;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.content.Content;
import com.gregtechceu.gtceu.api.recipe.ingredient.FluidIngredient;
import com.gregtechceu.gtceu.common.item.IntCircuitBehaviour;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;

import appeng.api.config.Actionable;
import appeng.api.crafting.IPatternDetails;
import appeng.api.networking.IGrid;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.GenericStack;
import appeng.api.stacks.KeyCounter;
import appeng.api.storage.StorageHelper;
import com.lowdragmc.lowdraglib.misc.FluidTransferList;
import com.lowdragmc.lowdraglib.misc.ItemStackTransfer;
import com.lowdragmc.lowdraglib.side.fluid.FluidHelper;
import com.lowdragmc.lowdraglib.side.fluid.FluidStack;
import it.unimi.dsi.fastutil.objects.Object2LongMap;
import it.unimi.dsi.fastutil.objects.Object2LongOpenHashMap;
import org.gtlcore.gtlcore.common.data.GTLItems;
import org.gtlcore.gtlcore.common.item.VirtualIngredientBehavior;

import java.util.HashSet;
import java.util.Set;

public final class PatternCatalystSupply {

    private PatternCatalystSupply() {}

    static final int REFRESH_INTERVAL_TICKS = 20;

    /** 每次巡检最多处理几个槽（超级总成 640/2048 槽，必须摊平）。 */
    static final int REFRESH_BATCH = 4;

    static Object2LongMap<AEKey> collectCatalystKeys(GTRecipe recipe, IPatternDetails pattern) {
        Object2LongOpenHashMap<AEKey> keys = new Object2LongOpenHashMap<>();
        if (recipe == null) {
            return keys;
        }
        try {
            for (Content content : recipe.getInputContents(ItemRecipeCapability.CAP)) {
                if (content == null || content.content == null || content.chance != 0) {
                    continue;
                }
                Ingredient ingredient = ItemRecipeCapability.CAP.of(content.content);
                if (ingredient == null || ingredient.isEmpty() || isCircuitIngredient(ingredient)) {
                    continue;
                }
                AEKey key = preferredItemKey(pattern, ingredient);
                if (key != null && !isTickConsumed(recipe, key)) {
                    keys.addTo(key, Math.max(1L, itemAmount(ingredient)));
                }
            }
            for (Content content : recipe.getInputContents(FluidRecipeCapability.CAP)) {
                if (content == null || content.content == null || content.chance != 0) {
                    continue;
                }
                FluidIngredient ingredient = FluidRecipeCapability.CAP.of(content.content);
                if (ingredient == null || ingredient.isEmpty()) {
                    continue;
                }
                AEKey key = preferredFluidKey(pattern, ingredient);
                if (key != null && !isTickConsumed(recipe, key)) {
                    keys.addTo(key, Math.max(1L, ingredient.getAmount()));
                }
            }
        } catch (Throwable ignored) {}
        return keys;
    }

    private static boolean isCircuitIngredient(Ingredient ingredient) {
        try {
            for (ItemStack stack : ingredient.getItems()) {
                if (stack != null && !stack.isEmpty() && IntCircuitBehaviour.isIntegratedCircuit(stack)) {
                    return true;
                }
            }
        } catch (Throwable ignored) {}
        return false;
    }

    private static long itemAmount(Ingredient ingredient) {
        try {
            ItemStack[] stacks = ingredient.getItems();
            return stacks.length == 0 || stacks[0] == null ? 1L : Math.max(1, stacks[0].getCount());
        } catch (Throwable ignored) {
            return 1L;
        }
    }

    private static AEKey preferredItemKey(IPatternDetails pattern, Ingredient ingredient) {
        if (pattern != null) {
            try {
                for (IPatternDetails.IInput input : pattern.getInputs()) {
                    if (input == null) {
                        continue;
                    }
                    GenericStack[] possible = input.getPossibleInputs();
                    if (possible == null) {
                        continue;
                    }
                    for (GenericStack stack : possible) {
                        if (stack == null || !(stack.what() instanceof AEItemKey itemKey)) {
                            continue;
                        }
                        ItemStack candidate = itemKey.toStack(1);
                        if (!candidate.isEmpty() && ingredient.test(candidate)) {
                            return itemKey;
                        }
                    }
                }
            } catch (Throwable ignored) {}
        }
        try {
            for (ItemStack stack : ingredient.getItems()) {
                if (stack != null && !stack.isEmpty() && !IntCircuitBehaviour.isIntegratedCircuit(stack)) {
                    return AEItemKey.of(stack);
                }
            }
        } catch (Throwable ignored) {}
        return null;
    }

    private static AEKey preferredFluidKey(IPatternDetails pattern, FluidIngredient ingredient) {
        if (pattern != null) {
            try {
                for (IPatternDetails.IInput input : pattern.getInputs()) {
                    if (input == null) {
                        continue;
                    }
                    GenericStack[] possible = input.getPossibleInputs();
                    if (possible == null) {
                        continue;
                    }
                    for (GenericStack stack : possible) {
                        if (stack == null || !(stack.what() instanceof AEFluidKey fluidKey)) {
                            continue;
                        }
                        if (ingredient.test(FluidStack.create(fluidKey.getFluid(), 1L))) {
                            return AEFluidKey.of(fluidKey.getFluid());
                        }
                    }
                }
            } catch (Throwable ignored) {}
        }
        try {
            FluidStack[] stacks = ingredient.getStacks();
            for (FluidStack stack : stacks) {
                if (stack != null && !stack.isEmpty()) {
                    return AEFluidKey.of(stack.getFluid());
                }
            }
        } catch (Throwable ignored) {}
        return null;
    }

    private static boolean isTickConsumed(GTRecipe recipe, AEKey key) {
        if (recipe == null || key == null) {
            return false;
        }
        try {
            if (key instanceof AEItemKey itemKey) {
                ItemStack probe = itemKey.toStack(1);
                for (Content content : recipe.getTickInputContents(ItemRecipeCapability.CAP)) {
                    if (content == null || content.content == null || content.chance <= 0) {
                        continue;
                    }
                    Ingredient ingredient = ItemRecipeCapability.CAP.of(content.content);
                    if (ingredient != null && !ingredient.isEmpty() && ingredient.test(probe)) {
                        return true;
                    }
                }
            } else if (key instanceof AEFluidKey fluidKey) {
                FluidStack probe = FluidStack.create(fluidKey.getFluid(), 1L);
                for (Content content : recipe.getTickInputContents(FluidRecipeCapability.CAP)) {
                    if (content == null || content.content == null || content.chance <= 0) {
                        continue;
                    }
                    FluidIngredient ingredient = FluidRecipeCapability.CAP.of(content.content);
                    if (ingredient != null && !ingredient.isEmpty() && ingredient.test(probe)) {
                        return true;
                    }
                }
            }
        } catch (Throwable ignored) {}
        return false;
    }

    static Set<AEKey> missingSuppliers(
        MoltenPatternAssemblyPartMachine machine,
        int slot,
        GTRecipe recipe,
        IPatternDetails pattern
    ) {
        Set<AEKey> missing = new HashSet<>();
        Object2LongMap<AEKey> keys = collectCatalystKeys(recipe, pattern);
        if (keys.isEmpty()) {
            return missing;
        }
        ItemStackTransfer items = machine.catalystItemInventory(slot);
        FluidTransferList fluids = machine.catalystFluidInventory(slot);
        for (AEKey key : keys.keySet()) {
            if (!hasSupplier(items, fluids, key)) {
                missing.add(key);
            }
        }
        return missing;
    }

    static boolean refreshSlot(
        MoltenPatternAssemblyPartMachine machine,
        int slot,
        GTRecipe recipe,
        IPatternDetails pattern
    ) {
        if (machine == null || recipe == null || slot < 0) {
            return false;
        }
        Object2LongMap<AEKey> keys = collectCatalystKeys(recipe, pattern);
        boolean changed = pruneStaleMarkers(machine, slot, keys.keySet());
        for (AEKey key : keys.keySet()) {
            changed |= ensureMarker(machine, slot, recipe, key);
        }
        return changed;
    }

    static boolean pruneStaleMarkers(
        MoltenPatternAssemblyPartMachine machine, int slot, Set<AEKey> needed
    ) {
        ItemStackTransfer items = machine.catalystItemInventory(slot);
        if (items == null) {
            return false;
        }
        boolean changed = false;
        try {
            for (int i = 0; i < items.getSlots(); i++) {
                ItemStack stack = items.getStackInSlot(i);
                if (stack == null || stack.isEmpty()) {
                    continue;
                }
                if (!GTLItems.VIRTUAL_INGREDIENT.isIn(stack)) {
                    continue;
                }
                if (!VirtualIngredientBehavior.isMarked(stack)) {
                    continue;
                }
                AEKey payload = markerPayload(stack);
                if (payload != null && !needed.contains(payload)) {
                    items.setStackInSlot(i, ItemStack.EMPTY);
                    changed = true;
                }
            }
        } catch (Throwable ignored) {
            return changed;
        }
        if (changed) {
            notifyCatalystChanged(items);
        }
        return changed;
    }

    private static boolean ensureMarker(
        MoltenPatternAssemblyPartMachine machine, int slot, GTRecipe recipe, AEKey key
    ) {
        if (key == null || recipe == null) {
            return false;
        }
        if (!(key instanceof AEItemKey) && !(key instanceof AEFluidKey)) {
            return false;
        }
        if (isConsumedInput(recipe, key)) {
            return false;
        }
        ItemStackTransfer items = machine.catalystItemInventory(slot);
        if (items == null) {
            return false;
        }
        if (hasSupplier(items, machine.catalystFluidInventory(slot), key)) {
            return false;
        }
        if (!networkHas(machine.catalystGrid(), key, machine.catalystActionSource())) {
            return false;
        }
        ItemStack marker = createMarker(key);
        if (marker.isEmpty()) {
            return false;
        }
        try {
            for (int i = 0; i < items.getSlots(); i++) {
                if (items.getStackInSlot(i).isEmpty()) {
                    items.setStackInSlot(i, marker);
                    notifyCatalystChanged(items);

                    return true;
                }
            }
        } catch (Throwable ignored) {}
        return false;
    }

    /** 把一条样板当前需要的催化剂全部供给到位（推料当 tick 用；已有/不可得的不重复检查）。 */
    static boolean ensureForPush(
        MoltenPatternAssemblyPartMachine machine,
        int slot,
        GTRecipe recipe,
        IPatternDetails pattern
    ) {
        if (machine == null || recipe == null || slot < 0) {
            return false;
        }
        Object2LongMap<AEKey> keys = collectCatalystKeys(recipe, pattern);
        boolean changed = false;
        for (AEKey key : keys.keySet()) {
            changed |= ensureMarker(machine, slot, recipe, key);
        }
        return changed;
    }

    static boolean allSupplied(
        MoltenPatternAssemblyPartMachine machine,
        int slot,
        GTRecipe recipe,
        IPatternDetails pattern
    ) {
        Object2LongMap<AEKey> keys = collectCatalystKeys(recipe, pattern);
        if (keys.isEmpty()) {
            return false;
        }
        ItemStackTransfer items = machine.catalystItemInventory(slot);
        FluidTransferList fluids = machine.catalystFluidInventory(slot);
        for (AEKey key : keys.keySet()) {
            if (!hasSupplier(items, fluids, key)) {
                return false;
            }
        }
        return true;
    }

    static boolean hasSupplier(ItemStackTransfer items, FluidTransferList fluids, AEKey key) {
        if (key == null) {
            return false;
        }
        try {
            if (items != null) {
                for (int i = 0; i < items.getSlots(); i++) {
                    ItemStack stack = items.getStackInSlot(i);
                    if (stack == null || stack.isEmpty()) {
                        continue;
                    }
                    if (GTLItems.VIRTUAL_INGREDIENT.isIn(stack)) {
                        AEKey payload = markerPayload(stack);
                        if (payload != null && payload.equals(key)) {
                            return true;
                        }
                        continue;
                    }
                    if (key instanceof AEItemKey itemKey && AEItemKey.of(stack).equals(itemKey)) {
                        return true;
                    }
                }
            }
            if (fluids != null && key instanceof AEFluidKey fluidKey) {
                for (int i = 0; i < fluids.getTanks(); i++) {
                    FluidStack stack = fluids.getFluidInTank(i);
                    if (stack == null || stack.isEmpty()) {
                        continue;
                    }
                    if (
                        AEFluidKey.of(stack.getFluid())
                            .equals(AEFluidKey.of(fluidKey.getFluid()))
                    ) {
                        return true;
                    }
                }
            }
        } catch (Throwable ignored) {
            return false;
        }
        return false;
    }

    static boolean stripAndRefund(
        MoltenPatternAssemblyPartMachine machine,
        GTRecipe recipe,
        IPatternDetails pattern,
        KeyCounter[] inputHolder
    ) {
        if (machine == null || recipe == null || inputHolder == null) {
            return false;
        }
        Object2LongMap<AEKey> keys = collectCatalystKeys(recipe, pattern);
        if (keys.isEmpty()) {
            return false;
        }
        boolean changed = false;
        for (KeyCounter counter : inputHolder) {
            if (counter == null) {
                continue;
            }
            for (AEKey key : keys.keySet()) {
                long amount = counter.get(key);
                if (amount <= 0L) {
                    continue;
                }
                if (isConsumedInput(recipe, key)) {
                    continue;
                }
                long refunded = refundToNetwork(machine, key, amount);
                if (refunded > 0L) {
                    counter.remove(key, refunded);
                    changed = true;
                }
            }
        }
        return changed;
    }

    static boolean isConsumedInput(GTRecipe recipe, AEKey key) {
        if (recipe == null || key == null) {
            return false;
        }
        try {
            if (key instanceof AEItemKey itemKey) {
                ItemStack probe = itemKey.toStack(1);
                for (Content content : recipe.getInputContents(ItemRecipeCapability.CAP)) {
                    if (content == null || content.content == null || content.chance <= 0) {
                        continue;
                    }
                    Ingredient ingredient = ItemRecipeCapability.CAP.of(content.content);
                    if (ingredient != null && !ingredient.isEmpty() && ingredient.test(probe)) {
                        return true;
                    }
                }
            } else if (key instanceof AEFluidKey fluidKey) {
                FluidStack probe = FluidStack.create(fluidKey.getFluid(), 1L);
                for (Content content : recipe.getInputContents(FluidRecipeCapability.CAP)) {
                    if (content == null || content.content == null || content.chance <= 0) {
                        continue;
                    }
                    FluidIngredient ingredient = FluidRecipeCapability.CAP.of(content.content);
                    if (ingredient != null && !ingredient.isEmpty() && ingredient.test(probe)) {
                        return true;
                    }
                }
            }
            return isTickConsumed(recipe, key);
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static boolean networkHas(IGrid grid, AEKey key, IActionSource source) {
        if (grid == null || key == null) {
            return false;
        }
        try {
            if (grid.getStorageService() == null) {
                return false;
            }
            return grid.getStorageService()
                .getInventory()
                .extract(key, 1L, Actionable.SIMULATE, source) >= 1L;
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static long refundToNetwork(
        MoltenPatternAssemblyPartMachine machine, AEKey key, long amount
    ) {
        try {
            IGrid grid = machine.catalystGrid();
            if (grid == null || grid.getEnergyService() == null || grid.getStorageService() == null) {
                return 0L;
            }
            return StorageHelper.poweredInsert(
                grid.getEnergyService(),
                grid.getStorageService().getInventory(),
                key,
                amount,
                machine.catalystActionSource()
            );
        } catch (Throwable ignored) {
            return 0L;
        }
    }

    private static ItemStack createMarker(AEKey key) {
        try {
            if (key instanceof AEItemKey itemKey) {
                ItemStack payload = itemKey.toStack(1);
                if (payload.isEmpty()) {
                    return ItemStack.EMPTY;
                }
                return VirtualIngredientBehavior.wrap(payload);
            }
            if (key instanceof AEFluidKey fluidKey) {
                return VirtualIngredientBehavior.wrap(
                    FluidStack.create(fluidKey.getFluid(), FluidHelper.getBucket())
                );
            }
        } catch (Throwable ignored) {}
        return ItemStack.EMPTY;
    }

    private static AEKey markerPayload(ItemStack stack) {
        try {
            AEItemKey item = VirtualIngredientBehavior.payloadItemKey(stack);
            if (item != null) {
                return item;
            }
            AEFluidKey fluid = VirtualIngredientBehavior.payloadFluidKey(stack);
            if (fluid != null) {
                return fluid;
            }
        } catch (Throwable ignored) {}
        return null;
    }

    private static void notifyCatalystChanged(ItemStackTransfer items) {
        try {
            items.onContentsChanged();
        } catch (Throwable ignored) {}
    }
}
