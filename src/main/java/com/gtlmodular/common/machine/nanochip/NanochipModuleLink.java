package com.gtlmodular.common.machine.nanochip;

import com.gregtechceu.gtceu.api.capability.IEnergyContainer;
import com.gregtechceu.gtceu.api.capability.recipe.EURecipeCapability;
import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.capability.recipe.IRecipeHandler;
import com.gregtechceu.gtceu.api.capability.recipe.RecipeCapability;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.machine.feature.multiblock.IMultiPart;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.OverclockingLogic;
import com.gregtechceu.gtceu.api.recipe.RecipeHelper;
import com.gregtechceu.gtceu.api.recipe.content.Content;
import com.gregtechceu.gtceu.api.recipe.content.ContentModifier;
import com.gregtechceu.gtceu.api.recipe.logic.OCParams;
import com.gregtechceu.gtceu.api.recipe.logic.OCResult;
import com.gregtechceu.gtceu.api.recipe.modifier.ParallelLogic;
import com.gregtechceu.gtceu.common.data.GTRecipeModifiers;
import com.gregtechceu.gtceu.utils.GTUtil;

import net.minecraft.core.Direction;

import com.gtlmodular.common.config.GTLModularConfig;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.List;
import java.util.Map;

public final class NanochipModuleLink {

    private NanochipModuleLink() {}

    static String structureLogLabel(NanochipModuleMachine module) {
        return module.getModuleKind().nameZh() + "@" + module.getPos().toShortString();
    }

    static String encodeNacSlots(NanochipModuleMachine module) {
        List<IMultiPart> parts = module.getParts();
        StringBuilder sb = new StringBuilder();
        int kept = 0;
        int dropped = 0;
        for (IMultiPart part : parts) {
            if (part == null || part.self() == null) {
                continue;
            }
            if (kept >= NanochipModuleMachine.MAX_NAC_SLOTS) {
                dropped++;
                continue;
            }
            if (kept > 0) {
                sb.append(',');
            }
            sb.append(part.self().getPos().asLong());
            kept++;
        }
        if (dropped > 0) {}

        return sb.toString();
    }

    static boolean hostConnected(NanochipModuleMachine module) {
        if (!module.isFormed()) {
            return false;
        }
        NanochipAssemblyComplexMachine h = module.getHost();
        return h != null && h.isFormed() && h.isModuleConnected(module);
    }

    static final class HostEnergyContainer implements IEnergyContainer, IRecipeHandler<Long> {

        private final NanochipModuleMachine module;

        HostEnergyContainer(NanochipModuleMachine module) {
            this.module = module;
        }

        private NanochipAssemblyComplexMachine host() {
            NanochipAssemblyComplexMachine h = module.getHost();
            return (h != null && h.isFormed()) ? h : null;
        }

        @Override
        public long getEnergyStored() {
            NanochipAssemblyComplexMachine h = host();
            return h == null ? 0L : h.getTotalStoredEU();
        }

        @Override
        public long getEnergyCapacity() {
            NanochipAssemblyComplexMachine h = host();
            return h == null ? 0L : h.getTotalCapacityEU();
        }

        @Override
        public long getInputVoltage() {
            NanochipAssemblyComplexMachine h = host();
            return h == null ? 0L : h.getMaxInputVoltage();
        }

        @Override
        public long getInputAmperage() {
            return 1L;
        }

        @Override
        public boolean inputsEnergy(Direction side) {
            return false;
        }

        @Override
        public long acceptEnergyFromNetwork(Direction side, long amount, long voltage) {
            return 0L;
        }

        @Override
        public long changeEnergy(long amount) {
            if (amount >= 0L) {
                return 0L;
            }
            long need = -amount;
            return module.consumeBufferEU(need) ? -need : 0L;
        }

        @Override
        public RecipeCapability<Long> getCapability() {
            return EURecipeCapability.CAP;
        }

        private long availableForMatching() {
            if (
                module.drawingFromHost() &&
                    (GTLModularConfig.isNanochipFreeEnergyEnabled() || GTLModularConfig.isNanochipGridPowerEnabled())
            ) {
                return Long.MAX_VALUE;
            }
            return Math.max(0L, module.getBufferEU());
        }

        @Override
        public List<Object> getContents() {
            return Collections.singletonList(availableForMatching());
        }

        @Override
        public double getTotalContentAmount() {
            return (double) availableForMatching();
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
                need = need > Long.MAX_VALUE - v ? Long.MAX_VALUE : need + v;
            }
            if (need <= 0L) {
                return null;
            }
            long paid;
            if (simulate) {
                paid = Math.min(need, availableForMatching());
            } else {
                long signed = this.changeEnergy(-need);
                paid = signed >= 0L ? 0L : -signed;
            }
            long remain = need - paid;
            return remain <= 0L ? null : List.of(remain);
        }
    }

    private static long moduleAvailableInputPower(NanochipModuleMachine module, long ownVoltage) {
        long cap = ownVoltage;
        NanochipAssemblyComplexMachine host = module.getHost();
        if (host != null && module.hostConnected()) {
            long hostPower = host.getMaxInputPower();
            if (hostPower > cap) {
                cap = hostPower;
            }
        }
        return cap;
    }

    public static GTRecipe moduleOverclock(
        MetaMachine machine, GTRecipe recipe, OCParams params, OCResult result
    ) {
        if (!(machine instanceof NanochipModuleMachine module)) {
            return null;
        }
        long maxVoltage = module.getOverclockVoltage();
        if (maxVoltage <= 0L) {
            module.logNoOverclockVoltage();
            return null;
        }
        GTRecipe copy = recipe.copy();
        long eut = Math.max(1L, RecipeHelper.getInputEUt(copy));
        int duration = Math.max(1, copy.duration);
        // ⇒ 两条都必须改：
        int hatchTier = module.isHostGridPowered() ? module.getTier() : GTUtil.getTierByVoltage(maxVoltage);
        int recipeTier = GTUtil.getTierByVoltage(eut);
        // `check_nac_mechanics_parity.js` 的 X4 分歧条目也早用 NH 字节码写明了
        int maxOc = Math.max(0, hatchTier - recipeTier);
        long powerCap = moduleAvailableInputPower(module, maxVoltage);
        int oc = 0;
        while (oc < maxOc && duration / 2 >= NanochipModuleMachine.MIN_DURATION_TICKS && eut <= powerCap / 2L) {
            eut *= 2L;
            duration /= 2;
            oc++;
        }
        int floorTicks = NanochipModuleMachine.MIN_DURATION_TICKS;
        if (module.getModuleKind() == NanochipModuleKind.ASSEMBLY_MATRIX) {
            NanochipAssemblyComplexMachine host = module.getHost();
            if (host != null && module.hostConnected()) {
                NanochipCalibration.Family family = NanochipAssemblyComplexMachine.familyOf(recipe);
                double euMul = host.getCalibration().euMultiplier() * host.moduleEuMultiplier(family);
                double durMul = host.getCalibration().durationMultiplier(family) *
                    host.moduleDurationMultiplier(family);
                eut = (long) Math.max(1.0D, Math.min((double) Long.MAX_VALUE, eut * euMul));
                duration = (int) Math.max(
                    floorTicks,
                    Math.min(Integer.MAX_VALUE, Math.round(duration * durMul))
                );
                floorTicks = host.minDurationTicks();
            }
        }
        if (module.getModuleKind() == NanochipModuleKind.ETCHING_ARRAY) {
            NanochipAssemblyComplexMachine host = module.getHost();
            if (
                host != null && module.hostConnected() &&
                    host.getCalibration().specialActive(NanochipCalibration.Family.CRYSTAL)
            ) {
                long amperage = module.laserAmperage();
                if (amperage >= 512L) {
                    eut = Math.max(1L, eut / (amperage / 256L));
                }
                int laserTier = module.laserHatchTier();
                if (laserTier > 9) {
                    duration = Math.max(floorTicks, duration / (laserTier - 9));
                }
            }
        }
        NanochipModuleMachine.applyOverclockEu(module, Math.max(1L, eut));
        RecipeHelper.setInputEUt(copy, 0L);
        copy.duration = Math.max(floorTicks, duration);
        copy.ocTier = oc;
        return copy;
    }

    public static GTRecipe moduleFlexibleOverclock(
        MetaMachine machine, GTRecipe recipe, OCParams params, OCResult result
    ) {
        GTRecipe direct = moduleOverclock(machine, recipe, params, result);
        GTRecipe modified;
        if (direct != null) {
            modified = direct;
        } else {
            modified = GTRecipeModifiers.ELECTRIC_OVERCLOCK
                .apply(OverclockingLogic.NON_PERFECT_OVERCLOCK_SUBTICK)
                .apply(machine, recipe, params, result);
        }
        // 现在缩放只有**一个**作用点（`ModuleRecipeLogic.setupRecipe`）⇒ 结构上不可能被缩两次。
        GTRecipe base = modified != null ? modified : recipe;
        return ParallelLogic.applyParallel(machine, base, Integer.MAX_VALUE, false).getFirst();
    }

    public static GTRecipe scaleOutputsForSimpleLogistics(MetaMachine machine, GTRecipe recipe) {
        if (recipe == null || !GTLModularConfig.isNanochipSimpleLogistics()) {
            return recipe;
        }
        if (
            !(machine instanceof NanochipModuleMachine module) ||
                module.getModuleKind() != NanochipModuleKind.ASSEMBLY_MATRIX
        ) {
            return recipe;
        }
        if (NanochipModuleMachine.SIMPLE_LOGISTICS_OUTPUT_MULTIPLIER >= 1.0D) {
            return recipe;
        }
        GTRecipe copy = recipe.copy();
        Map<RecipeCapability<?>, List<Content>> scaled = recipe.copyContents(
            recipe.outputs,
            ContentModifier.multiplier(
                NanochipModuleMachine.SIMPLE_LOGISTICS_OUTPUT_MULTIPLIER
            )
        );
        copy.outputs.clear();
        copy.outputs.putAll(scaled);
        return copy;
    }
}
