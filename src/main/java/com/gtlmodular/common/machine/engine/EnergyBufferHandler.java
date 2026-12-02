package com.gtlmodular.common.machine.engine;

import com.gregtechceu.gtceu.api.capability.IEnergyContainer;
import com.gregtechceu.gtceu.api.capability.recipe.EURecipeCapability;
import com.gregtechceu.gtceu.api.capability.recipe.IFilteredHandler;
import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.capability.recipe.IRecipeHandler;
import com.gregtechceu.gtceu.api.capability.recipe.RecipeCapability;
import com.gregtechceu.gtceu.api.machine.feature.IRecipeLogicMachine;
import com.gregtechceu.gtceu.api.machine.multiblock.WorkableElectricMultiblockMachine;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;

import com.gtlmodular.common.config.GTLModularConfig;
import com.hepdd.gtmthings.api.misc.WirelessEnergyManager;
import org.jetbrains.annotations.Nullable;

import java.math.BigInteger;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;

public final class EnergyBufferHandler implements IRecipeHandler<Long> {

    private static final int BALANCE_TICKS = 20;

    private static final BigInteger LONG_MAX = BigInteger.valueOf(Long.MAX_VALUE);

    private final IRecipeLogicMachine machine;

    private final int refillTicks;

    private final Supplier<UUID> gridUser;

    private long cachedEU;

    private long gridEU;

    private int countdown;

    private long windowDemand;

    private long cachedBalance;
    private long balanceTick = Long.MIN_VALUE;

    private boolean disabled;

    public EnergyBufferHandler(
        IRecipeLogicMachine machine,
        int refillTicks,
        Supplier<UUID> gridUser
    ) {
        this.machine = machine;
        this.refillTicks = Math.max(1, refillTicks);
        this.gridUser = gridUser;
        this.countdown = this.refillTicks;
    }

    /** 把自己插到 {@code IO.IN + EU} 能力列表最前面（幂等）。 */
    public boolean tryInstall() {
        if (disabled) {
            return false;
        }
        try {
            List<IRecipeHandler<?>> handlers = machine.getCapabilitiesProxy().get(IO.IN, EURecipeCapability.CAP);
            if (handlers == null || handlers.isEmpty()) {
                return false;
            }
            if (handlers.contains(this)) {
                return true;
            }
            handlers.add(0, this);
            return true;
        } catch (Throwable t) {
            disabled = true;
            return false;
        }
    }

    public void tick() {
        if (disabled) {
            return;
        }
        if (!tryInstall()) {
            return;
        }
        if (--countdown > 0) {
            return;
        }
        countdown = refillTicks;
        refill();
    }

    private void refill() {
        long want = windowDemand - cachedEU;
        windowDemand = 0L;
        if (want <= 0L) {
            return;
        }
        long fromGrid = takeFromGrid(want);
        if (fromGrid > 0L) {
            cachedEU = saturatedAdd(cachedEU, fromGrid);
            gridEU = saturatedAdd(gridEU, fromGrid);
            want -= fromGrid;
        }
        if (want <= 0L) {
            return;
        }
        IEnergyContainer container = energyContainer();
        if (container == null) {
            return;
        }
        long stored = container.getEnergyStored();
        long take = Math.min(want, stored);
        if (take <= 0L) {
            return;
        }
        long changed = container.changeEnergy(-take);
        if (changed < 0L) {
            cachedEU = saturatedAdd(cachedEU, -changed);
        }
    }

    public void flushBack() {
        if (cachedEU <= 0L) {
            gridEU = 0L;
            windowDemand = 0L;
            countdown = refillTicks;
            return;
        }
        long hatchPart = Math.max(0L, cachedEU - gridEU);
        if (hatchPart > 0L) {
            IEnergyContainer container = energyContainer();
            if (container != null) {
                container.changeEnergy(hatchPart);
            }
        }
        long gridPart = Math.min(gridEU, cachedEU);
        if (gridPart > 0L) {
            UUID user = user();
            if (user != null) {
                try {
                    WirelessEnergyManager.addEUToGlobalEnergyMap(user, gridPart, machine.self());
                } catch (Throwable ignored) {}
            }
        }
        cachedEU = 0L;
        gridEU = 0L;
        windowDemand = 0L;
        countdown = refillTicks;
    }

    @Nullable
    private IEnergyContainer energyContainer() {
        try {
            if (machine.self() instanceof WorkableElectricMultiblockMachine workable) {
                return workable.getEnergyContainer();
            }
        } catch (Throwable ignored) {}
        return null;
    }

    public long prepay(long amount) {
        if (
            amount <= 0L || disabled || !GTLModularConfig.isThreadingGridPrepay() ||
                !GTLModularConfig.isThreadingGridPower()
        ) {
            return 0L;
        }
        long taken = takeFromGrid(amount);
        if (taken > 0L) {
            cachedEU = saturatedAdd(cachedEU, taken);
            gridEU = saturatedAdd(gridEU, taken);
        }
        return taken;
    }

    public boolean prepayEnabled() {
        return !disabled && GTLModularConfig.isThreadingGridPrepay() && GTLModularConfig.isThreadingGridPower();
    }

    @Nullable
    private UUID user() {
        try {
            return gridUser == null ? null : gridUser.get();
        } catch (Throwable t) {
            return null;
        }
    }

    private long gridBalance() {
        if (!GTLModularConfig.isThreadingGridPower()) {
            return 0L;
        }
        UUID user = user();
        if (user == null) {
            return 0L;
        }
        long now;
        try {
            var level = machine.self().getLevel();
            now = level == null ? Long.MIN_VALUE : level.getGameTime();
        } catch (Throwable t) {
            return 0L;
        }
        if (now == Long.MIN_VALUE) {
            return 0L;
        }
        if (balanceTick == Long.MIN_VALUE || now - balanceTick >= BALANCE_TICKS) {
            balanceTick = now;
            try {
                BigInteger balance = WirelessEnergyManager.getUserEU(user);
                cachedBalance = balance == null || balance.signum() <= 0 ? 0L :
                    (balance.compareTo(LONG_MAX) > 0 ? Long.MAX_VALUE : balance.longValue());
            } catch (Throwable t) {
                cachedBalance = 0L;
            }
        }
        return cachedBalance;
    }

    private long takeFromGrid(long want) {
        if (want <= 0L || !GTLModularConfig.isThreadingGridPower()) {
            return 0L;
        }
        UUID user = user();
        if (user == null) {
            return 0L;
        }
        long take = Math.min(want, gridBalance());
        if (take <= 0L) {
            return 0L;
        }
        try {
            if (!WirelessEnergyManager.addEUToGlobalEnergyMap(user, -take, machine.self())) {
                return 0L;
            }
        } catch (Throwable t) {
            return 0L;
        }
        cachedBalance = Math.max(0L, cachedBalance - take);
        return take;
    }

    private static long saturatedAdd(long a, long b) {
        long sum = a + b;
        return (b > 0L && sum < a) ? Long.MAX_VALUE : sum;
    }

    @Override
    public List<Long> handleRecipeInner(
        IO io, GTRecipe recipe, List<Long> left, @Nullable String slot, boolean simulate
    ) {
        if (io != IO.IN || left == null || left.isEmpty()) {
            return left;
        }
        long need = 0L;
        for (Long v : left) {
            if (v == null || v <= 0L) {
                continue;
            }
            need = saturatedAdd(need, v);
        }
        if (need <= 0L) {
            return null;
        }
        if (simulate) {
            long available = saturatedAdd(cachedEU, gridBalance());
            return available >= need ? null : List.of(need);
        }
        windowDemand = saturatedAdd(windowDemand, need);
        if (cachedEU < need) {
            long fromGrid = takeFromGrid(need - cachedEU);
            if (fromGrid > 0L) {
                cachedEU = saturatedAdd(cachedEU, fromGrid);
                gridEU = saturatedAdd(gridEU, fromGrid);
            }
        }
        if (cachedEU >= need) {
            long fromGrid = Math.min(need, gridEU);
            gridEU -= fromGrid;
            cachedEU -= fromGrid;
            cachedEU -= (need - fromGrid);
            return null;
        }
        return List.of(need);
    }

    @Override
    public RecipeCapability<Long> getCapability() {
        return EURecipeCapability.CAP;
    }

    @Override
    public int getPriority() {
        return IFilteredHandler.HIGHEST;
    }

    @Override
    public List<Object> getContents() {
        return Collections.singletonList(cachedEU);
    }

    /** 排序用「非空」读数；必须恒 > 0（理由见 {@link #getPriority()}），真实匹配走 handleRecipeInner。 */
    @Override
    public double getTotalContentAmount() {
        return Math.max(1.0, (double) cachedEU);
    }

    @Override
    public int getSize() {
        return 1;
    }
}
