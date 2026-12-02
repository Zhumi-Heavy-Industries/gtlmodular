package com.gtlmodular.common.machine.nanochip;

import com.gregtechceu.gtceu.api.capability.recipe.FluidRecipeCapability;
import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.capability.recipe.IRecipeCapabilityHolder;
import com.gregtechceu.gtceu.api.capability.recipe.IRecipeHandler;
import com.gregtechceu.gtceu.api.machine.feature.IRecipeLogicMachine;
import com.gregtechceu.gtceu.api.machine.feature.multiblock.IMultiPart;
import com.gregtechceu.gtceu.api.machine.multiblock.WorkableMultiblockMachine;
import com.gregtechceu.gtceu.api.machine.trait.MachineTrait;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.integration.ae2.slot.ExportOnlyAEFluidList;
import com.gregtechceu.gtceu.integration.ae2.slot.ExportOnlyAEFluidSlot;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraftforge.registries.ForgeRegistries;

import com.gtlmodular.GTLModular;
import com.gtlmodular.common.config.GTLModularConfig;
import com.lowdragmc.lowdraglib.side.fluid.FluidStack;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import org.gtlcore.gtlcore.api.machine.trait.MEPart.IMEFilterIOPartMachine;
import org.gtlcore.gtlcore.api.recipe.RecipeResult;
import org.gtlcore.gtlcore.utils.MachineIO;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public final class NanochipModuleUpkeep {

    private static final Logger LOGGER = LoggerFactory.getLogger("GTL-Modular");

    public static final int DRAIN_INTERVAL_TICKS = 20;

    private NanochipModuleUpkeep() {}

    public static boolean onBeforeWorking(IRecipeLogicMachine machine, GTRecipe recipe) {
        return check(machine, false);
    }

    public static boolean onWorking(IRecipeLogicMachine machine) {
        return check(machine, true);
    }

    private static boolean check(IRecipeLogicMachine machine, boolean consume) {
        if (!(machine instanceof NanochipModuleMachine module)) {
            return true;
        }
        NanochipModuleKind kind = module.getModuleKind();
        if (!kind.hasUpkeep()) {
            return true;
        }
        if (isExempt(module, kind)) {
            return true;
        }
        Fluid fluid = fluidOf(kind.upkeepFluidId());
        if (fluid == null || fluid.isSame(Fluids.EMPTY)) {
            return true;
        }
        long amount = kind.upkeepMbPerSecond();
        if (amount <= 0L) {
            return true;
        }
        if (consume) {
            long offset = module.getOffsetTimer();
            if (offset % DRAIN_INTERVAL_TICKS != 0L) {
                return true;
            }
        }
        boolean family = isPurifiedWaterFamily(kind.upkeepFluidId());
        Fluid drain = pickAvailable(module, fluid, amount, family);
        if (drain == null) {
            notifyMissing(module, fluid, amount);
            return false;
        }
        if (consume) {
            MachineIO.inputFluid(module, FluidStack.create(drain, amount));
        }
        return true;
    }

    public static final List<String> PURIFIED_WATER_TIERS = List.of(
        "gtceu:grade_1_purified_water",
        "gtceu:grade_2_purified_water",
        "gtceu:grade_3_purified_water",
        "gtceu:grade_4_purified_water",
        "gtceu:grade_5_purified_water",
        "gtceu:grade_6_purified_water",
        "gtceu:grade_7_purified_water",
        "gtceu:grade_8_purified_water",
        "gtceu:grade_9_purified_water",
        "gtceu:grade_10_purified_water",
        "gtceu:grade_11_purified_water",
        "gtceu:grade_12_purified_water",
        "gtceu:grade_13_purified_water",
        "gtceu:grade_14_purified_water",
        "gtceu:grade_15_purified_water",
        "gtceu:grade_16_purified_water"
    );

    public static boolean isPurifiedWaterFamily(String id) {
        return id != null && PURIFIED_WATER_TIERS.contains(id);
    }

    public static int purifiedWaterTierOf(String fluidId) {
        if (fluidId == null) {
            return 0;
        }
        int idx = PURIFIED_WATER_TIERS.indexOf(fluidId);
        return idx < 0 ? 0 : idx + 1;
    }

    private static int purifiedWaterTier(Fluid fluid) {
        ResourceLocation rid = ForgeRegistries.FLUIDS.getKey(fluid);
        if (rid == null) {
            return 0;
        }
        for (int i = 0; i < PURIFIED_WATER_TIERS.size(); i++) {
            if (PURIFIED_WATER_TIERS.get(i).equals(rid.toString())) {
                return i + 1;
            }
        }
        return 0;
    }

    private static boolean isPurifiedWater(Fluid fluid) {
        return purifiedWaterTier(fluid) > 0;
    }

    private static volatile int detectedTier;

    private static volatile long detectedAmount;

    public static int lastDetectedTier() {
        return detectedTier;
    }

    public static long lastDetectedAmount() {
        return detectedAmount;
    }

    private static int highestStockedTier(long[] perTier) {
        for (int tier = perTier.length - 1; tier >= 1; tier--) {
            if (perTier[tier] > 0L) {
                return tier;
            }
        }
        return 0;
    }

    private static Fluid pickAvailable(
        WorkableMultiblockMachine machine, Fluid fluid, long amount, boolean family
    ) {
        List<FluidStack> stocked = scanInputFluids(machine);
        if (!family) {
            long exact = 0L;
            for (FluidStack fs : stocked) {
                if (fs.getFluid() == fluid) {
                    long add = fs.getAmount();
                    if (add > 0L) {
                        exact = saturatingAdd(exact, add);
                    }
                }
            }
            return exact >= amount ? fluid : null;
        }
        long[] perTier = new long[PURIFIED_WATER_TIERS.size() + 1];
        long total = 0L;
        for (FluidStack fs : stocked) {
            long add = fs.getAmount();
            if (add <= 0L) {
                continue;
            }
            int tier = purifiedWaterTier(fs.getFluid());
            if (tier > 0) {
                perTier[tier] = saturatingAdd(perTier[tier], add);
                total = saturatingAdd(total, add);
            }
        }
        int tier = highestStockedTier(perTier);
        detectedTier = tier;
        detectedAmount = total;
        if (total < amount) {
            return null;
        }
        return fluidOf(PURIFIED_WATER_TIERS.get(tier - 1));
    }

    private static boolean isExempt(NanochipModuleMachine module, NanochipModuleKind kind) {
        if (kind != NanochipModuleKind.BIOLOGICAL_COORDINATOR) {
            return false;
        }
        NanochipAssemblyComplexMachine host = module.getHost();
        if (host == null || !host.isFormed()) {
            return false;
        }
        NanochipCalibration calibration = host.getCalibration();
        return calibration.specialActive(NanochipCalibration.Family.WETWARE) ||
            calibration.specialActive(NanochipCalibration.Family.BIOWARE);
    }

    private static long saturatingAdd(long a, long b) {
        if (b <= 0L) {
            return a;
        }
        return a > Long.MAX_VALUE - b ? Long.MAX_VALUE : a + b;
    }

    private static boolean hasFluid(WorkableMultiblockMachine machine, Fluid fluid, long amount) {
        long total = 0L;
        for (FluidStack fs : scanInputFluids(machine)) {
            if (fs.getFluid() == fluid) {
                long add = fs.getAmount();
                if (add > 0L) {
                    total = saturatingAdd(total, add);
                }
            }
        }
        return total >= amount;
    }

    public static List<FluidStack> scanInputFluids(WorkableMultiblockMachine machine) {
        List<FluidStack> out = new ArrayList<>();
        IRecipeCapabilityHolder holder = holderOf(machine);
        List<IRecipeHandler<?>> handlers = null;
        if (holder != null) {
            try {
                handlers = holder.getCapabilitiesProxy().get(IO.IN, FluidRecipeCapability.CAP);
            } catch (RuntimeException e) {

            }
        }
        if (handlers != null) {
            for (IRecipeHandler<?> handler : handlers) {
                if (handler == null) {
                    continue;
                }
                for (Object content : handler.getContents()) {
                    if (content instanceof FluidStack fs && fs.getAmount() > 0L) {
                        out.add(fs);
                    }
                }
            }
        }
        if (GTLModularConfig.isNanochipSimpleLogistics()) {
            appendMEFluidContents(machine, out);
        }
        // 一行回退：把 `appendAEStockFluidContents(machine, out);` 这一行挪回上面 if 之内
        appendAEStockFluidContents(machine, out);
        return out;
    }

    private static void appendMEFluidContents(
        WorkableMultiblockMachine machine, List<FluidStack> out
    ) {
        List<IMultiPart> parts;
        try {
            parts = machine.getParts();
        } catch (RuntimeException e) {

            return;
        }
        if (parts == null) {
            return;
        }
        for (IMultiPart part : parts) {
            if (!(part instanceof IMEFilterIOPartMachine mePart)) {
                continue;
            }
            try {
                if (!mePart.getMETrait().getIO().support(IO.IN)) {
                    continue;
                }
                var traits = mePart.getMERecipeHandlerTraits();
                if (traits == null || traits.right() == null) {
                    continue;
                }
                Int2ObjectMap<List<FluidStack>> bySlot = traits.right().getActiveAndUnCachedSlotsLimitContentsMap();
                if (bySlot == null) {
                    continue;
                }
                for (List<FluidStack> slot : bySlot.values()) {
                    if (slot == null) {
                        continue;
                    }
                    for (FluidStack fs : slot) {
                        if (fs != null && fs.getAmount() > 0L) {
                            out.add(fs);
                        }
                    }
                }
            } catch (RuntimeException | LinkageError e) {

            }
        }
    }

    private static void appendAEStockFluidContents(
        WorkableMultiblockMachine machine, List<FluidStack> out
    ) {
        List<IMultiPart> parts;
        try {
            parts = machine.getParts();
        } catch (RuntimeException e) {

            return;
        }
        if (parts == null) {
            return;
        }
        for (IMultiPart part : parts) {
            if (part == null || part.self() == null) {
                continue;
            }
            List<MachineTrait> traits;
            try {
                traits = part.self().getTraits();
            } catch (RuntimeException | LinkageError e) {
                continue;
            }
            if (traits == null) {
                continue;
            }
            for (MachineTrait trait : traits) {
                if (!(trait instanceof ExportOnlyAEFluidList stockList)) {
                    continue;
                }
                try {
                    ExportOnlyAEFluidSlot[] slots = stockList.getInventory();
                    if (slots == null) {
                        continue;
                    }
                    for (ExportOnlyAEFluidSlot slot : slots) {
                        if (slot == null) {
                            continue;
                        }
                        FluidStack fs = slot.getFluid();
                        long amount = slot.getFluidAmount();
                        if (fs == null || fs.getRawFluid() == null || amount <= 0L) {
                            continue;
                        }
                        out.add(FluidStack.create(fs.getRawFluid(), amount, fs.getTag()));
                    }
                } catch (RuntimeException | LinkageError e) {

                }
            }
        }
    }

    private static long lastDetectLogTick = -10_000L;

    private static void notifyMissing(NanochipModuleMachine module, Fluid fluid, long amount) {
        try {
            boolean water = isPurifiedWaterFamily(module.getModuleKind().upkeepFluidId());
            Component fluidName = water ? Component.translatable(
                "gtlmodular.nanochip.module.upkeep.water_any_tier"
            ) : FluidStack.create(fluid, 1).getDisplayName();
            RecipeResult.of(
                module,
                RecipeResult.fail(
                    Component.translatable(
                        "gtlmodular.nanochip.module.upkeep.missing",
                        module.getModuleKind().nameZh(),
                        fluidName,
                        amount
                    )
                )
            );
            if (water) {
                Level lv = module.getLevel();
                long now = lv == null ? 0L : lv.getGameTime();
                if (now - lastDetectLogTick >= 100L) {
                    lastDetectLogTick = now;
                }
            }
        } catch (RuntimeException e) {

        }
    }

    @SuppressWarnings("unchecked")
    private static IRecipeCapabilityHolder holderOf(WorkableMultiblockMachine machine) {
        try {
            return (IRecipeCapabilityHolder) (Object) machine;
        } catch (ClassCastException e) {
            GTLModular.LOGGER.error("[gtlmodular] NAC 模块未实现 IRecipeCapabilityHolder", e);
            return null;
        }
    }

    private static final Map<String, Fluid> FLUID_CACHE = new ConcurrentHashMap<>();
    private static final Set<String> WARNED_IDS = ConcurrentHashMap.newKeySet();

    public static Component fluidDisplayName(String fluidId, String fallback) {
        Fluid fluid = fluidOf(fluidId);
        if (fluid != null && !fluid.isSame(Fluids.EMPTY)) {
            try {
                return FluidStack.create(fluid, 1).getDisplayName();
            } catch (RuntimeException ignored) {}
        }
        return Component.literal(fallback);
    }

    private static Fluid fluidOf(String id) {
        if (id == null || id.isBlank()) {
            return null;
        }
        Fluid cached = FLUID_CACHE.get(id);
        if (cached != null) {
            return cached;
        }
        Fluid fluid = ForgeRegistries.FLUIDS.getValue(new ResourceLocation(id));
        if (fluid == null) {
            if (WARNED_IDS.add(id)) {}

            return null;
        }
        FLUID_CACHE.put(id, fluid);
        return fluid;
    }

    public static boolean sameFluid(String a, String b) {
        return Objects.equals(a, b);
    }
}
