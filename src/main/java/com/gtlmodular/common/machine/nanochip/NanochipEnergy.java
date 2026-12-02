package com.gtlmodular.common.machine.nanochip;

import com.gregtechceu.gtceu.api.capability.IEnergyContainer;
import com.gregtechceu.gtceu.api.capability.recipe.EURecipeCapability;
import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.capability.recipe.IRecipeHandler;
import com.gregtechceu.gtceu.api.capability.recipe.RecipeCapability;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.misc.EnergyContainerList;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;

import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;

import com.gtlmodular.common.config.GTLModularConfig;
import com.hepdd.gtmthings.api.misc.WirelessEnergyManager;
import org.jetbrains.annotations.Nullable;

import java.lang.reflect.Field;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

final class NanochipEnergy {

    private NanochipEnergy() {}

    @Nullable
    private static final Field ENERGY_CONTAINER_LIST_FIELD = resolveEnergyListField();

    static boolean hasGridPowerIdentity(NanochipAssemblyComplexMachine machine) {
        return machine.gridPowerUser() != null && GTLModularConfig.isNanochipGridPowerEnabled();
    }

    static List<IEnergyContainer> innerContainers(EnergyContainerList list) {
        try {
            Field f = ENERGY_CONTAINER_LIST_FIELD;
            if (f == null) {
                return List.of();
            }
            Object raw = f.get(list);
            if (raw instanceof List) {
                List l = (List) raw;
                ArrayList<IEnergyContainer> out = new ArrayList<IEnergyContainer>(l.size());
                for (Object o : l) {
                    if (!(o instanceof IEnergyContainer)) continue;
                    IEnergyContainer c = (IEnergyContainer) o;
                    out.add(c);
                }
                return out;
            }
        } catch (Throwable throwable) {}
        return List.of();
    }

    @Nullable
    static Field resolveEnergyListField() {
        try {
            Field f = EnergyContainerList.class.getDeclaredField("energyContainerList");
            f.setAccessible(true);
            return f;
        } catch (Throwable ignored) {
            return null;
        }
    }

    static long getTotalStoredEU(NanochipAssemblyComplexMachine machine) {
        if (!machine.isFormed()) {
            return 0L;
        }
        EnergyContainerList e = machine.getEnergyContainer();
        return e == null ? 0L : e.getEnergyStored();
    }

    static long getTotalCapacityEU(NanochipAssemblyComplexMachine machine) {
        if (!machine.isFormed()) {
            return 0L;
        }
        EnergyContainerList e = machine.getEnergyContainer();
        return e == null ? 0L : e.getEnergyCapacity();
    }

    static long getMaxInputVoltage(NanochipAssemblyComplexMachine machine) {
        if (!machine.isFormed()) {
            return 0L;
        }
        if (GTLModularConfig.isNanochipGridPowerEnabled() || GTLModularConfig.isNanochipFreeEnergyEnabled()) {
            return Long.MAX_VALUE;
        }
        EnergyContainerList e = machine.getEnergyContainer();
        if (e == null) {
            return 0L;
        }
        if (
            e.getEnergyStored() >= NanochipAssemblyComplexMachine.ON_DEMAND_POWER_FLOOR_EU ||
                e.getEnergyCapacity() >= NanochipAssemblyComplexMachine.ON_DEMAND_POWER_FLOOR_EU
        ) {
            return Long.MAX_VALUE;
        }
        return e.getInputVoltage();
    }

    static long getMaxInputPower(NanochipAssemblyComplexMachine machine) {
        if (!machine.isFormed()) {
            return 0L;
        }
        EnergyContainerList e = machine.getEnergyContainer();
        if (e == null) {
            return 0L;
        }
        long v = machine.getMaxInputVoltage();
        long a = Math.max(1L, e.getInputAmperage());
        if (v <= 0L) {
            return 0L;
        }
        return NanochipAssemblyComplexMachine.saturatingMul(v, a);
    }

    static boolean isEnergySourceEffectivelyUnlimited(NanochipAssemblyComplexMachine machine) {
        if (!machine.isFormed()) {
            return false;
        }
        if (GTLModularConfig.isNanochipGridPowerEnabled() || GTLModularConfig.isNanochipFreeEnergyEnabled()) {
            return true;
        }
        EnergyContainerList e = machine.getEnergyContainer();
        if (e == null) {
            return false;
        }
        return e.getEnergyCapacity() >= 0x3FFFFFFFFFFFFFFFL;
    }

    static long getObtainableEnergyEU(NanochipAssemblyComplexMachine machine) {
        if (!machine.isFormed()) {
            return 0L;
        }
        EnergyContainerList e = machine.getEnergyContainer();
        if (e == null) {
            return 0L;
        }
        long stored = e.getEnergyStored();
        return isEnergySourceEffectivelyUnlimited(machine) ? Long.MAX_VALUE : stored;
    }

    static final class GridEnergyContainer implements IEnergyContainer, IRecipeHandler<Long> {

        private static final long CACHE_TICKS = 20L;
        private final NanochipAssemblyComplexMachine machine;
        private long cachedEu;
        private long cachedAtTick = Long.MIN_VALUE;

        GridEnergyContainer(NanochipAssemblyComplexMachine machine) {
            this.machine = machine;
        }

        @Nullable
        private UUID user() {
            return GTLModularConfig.isNanochipGridPowerEnabled() ? this.machine.resolveGridUser() : null;
        }

        private long wireEu() {
            long now;
            Level lv = this.machine.getLevel();
            long l = now = lv == null ? Long.MIN_VALUE : lv.getGameTime();
            if (now == Long.MIN_VALUE || this.cachedAtTick == Long.MIN_VALUE || now - this.cachedAtTick >= 20L) {
                this.cachedAtTick = now;
                UUID u = this.user();
                if (u == null) {
                    this.cachedEu = 0L;
                } else {
                    BigInteger bal = null;
                    try {
                        bal = WirelessEnergyManager.getUserEU((UUID) u);
                    } catch (Throwable t) {
                        this.cachedEu = 0L;
                        bal = null;
                    }
                    this.cachedEu = bal == null || bal.signum() <= 0 ? 0L :
                        (bal.compareTo(BigInteger.valueOf(Long.MAX_VALUE)) > 0 ? Long.MAX_VALUE : bal.longValue());
                }
            }
            return this.cachedEu;
        }

        public long getEnergyStored() {
            if (GTLModularConfig.isNanochipFreeEnergyEnabled()) {
                return Long.MAX_VALUE;
            }
            return this.user() == null ? 0L : this.wireEu();
        }

        public long getEnergyCapacity() {
            if (GTLModularConfig.isNanochipFreeEnergyEnabled()) {
                return Long.MAX_VALUE;
            }
            return GTLModularConfig.isNanochipGridPowerEnabled() ? 0x3FFFFFFFFFFFFFFFL : 0L;
        }

        public long getInputVoltage() {
            return GTLModularConfig.isNanochipGridPowerEnabled() || GTLModularConfig.isNanochipFreeEnergyEnabled() ?
                Long.MAX_VALUE : 0L;
        }

        public long getInputAmperage() {
            return 1L;
        }

        public long getOutputVoltage() {
            return 0L;
        }

        public long getOutputAmperage() {
            return 0L;
        }

        public boolean inputsEnergy(Direction side) {
            return false;
        }

        public long acceptEnergyFromNetwork(Direction side, long voltage, long amperage) {
            return 0L;
        }

        public long changeEnergy(long amount) {
            long need;
            if (amount >= 0L) {
                return 0L;
            }
            if (GTLModularConfig.isNanochipFreeEnergyEnabled()) {
                return amount;
            }
            if (!GTLModularConfig.isNanochipGridPowerEnabled()) {
                return 0L;
            }
            UUID u = this.user();
            if (u == null) {
                this.machine.warnGridDrawWithoutUser("\u7535\u7f51\u5bb9\u5668\u6263\u7535");
                return 0L;
            }
            long l = need = amount == Long.MIN_VALUE ? Long.MAX_VALUE : -amount;
            if (need <= 0L) {
                return 0L;
            }
            long paid = Math.min(need, this.wireEu());
            if (paid <= 0L) {
                return 0L;
            }
            if (
                !WirelessEnergyManager.addEUToGlobalEnergyMap(
                    (UUID) u, (long) (-paid), (MetaMachine) this.machine
                )
            ) {
                return 0L;
            }
            this.cachedEu = Math.max(0L, this.cachedEu - paid);
            return -paid;
        }

        public RecipeCapability<Long> getCapability() {
            return EURecipeCapability.CAP;
        }

        public List<Object> getContents() {
            return Collections.singletonList(this.user() == null ? 0L : this.wireEu());
        }

        public double getTotalContentAmount() {
            return this.user() == null ? 0.0 : (double) this.wireEu();
        }

        public List<Long> handleRecipeInner(
            IO io, GTRecipe recipe, List<Long> left, @Nullable String slot, boolean simulate
        ) {
            long paidSigned;
            if (io != IO.IN || left == null || left.isEmpty()) {
                return left;
            }
            long need = 0L;
            for (Long v : left) {
                if (v == null || v <= 0L) continue;
                need = need > Long.MAX_VALUE - v ? Long.MAX_VALUE : need + v;
            }
            if (need <= 0L) {
                return null;
            }
            long paid = simulate ? (this.user() == null ? 0L : Math.min(need, this.wireEu())) :
                ((paidSigned = this.changeEnergy(-need)) >= 0L ? 0L : -paidSigned);
            long remain = need - paid;
            return remain <= 0L ? null : List.of(Long.valueOf(remain));
        }
    }
}
