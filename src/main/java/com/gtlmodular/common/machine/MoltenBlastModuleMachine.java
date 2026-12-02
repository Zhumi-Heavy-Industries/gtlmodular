package com.gtlmodular.common.machine;

import com.gregtechceu.gtceu.api.machine.IMachineBlockEntity;
import com.gregtechceu.gtceu.api.machine.feature.IRecipeLogicMachine;
import com.gregtechceu.gtceu.api.machine.feature.multiblock.IMultiPart;
import com.gregtechceu.gtceu.api.machine.trait.RecipeLogic;
import com.gregtechceu.gtceu.utils.FormattingUtil;

import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import com.gtladd.gtladditions.api.machine.IThreadModifierMachine;
import com.gtladd.gtladditions.api.machine.feature.IThreadModifierPart;
import com.gtladd.gtladditions.utils.ThreadMultiplierStrategy;
import com.gtlmodular.common.config.GTLModularConfig;
import com.gtlmodular.common.machine.boost.CoilBoostLogic;
import com.gtlmodular.common.machine.thread.IThreadHatchPart;
import org.gtlcore.gtlcore.api.recipe.RecipeResult;

import java.util.List;
import java.util.function.BiPredicate;

public class MoltenBlastModuleMachine extends MoltenModuleMachineBase<MoltenBlastModuleMachine>
    implements IThreadModifierMachine {

    public static final int BASE_THREADS = 64;

    public static final int THREAD_MULTIPLIER = 20;

    private IThreadModifierPart threadPart;

    @Override
    public IThreadModifierPart getThreadPartMachine() {
        return threadPart;
    }

    @Override
    public void setThreadPartMachine(IThreadModifierPart part) {
        this.threadPart = part;
    }

    @Override
    public int getAdditionalThread() {
        for (IMultiPart part : getParts()) {
            if (part instanceof IThreadHatchPart hatch) {
                return Math.max(0, hatch.getThreads());
            }
        }
        if (threadPart == null) {
            return 0;
        }
        int base = threadPart.getThreadCount();
        int strategy = ThreadMultiplierStrategy.INSTANCE.getAdditionalMultiplier(getDefinition());
        int perArray = strategy > 0 ? base / strategy : base;
        return (int) Math.min(Integer.MAX_VALUE, (long) perArray * THREAD_MULTIPLIER);
    }

    public int totalThreads() {
        return getAdditionalThread();
    }

    @Override
    public int engineParallelPerBatch() {
        return Math.max(1, super.getMaxParallel());
    }

    protected boolean showsThreadLine() {
        return getAdditionalThread() > 0;
    }

    @Override
    public int getMaxParallel() {
        int hatchParallel = super.getMaxParallel();
        int threads = totalThreads();
        if (threads <= 0) {
            return hatchParallel;
        }
        long value = (long) hatchParallel * threads / BASE_THREADS;
        return (int) Math.min(Integer.MAX_VALUE, value);
    }

    private static final BiPredicate<CompoundTag, IRecipeLogicMachine> BLAST_TEMPERATURE_CHECK = (data, machine) -> {
        if (!(machine instanceof MoltenBlastModuleMachine blast) || !data.contains("ebf_temp")) {
            return true;
        }
        int required = data.getInt("ebf_temp");
        if (blast.effectiveTemperature() >= required) {
            return true;
        }
        RecipeResult.of(machine, RecipeResult.FAIL_NO_ENOUGH_TEMPERATURE);
        return false;
    };

    public MoltenBlastModuleMachine(IMachineBlockEntity holder) {
        super(holder);
    }

    public static void appendConfiguredTooltips(ItemStack stack, List<Component> lines) {
        lines.add(
            Component.translatable(
                "gtlmodular.blast.tooltip.duration",
                Component.literal(
                    trimNumber(
                        GTLModularConfig
                            .getCoilDiscountDurationMultiplier()
                    )
                )
                    .withStyle(ChatFormatting.GOLD)
            )
                .withStyle(ChatFormatting.GRAY)
        );
        lines.add(
            Component.translatable(
                "gtlmodular.blast.tooltip.temperature",
                Component.literal(String.valueOf(TEMPERATURE_PER_VOLTAGE_TIER))
                    .withStyle(ChatFormatting.GOLD)
            )
                .withStyle(ChatFormatting.GRAY)
        );
        appendFluidTaxTooltip(lines);
        lines.add(
            Component.translatable("gtlmodular.blast.tooltip.cross_recipe")
                .withStyle(ChatFormatting.GRAY)
        );
        lines.add(
            Component.translatable("gtlmodular.blast.tooltip.parallel_hatch")
                .withStyle(ChatFormatting.GRAY)
        );
        lines.add(
            Component.translatable("gtlmodular.blast.tooltip.thread_hatch")
                .withStyle(ChatFormatting.GRAY)
        );
        lines.add(
            Component.translatable(
                "gtlmodular.blast.tooltip.thread_multiplier",
                Component.literal(String.valueOf(THREAD_MULTIPLIER))
                    .withStyle(ChatFormatting.GOLD)
            )
                .withStyle(ChatFormatting.GRAY)
        );
    }

    @Override
    protected RecipeLogic createRecipeLogic(Object... args) {
        return new MoltenModuleRecipeLogic(this, BLAST_TEMPERATURE_CHECK);
    }

    @Override
    public void onStructureFormed() {
        super.onStructureFormed();
        applyCoilDiscount();
    }

    @Override
    public void onStructureInvalid() {
        super.onStructureInvalid();
        getRecipeLogic().setReduction(1.0, 1.0);
    }

    private void applyCoilDiscount() {
        int coilTemp = hostCoilTemperature();
        double durationMultiplier = GTLModularConfig.getCoilDiscountDurationMultiplier();
        if (coilTemp <= 0) {
            getRecipeLogic().setReduction(1.0, durationMultiplier);
            return;
        }
        double euFactor = CoilBoostLogic.euFactorForTemperature(coilTemp);
        getRecipeLogic().setReduction(euFactor, durationMultiplier);
    }

    @Override
    public void onHostLinked() {
        if (isFormed()) {
            applyCoilDiscount();
        }
    }

    @Override
    public void addDisplayText(List<Component> textList) {
        if (isFormed() && getRecipeLogic() != null) {
            applyCoilDiscount();
        }
        super.addDisplayText(textList);
        if (isFormed()) {
            addHeatCapacityLine(textList);
            if (showsThreadLine()) {
                textList.add(
                    Component.translatable(
                        "gtladditions.multiblock.threads",
                        Component.literal(String.valueOf(totalThreads()))
                            .withStyle(ChatFormatting.GOLD)
                    )
                        .withStyle(ChatFormatting.GRAY)
                );
            }
        }
    }

    protected void addHeatCapacityLine(List<Component> textList) {
        int coilTemp = hostCoilTemperature();
        if (coilTemp <= 0) {
            textList.add(
                Component.translatable("gtlmodular.gui.molten.no_coil")
                    .withStyle(ChatFormatting.RED)
            );
            return;
        }
        textList.add(
            Component.translatable(
                "gtlmodular.gui.molten.heat",
                FormattingUtil.formatNumbers(effectiveTemperature())
            )
        );
        int required = getLastTempFailRequired();
        if (required >= 0) {
            textList.add(
                Component.translatable(
                    "gtlmodular.gui.molten.required_heat",
                    FormattingUtil.formatNumbers(required)
                )
                    .withStyle(ChatFormatting.RED)
            );
        }
    }
}
