package com.gtlmodular.common.data.tentacle;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.machine.multiblock.CleanroomType;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.GTRecipeType;
import com.gregtechceu.gtceu.api.recipe.lookup.GTRecipeLookup;
import com.gregtechceu.gtceu.api.registry.GTRegistries;
import com.gregtechceu.gtceu.common.data.GTRecipeTypes;
import com.gregtechceu.gtceu.data.recipe.builder.GTRecipeBuilder;

import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.material.Fluid;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.registries.ForgeRegistries;

import com.gtlmodular.GTLModular;
import com.lowdragmc.lowdraglib.side.fluid.FluidStack;
import org.gtlcore.gtlcore.common.data.GTLRecipeTypes;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

public final class TentacleRecipes {

    private static final ResourceLocation CEREBRUM_ID = rl("cerebrum");
    private static final long CEREBRUM_EUT = 30L;
    private static final int CEREBRUM_DURATION = 200;

    private static final ResourceLocation QUARK_PIPE_ID = rl("quark_pipe");
    private static final long QUARK_PIPE_EUT = 31_457_280L;
    private static final int QUARK_PIPE_DURATION = 400;

    private static final int RESEARCH_EUT = 31_457_280;
    private static final int RESEARCH_CWUT = 2048;
    private static final int RESEARCH_TOTAL_CWU = 8_192_000;

    private static final TagKey<Item> SPAWN_EGGS = TagKey.create(Registries.ITEM, rl("spawn_eggs"));

    private static final TagKey<Item> CIRCUITS_UEV = TagKey
        .create(Registries.ITEM, new ResourceLocation("gtceu", "circuits/uev"));
    private static final TagKey<Item> CIRCUITS_UIV = TagKey
        .create(Registries.ITEM, new ResourceLocation("gtceu", "circuits/uiv"));

    // 出处（GTOCore 26.10.1 字节码，反编译后逐条核对）：

    private static final long BIOCOMPUTER_CASING_EUT = 524_288L;
    private static final int BIOCOMPUTER_CASING_DURATION = 400;

    private static final long NICH_EUT = 2_097_152L;
    private static final int NICH_DURATION = 200;

    private static final long GWCA_EMPTY_EUT = 33_554_432L;
    private static final int GWCA_EMPTY_DURATION = 323;
    private static final int GWCA_RESEARCH_EUT = 8_388_608;
    private static final int GWCA_RESEARCH_CWUT = 1024;
    private static final int GWCA_RESEARCH_TOTAL_CWU = 1_843_200;

    private static final long GWCA_COMPUTING_EUT = 33_554_432L;
    private static final int GWCA_COMPUTING_DURATION = 300;

    private static final long RYDBERG_EUT = 8_388_608L;
    private static final int RYDBERG_DURATION = 560;

    private static final long RELATIVISTIC_EUT = 134_217_728L;
    private static final int RELATIVISTIC_DURATION = 800;

    private static final long OBSIDIAN_MATRIX_EUT = 62_914_560L;
    private static final int OBSIDIAN_MATRIX_DURATION = 1600;

    private static final String[][] QUARK_PIPE_ITEMS = {
        { "gtceu:naquadah_frame", "4" },
        { "gtceu:enriched_naquadah_frame", "4" },
        { "gtceu:naquadria_frame", "4" },
        { "gtceu:vibranium_frame", "4" },
        { "gtceu:heavy_quark_degenerate_matter_tiny_fluid_pipe", "16" },
        { "gtceu:fullerene_polymer_matrix_pulp_tiny_fluid_pipe", "16" },
        { "gtceu:neutronium_tiny_fluid_pipe", "16" },
        { "gtceu:enderium_tiny_fluid_pipe", "16" },
        { "gtceu:uiv_electric_pump", "2" },
        { "gtceu:chromatic_glass_plate", "8" },
    };

    private static final String[][] QUARK_PIPE_FLUIDS = {
        { "gtceu:mutated_living_solder", "1152" },
        { "gtceu:super_mutated_living_solder", "1152" },
        { "gtceu:mithril", "2304" },
        { "gtceu:uruium", "2304" },
    };

    private static final String RESEARCH_STACK_ID = "gtceu:heavy_quark_degenerate_matter_nonuple_fluid_pipe";
    private static final String RESEARCH_DATA_ID = "gtceu:data_module";

    private static Map<RecipeType<?>, Map<ResourceLocation, Recipe<?>>> byTypeMap;

    private static Field byTypeField;
    private static boolean byTypeFailed;

    private TentacleRecipes() {}

    public static void register() {
        MinecraftForge.EVENT_BUS.addListener(TentacleRecipes::onServerStarted);
    }

    private static void onServerStarted(ServerStartedEvent event) {
        install(event.getServer());
    }

    public static synchronized void install(MinecraftServer server) {
        if (server == null) {
            return;
        }
        try {
            RecipeManager manager = server.getRecipeManager();
            byTypeMap = byType(manager);
            int ok = 0;
            ok += inject(GTRecipeTypes.EXTRACTOR_RECIPES, buildCerebrum());
            ok += inject(GTRecipeTypes.ASSEMBLY_LINE_RECIPES, buildQuarkPipe());
            ok += installSafe(
                GTRecipeTypes.ASSEMBLY_LINE_RECIPES,
                TentacleRecipes::buildGwcaEmptyComponent,
                "GWCA空组件"
            );
            ok += installSafe(
                GTLRecipeTypes.PRECISION_ASSEMBLER_RECIPES,
                TentacleRecipes::buildRydbergSpinorialAssembly,
                "里德堡旋量集群"
            );
            ok += installSafe(
                GTLRecipeTypes.ASSEMBLER_MODULE_RECIPES,
                TentacleRecipes::buildRelativisticSpinorialMemorySystem,
                "相对论旋量存储器"
            );
            ok += installSafe(
                GTLRecipeTypes.ASSEMBLER_MODULE_RECIPES,
                TentacleRecipes::buildObsidianMatrix,
                "黑曜石矩阵"
            );
            int coreOk = installControlCores();
            ok += installSafe(
                GTRecipeTypes.ASSEMBLY_LINE_RECIPES,
                TentacleRecipes::buildNyarlathotepsTentacle,
                "奈亚主机"
            );

        } catch (Throwable t) {
            GTLModular.LOGGER.warn("[gtlmodular] 奈亚之触运行期配方注入失败（已忽略，不影响启动）：{}", t.toString());
        }
    }

    private static GTRecipe buildCerebrum() {
        Item cerebrum = TentacleItems.CEREBRUM.get();
        if (cerebrum == null) {

            return null;
        }
        Ingredient eggs = Ingredient.of(SPAWN_EGGS);
        if (eggs.getItems().length == 0) {}

        return GTRecipeTypes.EXTRACTOR_RECIPES
            .recipeBuilder(CEREBRUM_ID)
            .notConsumable(eggs)
            .outputItems(new ItemStack(cerebrum))
            .EUt(CEREBRUM_EUT)
            .duration(CEREBRUM_DURATION)
            .buildRawRecipe();
    }

    private static GTRecipe buildQuarkPipe() {
        Item output = item("gtlmodular:quark_pipe");
        if (output == null) {

            return null;
        }
        ItemStack researchStack = stack(RESEARCH_STACK_ID, 1);
        ItemStack dataStack = stack(RESEARCH_DATA_ID, 1);
        if (researchStack.isEmpty() || dataStack.isEmpty()) {

            return null;
        }

        List<ItemStack> items = new ArrayList<>();
        for (String[] entry : QUARK_PIPE_ITEMS) {
            ItemStack stack = stack(entry[0], Integer.parseInt(entry[1]));
            if (stack.isEmpty()) {

                return null;
            }
            items.add(stack);
        }
        List<FluidStack> fluids = new ArrayList<>();
        for (String[] entry : QUARK_PIPE_FLUIDS) {
            FluidStack stack = fluid(entry[0], Integer.parseInt(entry[1]));
            if (stack == null) {

                return null;
            }
            fluids.add(stack);
        }

        GTRecipeBuilder builder = GTRecipeTypes.ASSEMBLY_LINE_RECIPES.recipeBuilder(QUARK_PIPE_ID);
        for (ItemStack stack : items) {
            builder.inputItems(stack);
        }
        builder.inputItems(CIRCUITS_UEV, 8);
        builder.inputItems(CIRCUITS_UIV, 4);
        builder.inputFluids(fluids.toArray(new FluidStack[0]));
        builder.outputItems(new ItemStack(output));
        builder.EUt(QUARK_PIPE_EUT).duration(QUARK_PIPE_DURATION);
        builder.stationResearch(
            b -> b.researchStack(researchStack)
                .dataStack(dataStack)
                .EUt(RESEARCH_EUT)
                .CWUt(RESEARCH_CWUT, RESEARCH_TOTAL_CWU)
        );

        GTRecipe recipe = builder.buildRawRecipe();
        for (GTRecipeBuilder.ResearchRecipeEntry entry : builder.researchRecipeEntries()) {
            GTRecipeTypes.ASSEMBLY_LINE_RECIPES.addDataStickEntry(entry.researchId(), recipe);

            injectStationResearch("夸克管道", rl("quark_pipe_research_station"), entry);
        }
        return recipe;
    }

    /** 奈亚主机：GTO 组装线原方参数（{@code AssemblyLine.class} 字节码：EUt 7864320 / 3200t）。 */
    private static final long TENTACLE_EUT = 7_864_320L;

    private static final int TENTACLE_DURATION = 3200;

    private static final String TENTACLE_RESEARCH_STACK_ID = "gtlmodular:quark_pipe";

    private static final int TENTACLE_RESEARCH_EUT = 31_457_280;
    private static final int TENTACLE_RESEARCH_CWUT = 2048;
    private static final int TENTACLE_RESEARCH_TOTAL_CWU = 16_384_000;

    private static GTRecipe buildNyarlathotepsTentacle() {
        Item output = item("gtlmodular:nyarlathoteps_tentacle");
        if (output == null) {

            return null;
        }
        List<ItemStack> items = inputStacks(
            "奈亚主机",
            new String[][] {
                { "gtlcore:infinite_cell_component", "64" },
                { "gtceu:advanced_assembly_line", "64" },
                { "gtceu:circuit_assembly_line", "64" },
                { "kubejs:spacetime_assembly_line_casing", "16" },
                { "kubejs:spacetime_assembly_line_unit", "16" },
                { "kubejs:molecular_coil", "32" },
                { "gtceu:uev_emitter", "32" },
                { "gtceu:uev_sensor", "32" },
                { "kubejs:precision_circuit_assembly_robot_mk3", "64" },
                { "gtceu:max_battery", "1" },
                { "gtceu:double_dalisenite_plate", "32" },
            }
        );
        if (items == null) {
            return null;
        }
        List<FluidStack> fluids = inputFluidStacks(
            "奈亚主机",
            new String[][] {
                { "gtceu:borosilicate_glass", "3204" },
                { "gtceu:silicone_rubber", "5760" },
                { "gtceu:uranium_triplatinum", "1296" },
                { "gtceu:stellite_100", "5184" },
            }
        );
        if (fluids == null) {
            return null;
        }
        ItemStack researchStack = stack(TENTACLE_RESEARCH_STACK_ID, 1);
        ItemStack dataStack = stack(DATA_MODULE_ID, 1);
        if (researchStack.isEmpty() || dataStack.isEmpty()) {

            return null;
        }

        GTRecipeBuilder builder = GTRecipeTypes.ASSEMBLY_LINE_RECIPES.recipeBuilder(rl("nyarlathoteps_tentacle"));
        for (ItemStack stack : items) {
            builder.inputItems(stack);
        }
        TagKey<Item> circuits = TagKey.create(Registries.ITEM, new ResourceLocation("gtceu", "circuits/uiv"));
        builder.inputItems(circuits, 64);
        builder.inputFluids(fluids.toArray(new FluidStack[0]));
        builder.outputItems(new ItemStack(output));
        builder.EUt(TENTACLE_EUT).duration(TENTACLE_DURATION);
        builder.stationResearch(
            b -> b.researchStack(researchStack)
                .dataStack(dataStack)
                .EUt(TENTACLE_RESEARCH_EUT)
                .CWUt(TENTACLE_RESEARCH_CWUT, TENTACLE_RESEARCH_TOTAL_CWU)
        );

        GTRecipe recipe = builder.buildRawRecipe();
        for (GTRecipeBuilder.ResearchRecipeEntry entry : builder.researchRecipeEntries()) {
            GTRecipeTypes.ASSEMBLY_LINE_RECIPES.addDataStickEntry(entry.researchId(), recipe);
            injectStationResearch("奈亚主机", rl("nyarlathoteps_tentacle_research_station"), entry);
        }

        return recipe;
    }

    private static GTRecipe buildGwcaEmptyComponent() {
        ItemStack output = stack("gtlmodular:gwca_empty_component", 1);
        ItemStack researchStack = stack("gtlmodular:nich_empty_component", 1);
        ItemStack dataStack = stack("gtceu:data_module", 1);
        if (output.isEmpty() || researchStack.isEmpty() || dataStack.isEmpty()) {

            return null;
        }
        List<ItemStack> items = inputStacks(
            "GWCA空组件",
            new String[][] {
                { "gtceu:advanced_computer_casing", "1" },
                { "gtlmodular:neural_matrix", "4" },
                { "gtceu:uev_fluid_regulator", "1" },
                { "gtceu:enderium_large_fluid_pipe", "2" },
                { "gtceu:network_switch", "4" },
            }
        );
        if (items == null) {
            return null;
        }
        FluidStack cryotheum = fluid("gtceu:liquid_helium", 2000);
        if (cryotheum == null) {

            return null;
        }

        GTRecipeBuilder builder = GTRecipeTypes.ASSEMBLY_LINE_RECIPES.recipeBuilder(rl("gwca_empty_component"));
        for (ItemStack stack : items) {
            builder.inputItems(stack);
        }
        builder.inputItems(CIRCUITS_UEV, 4);
        builder.inputFluids(cryotheum);
        builder.outputItems(output);
        builder.EUt(GWCA_EMPTY_EUT).duration(GWCA_EMPTY_DURATION);
        builder.stationResearch(
            b -> b.researchStack(researchStack)
                .dataStack(dataStack)
                .EUt(GWCA_RESEARCH_EUT)
                .CWUt(GWCA_RESEARCH_CWUT, GWCA_RESEARCH_TOTAL_CWU)
        );

        GTRecipe recipe = builder.buildRawRecipe();
        for (GTRecipeBuilder.ResearchRecipeEntry entry : builder.researchRecipeEntries()) {
            GTRecipeTypes.ASSEMBLY_LINE_RECIPES.addDataStickEntry(entry.researchId(), recipe);

            injectStationResearch("GWCA空组件", rl("gwca_empty_component_research_station"), entry);
        }
        return recipe;
    }

    private static GTRecipe buildRydbergSpinorialAssembly() {
        ItemStack output = stack("gtlmodular:rydberg_spinorial_assembly", 1);
        if (output.isEmpty()) {
            return null;
        }
        List<ItemStack> items = inputStacks(
            "里德堡旋量集群",
            new String[][] {
                { "kubejs:cryogenic_interface", "1" },
                { "kubejs:rotating_transparent_surface", "1" },
                { "kubejs:exotic_chip", "1" },
                { "kubejs:x_ray_waveguide", "1" },
            }
        );
        if (items == null) {
            return null;
        }
        List<FluidStack> fluids = inputFluidStacks(
            "里德堡旋量集群",
            new String[][] {
                { "gtceu:quantum_dots", "10" },
                { "gtceu:zylon", "144" },
                { "gtceu:liquid_hydrogen", "10" },
            }
        );
        if (fluids == null) {
            return null;
        }
        FluidStack xenon = fluid("gtceu:xenon", 10);
        if (xenon == null) {

            return null;
        }

        GTRecipeBuilder builder = GTLRecipeTypes.PRECISION_ASSEMBLER_RECIPES.recipeBuilder(
            rl("rydberg_spinorial_assembly")
        );
        for (ItemStack stack : items) {
            builder.inputItems(stack);
        }
        builder.notConsumableFluid(xenon);
        builder.inputFluids(fluids.toArray(new FluidStack[0]));
        builder.outputItems(output);
        builder.EUt(RYDBERG_EUT).duration(RYDBERG_DURATION);
        builder.cleanroom(CleanroomType.CLEANROOM);
        return builder.buildRawRecipe();
    }

    private static GTRecipe buildRelativisticSpinorialMemorySystem() {
        ItemStack output = stack("gtlmodular:relativistic_spinorial_memory_system", 1);
        if (output.isEmpty()) {
            return null;
        }
        List<ItemStack> items = inputStacks(
            "相对论旋量存储器",
            new String[][] {
                { "gtceu:neutron_reflector", "2" },
                { "gtlmodular:rydberg_spinorial_assembly", "1" },
                { "kubejs:charged_lepton_trap_crystal", "4" },
                { "gtceu:legendarium_single_wire", "2" },
                { "gtceu:uhv_field_generator", "1" },
                { "gtceu:uiv_sensor", "1" },
                { "gtceu:fusion_coil", "1" },
            }
        );
        if (items == null) {
            return null;
        }
        List<FluidStack> fluids = inputFluidStacks(
            "相对论旋量存储器",
            new String[][] {
                { "gtceu:uu_matter", "10000" },
                { "gtceu:noble_gas", "2000" },
                { "gtceu:cosmic_computing_mixture", "1000" },
                { "gtceu:neutronium", "1296" },
            }
        );
        if (fluids == null) {
            return null;
        }

        GTRecipeBuilder builder = GTLRecipeTypes.ASSEMBLER_MODULE_RECIPES.recipeBuilder(
            rl("relativistic_spinorial_memory_system")
        );
        for (ItemStack stack : items) {
            builder.inputItems(stack);
        }
        builder.inputFluids(fluids.toArray(new FluidStack[0]));
        builder.outputItems(output);
        builder.EUt(RELATIVISTIC_EUT).duration(RELATIVISTIC_DURATION);
        builder.addData("SEPMTier", 4);
        return builder.buildRawRecipe();
    }

    private static GTRecipe buildObsidianMatrix() {
        ItemStack output = stack("gtlmodular:obsidian_matrix", 1);
        if (output.isEmpty()) {
            return null;
        }
        List<ItemStack> items = inputStacks(
            "黑曜石矩阵",
            new String[][] {
                { "kubejs:supracausal_printed_circuit_board", "8" },
                { "kubejs:supracausal_processing_core", "16" },
                { "kubejs:dark_matter", "1" },
                { "kubejs:proto_matter", "1" },
                { "kubejs:hui_circuit_5", "1" },
                { "kubejs:stabilized_wormhole_generator", "1" },
                { "gtlmodular:relativistic_spinorial_memory_system", "1" },
                { "kubejs:nuclear_clock", "1" },
                { "gtceu:naquadriatictaranium_plate", "32" },
                { "kubejs:fullerene_polymer_matrix_fine_tubing", "64" },
                { "minecraft:obsidian", "65536" },
                { "minecraft:crying_obsidian", "65536" },
            }
        );
        if (items == null) {
            return null;
        }
        List<FluidStack> fluids = inputFluidStacks(
            "黑曜石矩阵",
            new String[][] {
                { "gtceu:neutronium", "1152" },
                { "gtceu:cosmic_computing_mixture", "16000" },
                { "gtceu:super_mutated_living_solder", "32000" },
            }
        );
        if (fluids == null) {
            return null;
        }

        GTRecipeBuilder builder = GTLRecipeTypes.ASSEMBLER_MODULE_RECIPES.recipeBuilder(rl("obsidian_matrix"));
        for (ItemStack stack : items) {
            builder.inputItems(stack);
        }
        builder.inputFluids(fluids.toArray(new FluidStack[0]));
        builder.outputItems(output);
        builder.EUt(OBSIDIAN_MATRIX_EUT).duration(OBSIDIAN_MATRIX_DURATION);
        builder.addData("SEPMTier", 4);
        return builder.buildRawRecipe();
    }

    private static final ResourceLocation COMPONENT_ASSEMBLY_LINE_TYPE_ID = new ResourceLocation(
        "gtceu", "component_assembly_line"
    );

    private static final String CATIER_KEY = "CATier";

    private static final String DATA_MODULE_ID = "gtceu:data_module";

    private static final TierSpec[] CONTROL_CORE_TIERS = {
        // gtlmodular:super_cerebrum（超级大脑），避免与其它模组的研究样本撞 researchId。
        new TierSpec(
            8,
            "uv",
            "UV",
            "gtceu:tritanium_ring",
            "gtceu:fine_americium_wire",
            "gtceu:yttrium_barium_cuprate_single_wire",
            "gtceu:yttrium_barium_cuprate_single_cable",
            "gtceu:naquadria_foil",
            "gtceu:naquadah_large_fluid_pipe",
            "gtceu:tritanium",
            "gtceu:soldering_alloy",
            "gtceu:lubricant",
            "gtceu:styrene_butadiene_rubber",
            "gtceu:naquadria",
            "gtceu:circuits/uv",
            "uv",
            "gtceu:hpca_advanced_computation_component",
            "gtceu:data_module",
            1,
            "gtlmodular:integrated_control_core_uv",
            "gtlmodular:super_cerebrum"
        ),
        new TierSpec(
            9,
            "uhv",
            "UHV",
            "gtceu:orichalcum_ring",
            "gtceu:fine_abyssalalloy_wire",
            "gtceu:europium_single_wire",
            "gtceu:europium_single_cable",
            "gtceu:styrene_butadiene_rubber_foil",
            "gtceu:neutronium_normal_fluid_pipe",
            "gtceu:orichalcum",
            "gtceu:ruthenium_trinium_americium_neutronate",
            "gtceu:mutated_living_solder",
            "gtceu:lubricant",
            "gtceu:styrene_butadiene_rubber",
            "gtceu:circuits/uhv",
            "uhv",
            "gtceu:hpca_advanced_computation_component",
            "gtlmodular:neural_matrix",
            2,
            "gtlmodular:integrated_control_core_uhv",
            "gtlmodular:integrated_control_core_uv"
        ),
        new TierSpec(
            10,
            "uev",
            "UEV",
            "gtceu:hastelloyx_78_ring",
            "gtceu:fine_titansteel_wire",
            "gtceu:mithril_single_wire",
            "gtceu:mithril_single_cable",
            "gtceu:styrene_butadiene_rubber_foil",
            "gtceu:enderium_normal_fluid_pipe",
            "gtceu:hastelloyx_78",
            "gtceu:dalisenite",
            "gtceu:mutated_living_solder",
            "gtceu:lubricant",
            "gtceu:styrene_butadiene_rubber",
            "gtceu:circuits/uev",
            "uev",
            "gtlmodular:nich_computing_component",
            "gtlmodular:neural_matrix",
            4,
            "gtlmodular:integrated_control_core_uev",
            "gtlmodular:integrated_control_core_uhv"
        ),
        new TierSpec(
            11,
            "uiv",
            "UIV",
            "gtceu:infuscolium_ring",
            "gtceu:fine_adamantine_wire",
            "gtceu:neutronium_single_wire",
            "gtceu:neutronium_single_cable",
            "gtceu:styrene_butadiene_rubber_foil",
            "gtceu:fullerene_polymer_matrix_pulp_normal_fluid_pipe",
            "gtceu:infuscolium",
            "gtceu:echoite",
            "gtceu:super_mutated_living_solder",
            "gtceu:lubricant",
            "gtceu:styrene_butadiene_rubber",
            "gtceu:circuits/uiv",
            "uiv",
            "gtlmodular:nich_computing_component",
            "gtlmodular:obsidian_matrix",
            8,
            "gtlmodular:integrated_control_core_uiv",
            "gtlmodular:integrated_control_core_uev"
        ),
        new TierSpec(
            12,
            "uxv",
            "UXV",
            "gtceu:hastelloyk_243_ring",
            "gtceu:fine_naquadriatictaranium_wire",
            "gtceu:taranium_single_wire",
            "gtceu:taranium_single_cable",
            "gtceu:styrene_butadiene_rubber_foil",
            "gtceu:heavy_quark_degenerate_matter_normal_fluid_pipe",
            "gtceu:hastelloyk_243",
            "gtceu:legendarium",
            "gtceu:super_mutated_living_solder",
            "gtceu:lubricant",
            "gtceu:styrene_butadiene_rubber",
            "gtceu:circuits/uxv",
            "uxv",
            "gtlmodular:gwca_computing_component",
            "gtlmodular:obsidian_matrix",
            16,
            "gtlmodular:integrated_control_core_uxv",
            "gtlmodular:integrated_control_core_uiv"
        ),
        new TierSpec(
            13,
            "opv",
            "OpV",
            "gtceu:vibramantium_ring",
            "gtceu:fine_starmetal_wire",
            "gtceu:crystalmatrix_single_wire",
            "gtceu:crystalmatrix_single_cable",
            "gtceu:styrene_butadiene_rubber_foil",
            "gtceu:heavy_quark_degenerate_matter_large_fluid_pipe",
            "gtceu:vibramantium",
            "gtceu:draconiumawakened",
            "gtceu:super_mutated_living_solder",
            "gtceu:lubricant",
            "gtceu:styrene_butadiene_rubber",
            "gtceu:circuits/opv",
            "opv",
            "gtlmodular:gwca_computing_component",
            "gtlmodular:obsidian_matrix",
            32,
            "gtlmodular:integrated_control_core_opv",
            "gtlmodular:integrated_control_core_uxv"
        ),
    };

    private static final class TierSpec {

        final int tier;
        final String name;
        final String label;
        final String ring;
        final String fineWire;
        final String singleWire;
        final String singleCable;
        final String foil;
        final String pipe;
        final String fluid0;
        final String fluid3;
        final String fluid4;
        final String fluid5;
        final String fluid6;
        final String circuitTag;
        final String machinePrefix;
        final String computationComponent;
        final String computationUnit;
        final int fluidMul;
        final String outputId;
        final String researchStackId;

        TierSpec(
            int tier,
            String name,
            String label,
            String ring,
            String fineWire,
            String singleWire,
            String singleCable,
            String foil,
            String pipe,
            String fluid0,
            String fluid3,
            String fluid4,
            String fluid5,
            String fluid6,
            String circuitTag,
            String machinePrefix,
            String computationComponent,
            String computationUnit,
            int fluidMul,
            String outputId,
            String researchStackId
        ) {
            this.tier = tier;
            this.name = name;
            this.label = label;
            this.ring = ring;
            this.fineWire = fineWire;
            this.singleWire = singleWire;
            this.singleCable = singleCable;
            this.foil = foil;
            this.pipe = pipe;
            this.fluid0 = fluid0;
            this.fluid3 = fluid3;
            this.fluid4 = fluid4;
            this.fluid5 = fluid5;
            this.fluid6 = fluid6;
            this.circuitTag = circuitTag;
            this.machinePrefix = machinePrefix;
            this.computationComponent = computationComponent;
            this.computationUnit = computationUnit;
            this.fluidMul = fluidMul;
            this.outputId = outputId;
            this.researchStackId = researchStackId;
        }

        String fieldGenerator() {
            return "gtceu:" + machinePrefix + "_field_generator";
        }

        String sensor() {
            return "gtceu:" + machinePrefix + "_sensor";
        }

        String pump() {
            return "gtceu:" + machinePrefix + "_electric_pump";
        }
    }

    private static int installControlCores() {
        GTRecipeType componentAssembly = GTRegistries.RECIPE_TYPES.get(COMPONENT_ASSEMBLY_LINE_TYPE_ID);
        if (componentAssembly == null) {}

        int ok = 0;
        for (TierSpec spec : CONTROL_CORE_TIERS) {
            ok += installSafe(
                GTRecipeTypes.ASSEMBLY_LINE_RECIPES,
                () -> buildIntegratedControlCore(spec),
                "集控核心A-" + spec.label
            );
            if (componentAssembly != null) {
                ok += installSafe(
                    componentAssembly,
                    () -> buildIntegratedControlCoreBatch(spec),
                    "集控核心B-" + spec.label
                );
            }
        }
        if (componentAssembly != null) {
            ok += installSafe(
                componentAssembly,
                TentacleRecipes::buildMaxIntegratedControlCore,
                "集控核心MAX（B）"
            );
        }

        return ok;
    }

    private static GTRecipe buildIntegratedControlCore(TierSpec spec) {
        ItemStack output = stack(spec.outputId, 1);
        ItemStack researchStack = stack(spec.researchStackId, 1);
        ItemStack dataStack = stack(DATA_MODULE_ID, 1);
        if (output.isEmpty() || researchStack.isEmpty() || dataStack.isEmpty()) {

            return null;
        }
        String label = "集控核心" + spec.label + "（A）";
        List<ItemStack> items = inputStacks(
            label,
            new String[][] {
                { spec.ring, "16" },
                { spec.fieldGenerator(), "1" },
                { spec.sensor(), "1" },
                { spec.pump(), "1" },
                { spec.computationComponent, "2" },
                { spec.computationUnit, "1" },
                { spec.foil, "64" },
                { spec.fineWire, "64" },
                { spec.singleWire, "8" },
                { spec.pipe, "4" },
            }
        );
        if (items == null) {
            return null;
        }
        List<FluidStack> fluids = inputFluidStacks(
            label,
            new String[][] {
                { spec.fluid3, Integer.toString(2000 * spec.fluidMul) },
                { spec.fluid4, Integer.toString(4000 * spec.fluidMul) },
                { spec.fluid5, Integer.toString(1000 * spec.fluidMul) },
            }
        );
        if (fluids == null) {
            return null;
        }

        GTRecipeBuilder builder = GTRecipeTypes.ASSEMBLY_LINE_RECIPES.recipeBuilder(
            rl("integrated_control_core_" + spec.name)
        );
        for (ItemStack stack : items) {
            builder.inputItems(stack);
        }
        TagKey<Item> circuit = TagKey.create(Registries.ITEM, new ResourceLocation(spec.circuitTag));
        builder.inputItems(circuit, 2);
        builder.inputFluids(fluids.toArray(new FluidStack[0]));
        builder.outputItems(output);
        builder.EUt(GTValues.VA[spec.tier]).duration(1200);

        int cwut = (int) ((1 << (spec.tier - 3)) * 1.5);
        builder.stationResearch(
            b -> b.researchStack(researchStack)
                .dataStack(dataStack)
                .EUt(GTValues.VA[spec.tier - 1])
                .CWUt(cwut)
        );

        GTRecipe recipe = builder.buildRawRecipe();
        for (GTRecipeBuilder.ResearchRecipeEntry entry : builder.researchRecipeEntries()) {
            GTRecipeTypes.ASSEMBLY_LINE_RECIPES.addDataStickEntry(entry.researchId(), recipe);
            injectStationResearch(
                "集控核心" + spec.label,
                rl("integrated_control_core_" + spec.name + "_research_station"),
                entry
            );
        }

        return recipe;
    }

    private static GTRecipe buildIntegratedControlCoreBatch(TierSpec spec) {
        ItemStack output = stack(spec.outputId, 16);
        if (output.isEmpty()) {

            return null;
        }
        String label = "集控核心" + spec.label + "（B）";
        List<ItemStack> items = inputStacks(
            label,
            new String[][] {
                { spec.fieldGenerator(), "12" },
                { spec.sensor(), "12" },
                { spec.pump(), "12" },
                { spec.computationUnit, "12" },
                { spec.computationComponent, "24" },
                { spec.singleCable, "96" },
            }
        );
        if (items == null) {
            return null;
        }
        List<FluidStack> fluids = inputFluidStacks(
            label,
            new String[][] {
                { spec.fluid0, "96000" },
                { spec.fluid3, Integer.toString(24000 * spec.fluidMul) },
                { spec.fluid5, Integer.toString(12000 * spec.fluidMul) },
                { spec.fluid6, "24000" },
            }
        );
        if (fluids == null) {
            return null;
        }

        GTRecipeType componentAssembly = GTRegistries.RECIPE_TYPES.get(COMPONENT_ASSEMBLY_LINE_TYPE_ID);
        if (componentAssembly == null) {
            return null;
        }
        GTRecipeBuilder builder = componentAssembly.recipeBuilder(rl("integrated_control_core_" + spec.name));
        builder.circuitMeta(9);
        for (ItemStack stack : items) {
            builder.inputItems(stack);
        }
        TagKey<Item> circuit = TagKey.create(Registries.ITEM, new ResourceLocation(spec.circuitTag));
        builder.inputItems(circuit, 48);
        builder.inputFluids(fluids.toArray(new FluidStack[0]));
        builder.outputItems(output);
        builder.EUt(GTValues.VA[spec.tier]).duration(2400);
        builder.addData(CATIER_KEY, spec.tier);
        return builder.buildRawRecipe();
    }

    private static final String MAX_CORE_OUTPUT_ID = "gtlmodular:integrated_control_core_max";

    private static final String MAX_CORE_EMITTER_ID = "gtlcore:max_emitter";

    private static final String MAX_CORE_HEX_WIRE_ID = "gtceu:cosmicneutronium_hex_wire";

    private static final String MAX_CORE_CIRCUIT_TAG = "gtceu:circuits/max";

    private static final long MAX_CORE_EUT = 2_013_265_920L;
    private static final int MAX_CORE_DURATION = 12000;

    private static final int MAX_CORE_CASING_TIER = 14;

    private static GTRecipe buildMaxIntegratedControlCore() {
        final String label = "集控核心MAX（B）";
        ItemStack output = stack(MAX_CORE_OUTPUT_ID, 64);
        if (output.isEmpty()) {

            return null;
        }
        ItemStack emitter = stack(MAX_CORE_EMITTER_ID, 96);
        ItemStack hexWire = stack(MAX_CORE_HEX_WIRE_ID, 96);
        if (emitter.isEmpty() || hexWire.isEmpty()) {

            return null;
        }

        List<ItemStack> items = new ArrayList<>();
        List<FluidStack> fluids = new ArrayList<>();
        List<String> skipped = new ArrayList<>();
        items.add(emitter);
        items.add(hexWire);

        String star = addResolvedItem(
            items,
            skipped,
            "核星",
            192,
            "gtceu:nuclear_star",
            "gtlcore:nuclear_star",
            "kubejs:nuclear_star"
        );
        String fineWire = addResolvedItem(
            items,
            skipped,
            "宇宙细线（GTO wireFine Cosmic）",
            3072,
            "gtceu:fine_cosmic_wire",
            "gtceu:eternity_fine_wire"
        );
        addResolvedItem(items, skipped, "黑曜石矩阵", 96, "gtlmodular:obsidian_matrix");
        skipped.add("混沌无尽合金双板 plateDouble ChaosInfinityAlloy ×288（本包无该材料）");

        addResolvedFluid(
            fluids, skipped, "超突变活体焊锡", 1_769_472, "gtceu:super_mutated_living_solder"
        );
        skipped.add("时空连续体 SpacetimeContinuum ×3538944（本包无该流体）");
        addResolvedFluid(
            fluids,
            skipped,
            "黑矮星物质",
            110_592,
            "gtceu:black_dwarf_mtter",
            "gtceu:black_dwarf_matter"
        );
        addResolvedFluid(
            fluids,
            skipped,
            "白矮星物质",
            110_592,
            "gtceu:white_dwarf_mtter",
            "gtceu:white_dwarf_matter"
        );
        addResolvedFluid(fluids, skipped, "Shirabon", 110_592, "gtceu:shirabon");
        addResolvedFluid(fluids, skipped, "Infinity", 27_648, "gtceu:infinity");

        TagKey<Item> circuit = TagKey.create(Registries.ITEM, new ResourceLocation(MAX_CORE_CIRCUIT_TAG));
        if (Ingredient.of(circuit).getItems().length == 0) {}

        if (!skipped.isEmpty()) {}

        GTRecipeType componentAssembly = GTRegistries.RECIPE_TYPES.get(COMPONENT_ASSEMBLY_LINE_TYPE_ID);
        if (componentAssembly == null) {

            return null;
        }
        GTRecipeBuilder builder = componentAssembly.recipeBuilder(rl("integrated_control_core_max"));
        builder.circuitMeta(9);
        for (ItemStack stack : items) {
            builder.inputItems(stack);
        }
        builder.inputItems(circuit, 96);
        builder.inputFluids(fluids.toArray(new FluidStack[0]));
        builder.outputItems(output);
        builder.EUt(MAX_CORE_EUT).duration(MAX_CORE_DURATION);
        builder.addData(CATIER_KEY, MAX_CORE_CASING_TIER);

        return builder.buildRawRecipe();
    }

    private static int injectStationResearch(
        String label, ResourceLocation id, GTRecipeBuilder.ResearchRecipeEntry entry
    ) {
        try {
            ItemStack researchStack = entry.researchStack();
            ItemStack dataStack = entry.dataStack();
            if (researchStack.isEmpty() || dataStack.isEmpty()) {

                return 0;
            }
            CompoundTag research = new CompoundTag();
            research.putString("research_id", entry.researchId());
            research.putString(
                "research_type", GTRecipeTypes.ASSEMBLY_LINE_RECIPES.registryName.toString()
            );
            ItemStack encoded = dataStack.copy();
            encoded.setCount(1);
            encoded.getOrCreateTag().put("assembly_line_research", research);

            GTRecipeBuilder builder = GTRecipeTypes.RESEARCH_STATION_RECIPES
                .recipeBuilder(id)
                .inputItems(dataStack)
                .inputItems(researchStack.getItem())
                .outputItems(encoded)
                .EUt(entry.EUt())
                .CWUt(entry.CWUt())
                .totalCWU(entry.duration());
            int added = inject(GTRecipeTypes.RESEARCH_STATION_RECIPES, builder.buildRawRecipe());

            return added;
        } catch (Throwable t) {
            GTLModular.LOGGER.warn("[gtlmodular] {}：补研究站配方失败（研究门可能无法解开）：{}", label, t.toString());
            return 0;
        }
    }

    private static int inject(GTRecipeType type, GTRecipe recipe) {
        if (recipe == null || type == null) {
            return 0;
        }
        try {
            GTRecipeLookup lookup = type.getLookup();
            boolean added = lookup.addRecipe(recipe);
            if (!added) {}
            if (byTypeMap != null) {
                byTypeMap.computeIfAbsent(type, k -> new HashMap<>()).put(recipe.id, recipe);
            } else {

            }
            return added ? 1 : 0;
        } catch (Throwable t) {

            return 0;
        }
    }

    private static int installSafe(GTRecipeType type, Supplier<GTRecipe> factory, String label) {
        try {
            return inject(type, factory.get());
        } catch (Throwable t) {
            GTLModular.LOGGER.warn("[gtlmodular] 奈亚之触：构建 {} 配方失败（已忽略，不影响启动）：{}", label, t.toString());
            return 0;
        }
    }

    private static ResourceLocation rl(String path) {
        return new ResourceLocation(GTLModular.MOD_ID, path);
    }

    private static Item item(String id) {
        return ForgeRegistries.ITEMS.getValue(new ResourceLocation(id));
    }

    private static ItemStack stack(String id, int count) {
        Item item = item(id);
        return item == null ? ItemStack.EMPTY : new ItemStack(item, count);
    }

    private static FluidStack fluid(String id, int amount) {
        Fluid fluid = ForgeRegistries.FLUIDS.getValue(new ResourceLocation(id));
        return fluid == null ? null : FluidStack.create(fluid, amount);
    }

    private static List<ItemStack> inputStacks(String recipe, String[][] spec) {
        List<ItemStack> out = new ArrayList<>();
        for (String[] entry : spec) {
            ItemStack stack = stack(entry[0], Integer.parseInt(entry[1]));
            if (stack.isEmpty()) {

                return null;
            }
            out.add(stack);
        }
        return out;
    }

    private static List<FluidStack> inputFluidStacks(String recipe, String[][] spec) {
        List<FluidStack> out = new ArrayList<>();
        for (String[] entry : spec) {
            FluidStack stack = fluid(entry[0], Integer.parseInt(entry[1]));
            if (stack == null) {

                return null;
            }
            out.add(stack);
        }
        return out;
    }

    private static String addResolvedItem(
        List<ItemStack> items,
        List<String> skipped,
        String note,
        int count,
        String... candidates
    ) {
        for (String candidate : candidates) {
            ItemStack stack = stack(candidate, count);
            if (!stack.isEmpty()) {
                items.add(stack);
                return candidate;
            }
        }
        skipped.add(note + " ×" + count + "（" + String.join("/", candidates) + " 均未注册）");
        return null;
    }

    private static String addResolvedFluid(
        List<FluidStack> fluids,
        List<String> skipped,
        String note,
        int amount,
        String... candidates
    ) {
        for (String candidate : candidates) {
            FluidStack stack = fluid(candidate, amount);
            if (stack != null) {
                fluids.add(stack);
                return candidate;
            }
        }
        skipped.add(note + " ×" + amount + "（" + String.join("/", candidates) + " 均未注册）");
        return null;
    }

    @SuppressWarnings("unchecked")
    private static Map<RecipeType<?>, Map<ResourceLocation, Recipe<?>>> byType(
        RecipeManager manager
    ) {
        if (manager == null || byTypeFailed) {
            return null;
        }
        try {
            if (byTypeField == null) {
                for (String name : new String[] { "f_44007_", "recipes" }) {
                    try {
                        Field field = RecipeManager.class.getDeclaredField(name);
                        if (!Map.class.isAssignableFrom(field.getType())) {
                            continue;
                        }
                        field.setAccessible(true);
                        byTypeField = field;
                        break;
                    } catch (NoSuchFieldException ignored) {}
                }
                if (byTypeField == null) {
                    byTypeFailed = true;

                    return null;
                }
            }
            return (Map<RecipeType<?>, Map<ResourceLocation, Recipe<?>>>) byTypeField.get(manager);
        } catch (Throwable t) {
            byTypeFailed = true;

            return null;
        }
    }
}
