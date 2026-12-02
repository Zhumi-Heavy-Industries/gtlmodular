package com.gtlmodular.common.data;

import com.gregtechceu.gtceu.GTCEu;
import com.gregtechceu.gtceu.api.machine.MachineDefinition;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.machine.MultiblockMachineDefinition;
import com.gregtechceu.gtceu.api.pattern.BlockPattern;
import com.gregtechceu.gtceu.api.pattern.FactoryBlockPattern;
import com.gregtechceu.gtceu.api.pattern.MultiblockShapeInfo;
import com.gregtechceu.gtceu.api.pattern.Predicates;
import com.gregtechceu.gtceu.api.pattern.TraceabilityPredicate;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.OverclockingLogic;
import com.gregtechceu.gtceu.api.recipe.RecipeHelper;
import com.gregtechceu.gtceu.api.recipe.logic.OCParams;
import com.gregtechceu.gtceu.api.recipe.logic.OCResult;
import com.gregtechceu.gtceu.api.recipe.modifier.RecipeModifierList;
import com.gregtechceu.gtceu.api.registry.GTRegistries;
import com.gregtechceu.gtceu.common.data.GTBlocks;
import com.gregtechceu.gtceu.common.data.GTMachines;
import com.gregtechceu.gtceu.common.data.GTRecipeModifiers;

import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.event.lifecycle.FMLLoadCompleteEvent;

import com.gtlmodular.common.config.GTLModularConfig;
import com.gtlmodular.common.machine.multiblock.CoilLargeChemicalReactorMachine;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Locale;

public final class LargeChemicalReactorCoilSetup {

    private static final ResourceLocation LCR_ID = GTCEu.id("large_chemical_reactor");

    private static final String TOOLTIP_KEY = "gtlmodular.machine.large_chemical_reactor.tooltip.0";

    /** 幂等闸门：早窗口配置成功（或确认关闭）后，FMLLoadComplete 的兜底不再重复换类/换图案。 */
    private static boolean configured;

    private LargeChemicalReactorCoilSetup() {}

    public static void configureNow() {
        if (configured) {
            return;
        }
        if (!GTLModularConfig.isLcrCoilEnabled()) {
            configured = true;

            return;
        }
        MachineDefinition definition = GTRegistries.MACHINES.get(LCR_ID);
        if (!(definition instanceof MultiblockMachineDefinition lcr)) {

            return;
        }
        configured = true;

        lcr.setMachineSupplier(CoilLargeChemicalReactorMachine::new);

        lcr.setPatternFactory(() -> buildPattern(lcr));
        applyShapes(lcr);

        lcr.setRecipeModifier(
            new RecipeModifierList(
                GTRecipeModifiers.DEFAULT_ENVIRONMENT_REQUIREMENT,
                LargeChemicalReactorCoilSetup::applyCoilOverclock
            )
        );

        applyGtoTooltip(lcr);
    }

    @SubscribeEvent
    public static void onLoadComplete(FMLLoadCompleteEvent event) {
        event.enqueueWork(
            () -> {
                if (!configured) {

                    configureNow();
                }
                MachineDefinition definition = GTRegistries.MACHINES.get(LCR_ID);
                if (definition instanceof MultiblockMachineDefinition lcr && GTLModularConfig.isLcrCoilEnabled()) {
                    applyGtoTooltip(lcr);
                }
            }
        );
    }

    private static void applyGtoTooltip(@NotNull MultiblockMachineDefinition lcr) {
        lcr.setTooltipBuilder(
            (stack, tooltip) -> {
                tooltip.add(GTMachines.defaultEnvironmentRequirement());
                tooltip.add(Component.translatable(TOOLTIP_KEY));
            }
        );
    }

    private static BlockPattern buildPattern(@NotNull MultiblockMachineDefinition definition) {
        TraceabilityPredicate casing = Predicates.blocks(GTBlocks.CASING_PTFE_INERT.get()).setMinGlobalLimited(10);
        TraceabilityPredicate abilities = Predicates.autoAbilities(definition.getRecipeTypes())
            .or(Predicates.autoAbilities(true, false, false));
        return FactoryBlockPattern.start()
            .aisle("XXX", "XCX", "XXX")
            .aisle("XXX", "XPX", "XXX")
            .aisle("XXX", "XSX", "XXX")
            .where('S', Predicates.controller(Predicates.blocks(definition.getBlock())))
            .where('X', casing.or(abilities))
            .where('P', Predicates.blocks(GTBlocks.CASING_POLYTETRAFLUOROETHYLENE_PIPE.get()))
            .where('C', Predicates.heatingCoils().setExactLimit(1))
            .build();
    }

    private static void applyShapes(@NotNull MultiblockMachineDefinition lcr) {
        lcr.setShapes(
            () -> {
                MultiblockShapeInfo.ShapeInfoBuilder builder = MultiblockShapeInfo.builder()
                    .where('S', lcr, Direction.NORTH)
                    .where('X', GTBlocks.CASING_PTFE_INERT.getDefaultState())
                    .where(
                        'P',
                        GTBlocks.CASING_POLYTETRAFLUOROETHYLENE_PIPE
                            .getDefaultState()
                    )
                    .where('C', GTBlocks.COIL_CUPRONICKEL.getDefaultState())
                    .where('I', GTMachines.ITEM_IMPORT_BUS[3], Direction.NORTH)
                    .where('E', GTMachines.ENERGY_INPUT_HATCH[3], Direction.NORTH)
                    .where('O', GTMachines.ITEM_EXPORT_BUS[3], Direction.NORTH)
                    .where('F', GTMachines.FLUID_IMPORT_HATCH[3], Direction.NORTH)
                    .where('M', GTMachines.MAINTENANCE_HATCH, Direction.NORTH)
                    .where('H', GTMachines.FLUID_EXPORT_HATCH[3], Direction.NORTH);
                return List.of(
                    builder.aisle("IXO", "FSH", "XMX")
                        .aisle("XXX", "XPX", "XXX")
                        .aisle("XEX", "XCX", "XXX")
                        .build()
                );
            }
        );
    }

    private static GTRecipe applyCoilOverclock(
        @NotNull MetaMachine machine,
        @NotNull GTRecipe recipe,
        @NotNull OCParams params,
        @NotNull OCResult result
    ) {
        if (!(machine instanceof CoilLargeChemicalReactorMachine lcr) || !lcr.isFormed()) {
            // 理论到不了：定义换机后必为本类；未成形时按本包原定义（完美超频）兜底，避免任何异常路径卡配方。
            return GTRecipeModifiers.ELECTRIC_OVERCLOCK
                .apply(OverclockingLogic.PERFECT_OVERCLOCK_SUBTICK)
                .apply(machine, recipe, params, result);
        }
        int recipeTier = RecipeHelper.getRecipeEUtTier(recipe);
        double durationFactor = lcr.getOverclockDurationFactor(recipeTier);
        OverclockingLogic logic = new OverclockingLogic(durationFactor, OverclockingLogic.STD_VOLTAGE_FACTOR, true);
        return GTRecipeModifiers.ELECTRIC_OVERCLOCK
            .apply(logic)
            .apply(machine, recipe, params, result);
    }

    /** 倍率显示成两位小数（0.5 → "0.50"），避免日志里出现 0.30000000000000004 这种。 */
    private static String fmt(double value) {
        return String.format(Locale.ROOT, "%.2f", value);
    }
}
