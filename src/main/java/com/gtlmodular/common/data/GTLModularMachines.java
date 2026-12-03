package com.gtlmodular.common.data;

import com.gregtechceu.gtceu.api.GTCEuAPI;
import com.gregtechceu.gtceu.api.data.RotationState;
import com.gregtechceu.gtceu.api.machine.MachineDefinition;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.machine.MultiblockMachineDefinition;
import com.gregtechceu.gtceu.api.machine.multiblock.PartAbility;
import com.gregtechceu.gtceu.api.pattern.BlockPattern;
import com.gregtechceu.gtceu.api.pattern.FactoryBlockPattern;
import com.gregtechceu.gtceu.api.pattern.Predicates;
import com.gregtechceu.gtceu.api.pattern.TraceabilityPredicate;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.GTRecipeType;
import com.gregtechceu.gtceu.api.recipe.logic.OCParams;
import com.gregtechceu.gtceu.api.recipe.logic.OCResult;
import com.gregtechceu.gtceu.api.registry.GTRegistries;
import com.gregtechceu.gtceu.api.registry.registrate.GTRegistrate;
import com.gregtechceu.gtceu.client.renderer.machine.OverlayTieredMachineRenderer;
import com.gregtechceu.gtceu.common.data.GTBlocks;
import com.gregtechceu.gtceu.common.data.GTCreativeModeTabs;
import com.gregtechceu.gtceu.common.data.GTRecipeModifiers;
import com.gregtechceu.gtceu.common.data.GTRecipeTypes;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.registries.ForgeRegistries;

import com.gtlmodular.GTLModular;
import com.gtlmodular.api.module.ModuleKind;
import com.gtlmodular.client.render.BlendingPatternHullRenderer;
import com.gtlmodular.common.compat.adaptive.AdaptiveGainHatches;
import com.gtlmodular.common.data.component.ComponentAssemblerMachines;
import com.gtlmodular.common.data.coolingtower.CoolingTowerCondensationCenterMachines;
import com.gtlmodular.common.data.fieldforge.FieldExtruderFactoryBlocks;
import com.gtlmodular.common.data.fieldforge.FieldExtruderFactoryMachines;
import com.gtlmodular.common.data.fuel.AccelerateHatches;
import com.gtlmodular.common.data.fuel.OverclockHatches;
import com.gtlmodular.common.data.host.MoltenModuleHostPattern;
import com.gtlmodular.common.data.hpfc.HpfcBlocks;
import com.gtlmodular.common.data.hpfc.HpfcItems;
import com.gtlmodular.common.data.hpfc.HpfcMachines;
import com.gtlmodular.common.data.module.SpaceOreModulePattern;
import com.gtlmodular.common.data.module.SpaceOrePatternLayers;
import com.gtlmodular.common.data.nanochip.NanochipCircuitComponents;
import com.gtlmodular.common.data.nanochip.NanochipMachines;
import com.gtlmodular.common.data.nanochip.NanochipMissingItems;
import com.gtlmodular.common.data.nanochip.NanochipMissingWafers;
import com.gtlmodular.common.data.pcb.SmallPcbFactoryMachines;
import com.gtlmodular.common.data.petrochem.PetrochemBlocks;
import com.gtlmodular.common.data.petrochem.PetrochemMachines;
import com.gtlmodular.common.data.print.DisposableToolPrintMachines;
import com.gtlmodular.common.data.requester.RequesterMachines;
import com.gtlmodular.common.data.stellar.StellarForgeBlocks;
import com.gtlmodular.common.data.stellar.StellarForgeCeramicItems;
import com.gtlmodular.common.data.stellar.StellarForgeDefinitionSetup;
import com.gtlmodular.common.data.tentacle.NyarlathotepsTentacleMachines;
import com.gtlmodular.common.data.tentacle.TentacleBlocks;
import com.gtlmodular.common.data.tentacle.TentacleItems;
import com.gtlmodular.common.data.thread.ThreadHatchMachines;
import com.gtlmodular.common.data.woodfactory.WoodFactoryBlocks;
import com.gtlmodular.common.data.woodfactory.WoodFactoryMachines;
import com.gtlmodular.common.item.PatternArchiveItem;
import com.gtlmodular.common.machine.MoltenBlastModuleMachine;
import com.gtlmodular.common.machine.MoltenModuleHostMachine;
import com.gtlmodular.common.machine.MoltenModuleMachineBase;
import com.gtlmodular.common.machine.MoltenPatternAssemblyPartMachine;
import com.gtlmodular.common.machine.MoltenSpaceOreModuleMachine;
import com.gtlmodular.common.machine.MoltenStripperModuleMachine;
import com.gtlmodular.common.machine.fuel.DualFluidTax;
import com.gtlmodular.common.machine.fuel.MoltenRelaxedElectricOverclock;
import com.gtlmodular.common.machine.output.BufferedMEOutputPartMachine;
import com.lowdragmc.lowdraglib.client.renderer.IRenderer;
import com.tterrag.registrate.util.entry.RegistryEntry;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

import static com.gregtechceu.gtceu.api.pattern.Predicates.abilities;
import static com.gregtechceu.gtceu.api.pattern.Predicates.blocks;
import static com.gregtechceu.gtceu.api.pattern.Predicates.controller;

public final class GTLModularMachines {

    private GTLModularMachines() {}

    public static final GTRegistrate REGISTRATE = GTRegistrate.create(GTLModular.MOD_ID);

    public static final RegistryEntry<CreativeModeTab> CREATIVE_TAB;

    static {
        // TAB_LOOKUP 的条目，而 TAB_LOOKUP 仅在注册条目前调用过
        // 因此建完标签页后必须立刻把它设为“当前标签页”，后续机器条目才会出现在创造/JEI。
        CREATIVE_TAB = REGISTRATE
            .defaultCreativeTab(
                GTLModular.MOD_ID,
                builder -> {
                    builder.displayItems(
                        new GTCreativeModeTabs.RegistrateDisplayItemsGenerator(
                            GTLModular.MOD_ID, REGISTRATE
                        )
                    );
                    builder.title(
                        REGISTRATE.addLang(
                            "itemGroup",
                            new ResourceLocation(
                                GTLModular.MOD_ID, "creative_tab"
                            ),
                            "GTL Modular"
                        )
                    );
                    builder.icon(
                        () -> GTLModularMachines.MOLTEN_MODULE_HOST == null ? new ItemStack(Items.LAVA_BUCKET) :
                            GTLModularMachines.MOLTEN_MODULE_HOST
                                .asStack()
                    );
                    builder.build();
                }
            )
            .register();
        REGISTRATE.creativeModeTab(() -> CREATIVE_TAB);
    }

    private static boolean initialized = false;

    public static MultiblockMachineDefinition MOLTEN_BLAST_MODULE;

    public static MultiblockMachineDefinition MOLTEN_STRIPPER_MODULE;

    public static MultiblockMachineDefinition MOLTEN_SPACE_ORE_MODULE;

    public static MultiblockMachineDefinition MOLTEN_MODULE_HOST;

    public static final int PATTERN_ASSEMBLY_MIN_TIER = 2;
    public static final int PATTERN_ASSEMBLY_MAX_TIER = 11;

    public static final Map<Integer, MachineDefinition> PATTERN_ASSEMBLY = new LinkedHashMap<>();

    public static final int SUPER_PATTERN_ASSEMBLY_TIER = 10;
    public static final int SUPER_PATTERN_ASSEMBLY_PAGES = MoltenPatternAssemblyPartMachine.MAX_PAGES;
    public static MachineDefinition SUPER_PATTERN_ASSEMBLY;

    public static void registerEventListeners(IEventBus modBus) {
        REGISTRATE.registerEventListeners(modBus);
        modBus.addGenericListener(
            MachineDefinition.class, GTLModularMachines::onMachineRegisterEvent
        );
    }

    private static void onMachineRegisterEvent(
        GTCEuAPI.RegisterEvent<ResourceLocation, MachineDefinition> event
    ) {
        init();
    }

    /** 仅在 GTM 机器注册窗口回调：触发本类初始化并执行注册链。 */
    public static void init() {
        if (initialized) {
            return;
        }
        initialized = true;

        registerModuleA();
        registerModuleB();
        registerModuleC();
        registerModuleHost();
        registerPatternAssemblies();
        registerSuperPatternAssembly();
        registerBufferedOutputAssembly();
        // `wildcard_pattern` + gtlcore 的官方兼容机器，这里不再注册任何通配符机器。
        ThreadHatchMachines.register();
        OverclockHatches.register();
        AccelerateHatches.register();
        if (ModList.get().isLoaded("gtmadvancedhatch")) {
            AdaptiveGainHatches.register();
        }
        NanochipMachines.register();
        DisposableToolPrintMachines.register();
        ComponentAssemblerMachines.register();
        SmallPcbFactoryMachines.register();
        NyarlathotepsTentacleMachines.register();
        FieldExtruderFactoryMachines.register();

        WoodFactoryMachines.register();
        PetrochemMachines.register();
        HpfcMachines.register();
        CoolingTowerCondensationCenterMachines.register();

        RequesterMachines.register();

        StellarForgeDefinitionSetup.configureNow(true);

        LargeChemicalReactorCoilSetup.configureNow();
    }

    public static void initBlocks() {
        NanochipBlocks.init();
        TentacleBlocks.init();
        // 奈亚配套物品（大脑/超级大脑/神经矩阵）—— 同样必须在 RegisterEvent<Item> 之前建条目
        TentacleItems.init();
        StellarForgeBlocks.init();
        FieldExtruderFactoryBlocks.init();

        // —— 时序要求同上：必须在 Forge 的 RegisterEvent<Block> 之前建好 Registrate 条目。
        WoodFactoryBlocks.init();
        PetrochemBlocks.init();
        // 同样必须在 Forge 的 RegisterEvent<Item> 之前建好 Registrate 条目，
        // 否则这些物品永远进不了物品注册表（与上面方块的时序要求同一原因）。
        NanochipCircuitComponents.init();
        NanochipMissingItems.init();
        // （量子/阿米/仄米/幺米/普朗克功率IC晶圆）—— 时序要求同上，且必须与缺件物品层同一个窗口。
        NanochipMissingWafers.init();
        // 时序要求同上（必须在 Forge 的 RegisterEvent<Item> 之前建好 Registrate 条目）。
        StellarForgeCeramicItems.init();
        HpfcItems.init();
        // 碳酸锶陶瓷射线吸收方块 + 氧化钴陶瓷导热方块）—— 必须在 RegisterEvent<Block> 之前建条目。
        HpfcBlocks.init();
        // 必须在 Forge 的 RegisterEvent<Item> **之前**建好 Registrate 条目，否则它永远进不了物品注册表。
        PatternArchiveItem.register();
    }

    private static void registerPatternAssemblies() {
        for (int tier = PATTERN_ASSEMBLY_MIN_TIER; tier <= PATTERN_ASSEMBLY_MAX_TIER; tier++) {
            registerPatternAssembly(tier);
        }
    }

    private static void registerPatternAssembly(int tier) {
        String tierName = MoltenPatternAssemblyPartMachine.tierName(tier);
        String id = tierName.toLowerCase(Locale.ROOT) + "_me_pattern_assembly";
        int slots = MoltenPatternAssemblyPartMachine.slotsForTier(tier);
        PATTERN_ASSEMBLY.put(
            tier,
            REGISTRATE
                .machine(
                    id,
                    holder -> new MoltenPatternAssemblyPartMachine(holder, tier, slots)
                )
                .rotationState(RotationState.ALL)
                .abilities(
                    PartAbility.IMPORT_ITEMS,
                    PartAbility.EXPORT_ITEMS,
                    PartAbility.IMPORT_FLUIDS,
                    PartAbility.EXPORT_FLUIDS
                )
                .tier(tier)
                .renderer(
                    () -> new OverlayTieredMachineRenderer(
                        tier,
                        new ResourceLocation(
                            "gtceu",
                            "block/machine/part/me_pattern_buffer"
                        )
                    )
                )
                .langValue(tierName + "猪咪样板总成")
                .tooltips(patternAssemblyTooltips(slots))
                .register()
        );
    }

    private static Component[] patternAssemblyTooltips(int slots) {
        return new Component[] {
            Component.translatable("gtlmodular.pattern_assembly.tooltip.0"),
            Component.translatable("gtlmodular.pattern_assembly.tooltip.slots", slots),
            Component.translatable("gtlmodular.pattern_assembly.tooltip.1"),
            Component.translatable("gtlmodular.pattern_assembly.tooltip.2"),
            Component.translatable("gtlmodular.pattern_assembly.tooltip.3"),
            Component.translatable("gtlmodular.pattern_assembly.tooltip.4"),
            Component.translatable("gtlmodular.pattern_assembly.tooltip.5"),
            Component.translatable("gtlmodular.pattern_assembly.tooltip.6"),
            Component.translatable("gtlmodular.pattern_assembly.tooltip.7"),
        };
    }

    private static void registerSuperPatternAssembly() {
        int slots = SUPER_PATTERN_ASSEMBLY_PAGES * MoltenPatternAssemblyPartMachine.PER_PAGE;
        SUPER_PATTERN_ASSEMBLY = REGISTRATE
            .machine(
                "super_me_pattern_assembly",
                holder -> new MoltenPatternAssemblyPartMachine(
                    holder, SUPER_PATTERN_ASSEMBLY_TIER, slots
                )
            )
            .rotationState(RotationState.ALL)
            .abilities(
                PartAbility.IMPORT_ITEMS,
                PartAbility.EXPORT_ITEMS,
                PartAbility.IMPORT_FLUIDS,
                PartAbility.EXPORT_FLUIDS
            )
            .tier(SUPER_PATTERN_ASSEMBLY_TIER)
            .renderer(GTLModularMachines::superPatternRenderer)
            .langValue("超级猪咪样板总成")
            .tooltips(patternAssemblyTooltips(slots))
            .register();
    }

    private static IRenderer superPatternRenderer() {
        ResourceLocation overlay = new ResourceLocation("gtceu", "block/machine/part/me_pattern_buffer");
        try {
            return new BlendingPatternHullRenderer(
                new ResourceLocation(
                    "gtladditions", "block/casings/infinity_input_dual_hatch_casing"
                ),
                overlay
            );
        } catch (Throwable ignored) {
            return new OverlayTieredMachineRenderer(SUPER_PATTERN_ASSEMBLY_TIER, overlay);
        }
    }

    private static void registerBufferedOutputAssembly() {
        REGISTRATE
            .machine("buffered_me_output_buffer", BufferedMEOutputPartMachine::new)
            .rotationState(RotationState.ALL)
            .abilities(PartAbility.EXPORT_ITEMS, PartAbility.EXPORT_FLUIDS)
            .tier(9)
            .renderer(
                () -> new OverlayTieredMachineRenderer(
                    9,
                    new ResourceLocation(
                        "gtceu",
                        "block/machine/part/me_extended_export_buffer"
                    )
                )
            )
            .langValue("ME Buffered Export Buffer")
            .register();
    }

    private static void registerModuleHost() {
        ModuleKind kind = ModuleKind.HOST;
        MOLTEN_MODULE_HOST = REGISTRATE
            .multiblock(kind.machineId(), MoltenModuleHostMachine::new)
            // 主机只允许水平(左右)旋转，不可上下翻转
            .rotationState(RotationState.NON_Y_AXIS)
            .recipeType(GTRecipeTypes.DUMMY_RECIPES)
            .pattern(MoltenModuleHostPattern::build)
            .appearanceBlock(() -> blockOf("gtlcore:iridium_casing"))
            .workableCasingRenderer(
                new ResourceLocation("gtlcore", "block/casings/iridium_casing"),
                gtceuId("block/multiblock/data_bank")
            )
            .tooltips(
                Component.translatable("block.gtlmodular.molten_module_host.desc")
            )
            .langValue(kind.displayNameZh())
            .register();
    }

    public static GTRecipe moltenEbfOverclock(
        MetaMachine machine, GTRecipe recipe, OCParams ocParams, OCResult ocResult
    ) {
        GTRecipe result = GTRecipeModifiers.ebfOverclock(machine, recipe, ocParams, ocResult);
        if (result == null && machine instanceof MoltenModuleMachineBase<?> module) {
            int required = recipe.data.contains("ebf_temp") ? recipe.data.getInt("ebf_temp") : -1;
            int coilTemp = module.getCoilTemperature();
            int maxTemp = coilTemp + 100 * Math.max(0, module.getTier() - 2);
            module.recordTemperatureFailure(required, coilTemp, maxTemp);
        }
        return result;
    }

    private static void registerModuleA() {
        ModuleKind kind = ModuleKind.BLAST;
        GTRecipeType recipeType = GTRegistries.RECIPE_TYPES.get(kind.recipeTypeId());
        if (recipeType == null) {
            GTLModular.LOGGER.warn("[gtlmodular] 模块A 配方表 {} 未注册，退回电力高炉", kind.recipeTypeId());
            recipeType = GTRecipeTypes.BLAST_RECIPES;
        }
        MOLTEN_BLAST_MODULE = REGISTRATE
            .multiblock(kind.machineId(), MoltenBlastModuleMachine::new)
            .rotationState(RotationState.ALL)
            .recipeType(recipeType)
            .recipeModifier(GTLModularMachines::moltenEbfOverclock)
            .appearanceBlock(GTBlocks.CASING_INVAR_HEATPROOF)
            .pattern(GTLModularMachines::blastShellPattern)
            .workableCasingRenderer(
                gtceuId("block/casings/solid/machine_casing_heatproof"),
                gtceuId("block/multiblock/electric_blast_furnace")
            )
            .beforeWorking(DualFluidTax::onBeforeWorking)
            .onWorking(DualFluidTax::onWorking)
            .langValue(kind.displayNameZh())
            .register();
        MOLTEN_BLAST_MODULE.setTooltipBuilder(MoltenBlastModuleMachine::appendConfiguredTooltips);
    }

    private static void registerModuleB() {
        ModuleKind kind = ModuleKind.STAR_CORE_STRIPPER;
        GTRecipeType recipeType = GTRegistries.RECIPE_TYPES.get(kind.recipeTypeId());
        if (recipeType == null) {
            GTLModular.LOGGER.warn(
                "[gtlmodular] 跳过模块B {}：配方表 {} 未注册", kind.machineId(), kind.recipeTypeId()
            );
            return;
        }
        MOLTEN_STRIPPER_MODULE = REGISTRATE
            .multiblock(kind.machineId(), MoltenStripperModuleMachine::new)
            .rotationState(RotationState.ALL)
            .recipeType(recipeType)
            .recipeModifier(MoltenRelaxedElectricOverclock::apply)
            .appearanceBlock(() -> blockOf("gtlcore:hyper_mechanical_casing"))
            .pattern(GTLModularMachines::stripperShellPattern)
            .workableCasingRenderer(
                new ResourceLocation(
                    "gtlcore", "block/casings/hyper_mechanical_casing"
                ),
                gtceuId("block/multiblock/fusion_reactor")
            )
            .beforeWorking(DualFluidTax::onBeforeWorking)
            .onWorking(DualFluidTax::onWorking)
            .langValue(kind.displayNameZh())
            .register();
        MOLTEN_STRIPPER_MODULE.setTooltipBuilder(
            MoltenStripperModuleMachine::appendConfiguredTooltips
        );
    }

    private static void registerModuleC() {
        ModuleKind kind = ModuleKind.SPACE_ORE_PROCESSOR;
        GTRecipeType recipeType = GTRegistries.RECIPE_TYPES.get(kind.recipeTypeId());
        if (recipeType == null) {
            GTLModular.LOGGER.warn(
                "[gtlmodular] 跳过模块C {}：配方表 {} 未注册", kind.machineId(), kind.recipeTypeId()
            );
            return;
        }
        MOLTEN_SPACE_ORE_MODULE = REGISTRATE
            .multiblock(kind.machineId(), MoltenSpaceOreModuleMachine::new)
            .rotationState(RotationState.ALL)
            .recipeType(recipeType)
            .recipeModifier(MoltenRelaxedElectricOverclock::apply)
            .appearanceBlock(() -> blockOf("gtlcore:space_elevator_mechanical_casing"))
            .pattern(GTLModularMachines::spaceShellPattern)
            .workableCasingRenderer(
                new ResourceLocation(
                    "gtlcore", "block/space_elevator_mechanical_casing"
                ),
                gtceuId("block/multiblock/data_bank")
            )
            .beforeWorking(DualFluidTax::onBeforeWorking)
            .onWorking(DualFluidTax::onWorking)
            .langValue(kind.displayNameZh())
            .register();
        MOLTEN_SPACE_ORE_MODULE.setTooltipBuilder(
            MoltenSpaceOreModuleMachine::appendConfiguredTooltips
        );
    }

    private static TraceabilityPredicate ioUnlimited(boolean allowParallel) {
        return HatchPredicates.ioUnlimited(allowParallel);
    }

    private static Block blockOf(String id) {
        Block b = ForgeRegistries.BLOCKS.getValue(new ResourceLocation(id));
        if (b == null) {
            throw new IllegalStateException("module shell missing block: " + id);
        }
        return b;
    }

    private static BlockPattern blastShellPattern(MultiblockMachineDefinition def) {
        TraceabilityPredicate casing = blocks(blockOf("gtceu:heatproof_machine_casing")).or(ioUnlimited(true));
        casing = casing.or(abilities(ThreadHatchMachines.THREAD_HATCH).setMaxGlobalLimited(1))
            .or(OverclockHatches.predicate())
            .or(AccelerateHatches.predicate());
        FactoryBlockPattern f = FactoryBlockPattern.start()
            .aisle(
                "CCCCC", "CCSCC", "CCCCC", "CCCCC", "HHHHH", "P.P.P", "P.P.P",
                "P.P.P"
            );
        f = f.where('S', controller(blocks(def.get())));
        f = f.where('C', casing);
        f = f.where(
            'H',
            blocks(
                blockOf(
                    "gtlcore:oxidation_resistant_hastelloy_n_mechanical_casing"
                )
            )
        );
        f = f.where('P', blocks(blockOf("gtceu:iridium_huge_fluid_pipe")));
        f = f.where('.', Predicates.any());
        return f.build();
    }

    private static BlockPattern stripperShellPattern(MultiblockMachineDefinition def) {
        TraceabilityPredicate casing = blocks(blockOf("gtlcore:hyper_mechanical_casing"))
            .or(ioUnlimited(false))
            .or(abilities(ThreadHatchMachines.THREAD_HATCH).setMaxGlobalLimited(1))
            .or(OverclockHatches.predicate())
            .or(AccelerateHatches.predicate());
        // 管道格：必须为硅岩管道，不可替换
        TraceabilityPredicate pipe = blocks(blockOf("gtceu:naquadah_huge_fluid_pipe"));
        FactoryBlockPattern f = FactoryBlockPattern.start()
            .aisle(
                "CCCCC", "CCSCC", "CCCCC", "CCCCC", "HHHHH", "P.P.P", "P.P.P",
                "P.P.P"
            );
        f = f.where('S', controller(blocks(def.get())));
        f = f.where('C', casing);
        f = f.where(
            'H',
            blocks(
                blockOf(
                    "gtlcore:oxidation_resistant_hastelloy_n_mechanical_casing"
                )
            )
        );
        f = f.where('P', pipe);
        f = f.where('.', Predicates.any());
        return f.build();
    }

    private static BlockPattern spaceShellPattern(MultiblockMachineDefinition def) {
        TraceabilityPredicate casing = SpaceOreModulePattern.casing()
            .or(ioUnlimited(true))
            .or(abilities(ThreadHatchMachines.THREAD_HATCH).setMaxGlobalLimited(1))
            .or(OverclockHatches.predicate())
            .or(AccelerateHatches.predicate());
        FactoryBlockPattern f = FactoryBlockPattern.start();
        for (String[] aisle : SpaceOrePatternLayers.AISLES) {
            f = f.aisle(aisle);
        }
        f = f.where('S', controller(blocks(def.get())));
        f = f.where('C', casing);
        f = f.where('I', SpaceOreModulePattern.internalSupport());
        f = f.where('B', SpaceOreModulePattern.moduleBase());
        f = f.where('P', SpaceOreModulePattern.powerSlot());
        f = f.where('.', Predicates.any());
        return f.build();
    }

    private static ResourceLocation gtceuId(String path) {
        return new ResourceLocation("gtceu", path);
    }
}
