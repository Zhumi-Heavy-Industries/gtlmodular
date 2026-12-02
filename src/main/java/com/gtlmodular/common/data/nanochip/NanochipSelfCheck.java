package com.gtlmodular.common.data.nanochip;

import com.gregtechceu.gtceu.api.GTCEuAPI;
import com.gregtechceu.gtceu.api.capability.recipe.ItemRecipeCapability;
import com.gregtechceu.gtceu.api.data.chemical.material.Material;
import com.gregtechceu.gtceu.api.data.chemical.material.properties.PropertyKey;
import com.gregtechceu.gtceu.api.machine.MachineDefinition;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.GTRecipeType;
import com.gregtechceu.gtceu.api.recipe.content.Content;
import com.gregtechceu.gtceu.api.registry.GTRegistries;
import com.gregtechceu.gtceu.common.data.GTRecipeTypes;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraftforge.registries.ForgeRegistries;

import com.gtlmodular.GTLModular;
import com.gtlmodular.common.config.GTLModularConfig;
import com.gtlmodular.common.machine.nanochip.NanochipAssemblyComplexMachine;
import com.gtlmodular.common.machine.nanochip.NanochipCalibration;
import com.gtlmodular.common.machine.nanochip.NanochipModuleKind;
import com.gtlmodular.common.machine.nanochip.NanochipSplitterRules;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class NanochipSelfCheck {

    private NanochipSelfCheck() {}

    private static final String[] CASING_IDS = {
        "nanochip_mesh_interface_casing",
        "nanochip_reinforcement_casing",
        "nanochip_computational_matrix_casing",
        "nanochip_firewall_projection_casing",
        "gtladditions:nanochip_complex_glass",
    };

    private static final String[] UPKEEP_FLUIDS = {
        "gtceu:grade_1_purified_water", "gtceu:super_coolant", "gtceu:raw_growth_medium",
    };

    public static List<String> collect(MinecraftServer server) {
        List<String> out = new ArrayList<>();
        try {
            blockChecks(out);
            machineChecks(out);
            recipeChecks(out, server);
            materialFormChecks(out);
            autoChainChecks(out, server);
            fluidChecks(out);
            configChecks(out);
        } catch (Throwable t) {
            out.add("✗ 自检过程本身出错: " + t);
            GTLModular.LOGGER.warn("[gtlmodular] NAC 自检失败", t);
        }
        return out;
    }

    private static void blockChecks(List<String> out) {
        int ok = 0;
        for (String id : CASING_IDS) {
            ResourceLocation rl = id.contains(":") ? new ResourceLocation(id) :
                new ResourceLocation(GTLModular.MOD_ID, id);
            boolean block = ForgeRegistries.BLOCKS.containsKey(rl);
            boolean item = ForgeRegistries.ITEMS.containsKey(rl);
            if (block && item) {
                ok++;
            } else {
                out.add("✗ 方块 " + rl + " block=" + block + " item=" + item);
            }
        }
        out.add((ok == CASING_IDS.length ? "✓" : "✗") + " 结构方块注册: " + ok + "/" + CASING_IDS.length);
    }

    private static void machineChecks(List<String> out) {
        int ok = 0;
        int total = 0;
        total++;
        if (hasMachine("nanochip_assembly_complex")) {
            ok++;
        } else {
            out.add("✗ 机器未注册: gtlmodular:nanochip_assembly_complex");
        }
        for (NanochipModuleKind kind : NanochipModuleKind.values()) {
            total++;
            if (hasMachine(kind.machineId())) {
                ok++;
            } else {
                out.add("✗ 模块未注册: gtlmodular:" + kind.machineId() + "（" + kind.nameZh() + "）");
            }
        }
        total += 2;
        if (hasMachine("nanochip_vacuum_input_hatch")) {
            ok++;
        } else {
            out.add("✗ 仓室未注册: gtlmodular:nanochip_vacuum_input_hatch");
        }
        if (hasMachine("nanochip_vacuum_output_hatch")) {
            ok++;
        } else {
            out.add("✗ 仓室未注册: gtlmodular:nanochip_vacuum_output_hatch");
        }
        out.add(
            (ok == total ? "✓" : "✗") + " 机器注册: " + ok + "/" + total + "（NAC + " + NanochipModuleKind.values().length +
                " 模块 + 2 仓室）"
        );
    }

    private static boolean hasMachine(String path) {
        ResourceLocation rl = new ResourceLocation(GTLModular.MOD_ID, path);
        MachineDefinition def = GTRegistries.MACHINES.get(rl);
        return def != null;
    }

    private static final String[] EXPECTED_RECIPES = {
        "coolant/dimensionally_offset_superfluid",
        "coolant/super_coolant",
        "degenerate_rhenium_frame_crafting",
        "enriched_holmium_frame_crafting",
        "enriched_holmium_mix",
        "ev_me_pattern_assembly",
        "hv_me_pattern_assembly",
        "iv_me_pattern_assembly",
        "kevlar_frame_crafting",
        "luv_me_pattern_assembly",
        "missing_acquisition/casing_black_dwarf_mtter",
        "missing_acquisition/casing_creon",
        "missing_acquisition/casing_eternity",
        "missing_acquisition/casing_superconductor_uev_base",
        "missing_acquisition/living_crystal_chip",
        "missing_acquisition/pic_chip_atto",
        "missing_acquisition/pic_chip_planck",
        "missing_acquisition/pic_chip_quantum",
        "missing_acquisition/pic_chip_yocto",
        "missing_acquisition/pic_chip_zepto",
        "missing_acquisition/pic_wafer_atto",
        "missing_acquisition/pic_wafer_planck",
        "missing_acquisition/pic_wafer_quantum",
        "missing_acquisition/pic_wafer_yocto",
        "missing_acquisition/pic_wafer_zepto",
        "molten_blast_module",
        "molten_module_host",
        "molten_space_ore_module",
        "molten_stripper_module",
        "mv_me_pattern_assembly",
        "nanochip/assembly_complex/001_cc_crystal_processor",
        "nanochip/assembly_complex/006_cc_wetware_processor",
        "nanochip/assembly_complex/011_cc_bioware_processor",
        "nanochip/assembly_complex/015_cc_optical_processor",
        "nanochip/assembly_complex/019_cc_exotic_processor",
        "nanochip/assembly_complex/023_cc_cosmic_processor",
        "nanochip/assembly_complex/027_cc_supracausal_processor",
        "nanochip/assembly_matrix/002_cc_crystal_processor",
        "nanochip/assembly_matrix/003_cc_crystal_assembly",
        "nanochip/assembly_matrix/004_cc_crystal_computer",
        "nanochip/assembly_matrix/005_cc_crystal_mainframe",
        "nanochip/assembly_matrix/007_cc_wetware_processor",
        "nanochip/assembly_matrix/008_cc_wetware_assembly",
        "nanochip/assembly_matrix/009_cc_wetware_computer",
        "nanochip/assembly_matrix/010_cc_wetware_mainframe",
        "nanochip/assembly_matrix/012_cc_bioware_assembly",
        "nanochip/assembly_matrix/013_cc_bioware_computer",
        "nanochip/assembly_matrix/014_cc_bioware_mainframe",
        "nanochip/assembly_matrix/016_cc_optical_assembly",
        "nanochip/assembly_matrix/017_cc_optical_computer",
        "nanochip/assembly_matrix/018_cc_optical_mainframe",
        "nanochip/assembly_matrix/020_cc_exotic_assembly",
        "nanochip/assembly_matrix/021_cc_exotic_computer",
        "nanochip/assembly_matrix/022_cc_exotic_mainframe",
        "nanochip/assembly_matrix/024_cc_cosmic_assembly",
        "nanochip/assembly_matrix/025_cc_cosmic_computer",
        "nanochip/assembly_matrix/026_cc_cosmic_mainframe",
        "nanochip/assembly_matrix/028_cc_supracausal_assembly",
        "nanochip/assembly_matrix/029_cc_supracausal_computer",
        "nanochip/assembly_matrix/030_cc_supracausal_mainframe",
        "nanochip/biological_coordinator/001_cc_processed_neuro_processing_unit",
        "nanochip/biological_coordinator/003_cc_processed_bio_processing_unit",
        "nanochip/biological_coordinator/005_cc_processed_unstable_star",
        "nanochip/biological_coordinator/006_cc_processed_gravi_star",
        "nanochip/biological_coordinator/007_cc_processed_cosmic_processing_unit_core",
        "nanochip/biological_coordinator/008_cc_processed_nuclear_star",
        "nanochip/biological_coordinator/010_cc_processed_draconic_core",
        "nanochip/biological_coordinator/011_cc_processed_data_stick",
        "nanochip/biological_coordinator/013_cc_processed_wyvern_core",
        "nanochip/biological_coordinator/014_cc_processed_data_orb",
        "nanochip/biological_coordinator/015_cc_processed_proto_matter",
        "nanochip/biological_coordinator/017_cc_processed_microwormhole_generator",
        "nanochip/biological_coordinator/018_cc_processed_manifold_oscillatory_power_cell",
        "nanochip/biological_coordinator/019_cc_processed_awakened_core",
        "nanochip/biological_coordinator/020_cc_processed_recursively_folded_negative_space",
        "nanochip/biological_coordinator/021_cc_processed_contained_exotic_matter",
        "nanochip/biological_coordinator/022_cc_processed_data_module",
        "nanochip/biological_coordinator/023_cc_processed_eigenfolded_kerr_manifold",
        "nanochip/biological_coordinator/024_cc_processed_cosmic_fabric",
        "nanochip/biological_coordinator/025_cc_processed_ultrashort_pulse_laser",
        "nanochip/biological_coordinator/026_cc_processed_ctc_computational_unit",
        "nanochip/board_processor/001_cc_processed_board_multifiberglass_elite",
        "nanochip/board_processor/003_cc_processed_board_wetware_lifesupport",
        "nanochip/board_processor/005_cc_processed_board_bio_mutated",
        "nanochip/board_processor/007_cc_processed_board_optical",
        "nanochip/board_processor/008_cc_processed_exotic_printed_circuit_board",
        "nanochip/board_processor/009_cc_processed_cosmic_printed_circuit_board",
        "nanochip/board_processor/010_cc_processed_supracausal_printed_circuit_board",
        "nanochip/conversion/cc_adamantine_plate",
        "nanochip/conversion/cc_adamantium_frame",
        "nanochip/conversion/cc_adv_smd_capacitor",
        "nanochip/conversion/cc_adv_smd_diode",
        "nanochip/conversion/cc_adv_smd_inductor",
        "nanochip/conversion/cc_adv_smd_resistor",
        "nanochip/conversion/cc_adv_smd_transistor",
        "nanochip/conversion/cc_awakened_core",
        "nanochip/conversion/cc_bio_processing_unit",
        "nanochip/conversion/cc_bioware_assembly",
        "nanochip/conversion/cc_bioware_computer",
        "nanochip/conversion/cc_bioware_mainframe",
        "nanochip/conversion/cc_bioware_processor",
        "nanochip/conversion/cc_black_titanium_plate",
        "nanochip/conversion/cc_board_bio_mutated",
        "nanochip/conversion/cc_board_multifiberglass_elite",
        "nanochip/conversion/cc_board_optical",
        "nanochip/conversion/cc_board_wetware_lifesupport",
        "nanochip/conversion/cc_bolt_chromatic_glass",
        "nanochip/conversion/cc_bolt_cosmic_neutronium",
        "nanochip/conversion/cc_bolt_enriched_holmium",
        "nanochip/conversion/cc_bolt_transcendent_metal",
        "nanochip/conversion/cc_bolt_umv_superconductor",
        "nanochip/conversion/cc_bolt_white_dwarf_matter",
        "nanochip/conversion/cc_bolt_yttrium_barium_cuprate",
        "nanochip/conversion/cc_cable_optical_fiber",
        "nanochip/conversion/cc_chip_asoc",
        "nanochip/conversion/cc_chip_atto_pic",
        "nanochip/conversion/cc_chip_crystal_cpu",
        "nanochip/conversion/cc_chip_crystal_so_c",
        "nanochip/conversion/cc_chip_living_crystal",
        "nanochip/conversion/cc_chip_nand",
        "nanochip/conversion/cc_chip_nano_cpu",
        "nanochip/conversion/cc_chip_nor",
        "nanochip/conversion/cc_chip_optical_cpu",
        "nanochip/conversion/cc_chip_piko_pic",
        "nanochip/conversion/cc_chip_quantum_pic",
        "nanochip/conversion/cc_chip_ram",
        "nanochip/conversion/cc_chip_raw_advanced_crystal",
        "nanochip/conversion/cc_chip_yocto_pic",
        "nanochip/conversion/cc_chip_zepto_pic",
        "nanochip/conversion/cc_cinobite_plate",
        "nanochip/conversion/cc_contained_exotic_matter",
        "nanochip/conversion/cc_cosmic_assembly",
        "nanochip/conversion/cc_cosmic_computer",
        "nanochip/conversion/cc_cosmic_fabric",
        "nanochip/conversion/cc_cosmic_mainframe",
        "nanochip/conversion/cc_cosmic_printed_circuit_board",
        "nanochip/conversion/cc_cosmic_processing_core",
        "nanochip/conversion/cc_cosmic_processing_unit_core",
        "nanochip/conversion/cc_cosmic_processor",
        "nanochip/conversion/cc_cosmic_ram_chip",
        "nanochip/conversion/cc_cosmicneutronium_plate",
        "nanochip/conversion/cc_crystal_assembly",
        "nanochip/conversion/cc_crystal_computer",
        "nanochip/conversion/cc_crystal_mainframe",
        "nanochip/conversion/cc_crystal_processor",
        "nanochip/conversion/cc_crystalmatrix_plate",
        "nanochip/conversion/cc_ctc_computational_unit",
        "nanochip/conversion/cc_data_module",
        "nanochip/conversion/cc_data_orb",
        "nanochip/conversion/cc_data_stick",
        "nanochip/conversion/cc_double_naquadriatictaranium_plate",
        "nanochip/conversion/cc_double_technetium_plate",
        "nanochip/conversion/cc_double_trinium_titanium_plate",
        "nanochip/conversion/cc_draconic_core",
        "nanochip/conversion/cc_draconiumawakened_double_wire",
        "nanochip/conversion/cc_duranium_plate",
        "nanochip/conversion/cc_echoite_double_wire",
        "nanochip/conversion/cc_eigenfolded_kerr_manifold",
        "nanochip/conversion/cc_enderite_double_wire",
        "nanochip/conversion/cc_enriched_naquadah_trinium_europium_duranide_double_wire",
        "nanochip/conversion/cc_europium_plate",
        "nanochip/conversion/cc_exotic_assembly",
        "nanochip/conversion/cc_exotic_computer",
        "nanochip/conversion/cc_exotic_mainframe",
        "nanochip/conversion/cc_exotic_printed_circuit_board",
        "nanochip/conversion/cc_exotic_processing_core",
        "nanochip/conversion/cc_exotic_processor",
        "nanochip/conversion/cc_exotic_ram_chip",
        "nanochip/conversion/cc_fine_cinobite_wire",
        "nanochip/conversion/cc_fine_dubnium_wire",
        "nanochip/conversion/cc_fine_heavy_quark_degenerate_matter_wire",
        "nanochip/conversion/cc_fine_naquadah_wire",
        "nanochip/conversion/cc_fm_chip",
        "nanochip/conversion/cc_foil_eternity",
        "nanochip/conversion/cc_foil_polybenzimidazole",
        "nanochip/conversion/cc_foil_radox_polymer",
        "nanochip/conversion/cc_foil_shirabon",
        "nanochip/conversion/cc_foil_silicone_rubber",
        "nanochip/conversion/cc_foil_styrene_rubber",
        "nanochip/conversion/cc_framebox_aluminium",
        "nanochip/conversion/cc_framebox_celestial_tungsten",
        "nanochip/conversion/cc_framebox_hypogen",
        "nanochip/conversion/cc_framebox_mag_matter",
        "nanochip/conversion/cc_framebox_tritanium",
        "nanochip/conversion/cc_fullerene_polymer_matrix_pulp_foil",
        "nanochip/conversion/cc_gravi_star",
        "nanochip/conversion/cc_highly_advanced_soc",
        "nanochip/conversion/cc_highurabilityompoundteel_plate",
        "nanochip/conversion/cc_hpic_chip",
        "nanochip/conversion/cc_hsse_frame",
        "nanochip/conversion/cc_infuscolium_plate",
        "nanochip/conversion/cc_legendarium_double_wire",
        "nanochip/conversion/cc_living_bio_chip",
        "nanochip/conversion/cc_manifold_oscillatory_power_cell",
        "nanochip/conversion/cc_microwormhole_generator",
        "nanochip/conversion/cc_mithril_plate",
        "nanochip/conversion/cc_naquadah_bolt",
        "nanochip/conversion/cc_neuro_processing_unit",
        "nanochip/conversion/cc_neutronium_plate",
        "nanochip/conversion/cc_niobium_titanium_single_wire",
        "nanochip/conversion/cc_nm_chip",
        "nanochip/conversion/cc_nuclear_star",
        "nanochip/conversion/cc_optical_assembly",
        "nanochip/conversion/cc_optical_computer",
        "nanochip/conversion/cc_optical_mainframe",
        "nanochip/conversion/cc_optical_processor",
        "nanochip/conversion/cc_optical_ram",
        "nanochip/conversion/cc_optical_smd_capacitor",
        "nanochip/conversion/cc_optical_smd_diode",
        "nanochip/conversion/cc_optical_smd_inductor",
        "nanochip/conversion/cc_optical_smd_resistor",
        "nanochip/conversion/cc_optical_smd_transistor",
        "nanochip/conversion/cc_optical_soc",
        "nanochip/conversion/cc_plate_hexanite",
        "nanochip/conversion/cc_plate_metastable_oganesson",
        "nanochip/conversion/cc_plate_rhugnor",
        "nanochip/conversion/cc_polyetheretherketone_foil",
        "nanochip/conversion/cc_proto_matter",
        "nanochip/conversion/cc_qbit_cpu_chip",
        "nanochip/conversion/cc_quantanium_frame",
        "nanochip/conversion/cc_quantumchromodynamically_confined_matter_plate",
        "nanochip/conversion/cc_radox_plate",
        "nanochip/conversion/cc_recursively_folded_negative_space",
        "nanochip/conversion/cc_ruthenium_trinium_americium_neutronate_double_wire",
        "nanochip/conversion/cc_seaborgium_plate",
        "nanochip/conversion/cc_smd_capacitor_bioware",
        "nanochip/conversion/cc_smd_capacitor_cosmic",
        "nanochip/conversion/cc_smd_capacitor_exotic",
        "nanochip/conversion/cc_smd_capacitor_supracausal",
        "nanochip/conversion/cc_smd_diode_bioware",
        "nanochip/conversion/cc_smd_diode_cosmic",
        "nanochip/conversion/cc_smd_diode_exotic",
        "nanochip/conversion/cc_smd_diode_supracausal",
        "nanochip/conversion/cc_smd_inductor_bioware",
        "nanochip/conversion/cc_smd_inductor_cosmic",
        "nanochip/conversion/cc_smd_inductor_exotic",
        "nanochip/conversion/cc_smd_inductor_supracausal",
        "nanochip/conversion/cc_smd_resistor_bioware",
        "nanochip/conversion/cc_smd_resistor_cosmic",
        "nanochip/conversion/cc_smd_resistor_exotic",
        "nanochip/conversion/cc_smd_resistor_supracausal",
        "nanochip/conversion/cc_smd_transistor_bioware",
        "nanochip/conversion/cc_smd_transistor_cosmic",
        "nanochip/conversion/cc_smd_transistor_exotic",
        "nanochip/conversion/cc_smd_transistor_supracausal",
        "nanochip/conversion/cc_starmetal_plate",
        "nanochip/conversion/cc_superconductor_lu_v",
        "nanochip/conversion/cc_superconductor_uev",
        "nanochip/conversion/cc_superconductor_uhv",
        "nanochip/conversion/cc_superconductor_uiv",
        "nanochip/conversion/cc_superconductor_umv",
        "nanochip/conversion/cc_superconductor_uv",
        "nanochip/conversion/cc_superconductor_zpm",
        "nanochip/conversion/cc_supracausal_assembly",
        "nanochip/conversion/cc_supracausal_computer",
        "nanochip/conversion/cc_supracausal_mainframe",
        "nanochip/conversion/cc_supracausal_printed_circuit_board",
        "nanochip/conversion/cc_supracausal_processing_core",
        "nanochip/conversion/cc_supracausal_processor",
        "nanochip/conversion/cc_supracausal_ram_chip",
        "nanochip/conversion/cc_thermal_superconductor",
        "nanochip/conversion/cc_titansteel_plate",
        "nanochip/conversion/cc_trinium_titanium_plate",
        "nanochip/conversion/cc_uhpic_chip",
        "nanochip/conversion/cc_ultrashort_pulse_laser",
        "nanochip/conversion/cc_unstable_star",
        "nanochip/conversion/cc_vibranium_frame",
        "nanochip/conversion/cc_wetware_assembly",
        "nanochip/conversion/cc_wetware_computer",
        "nanochip/conversion/cc_wetware_mainframe",
        "nanochip/conversion/cc_wetware_processor",
        "nanochip/conversion/cc_wire_hypogen",
        "nanochip/conversion/cc_wire_infinity",
        "nanochip/conversion/cc_wire_lumiium",
        "nanochip/conversion/cc_wire_mag_matter",
        "nanochip/conversion/cc_wire_niobium_titanium",
        "nanochip/conversion/cc_wire_proto_halkonite",
        "nanochip/conversion/cc_wire_yttrium_barium_cuprate",
        "nanochip/conversion/cc_wyvern_core",
        "nanochip/conversion/cc_zylon_foil",
        "nanochip/conversion_reverse/cc_adamantine_plate",
        "nanochip/conversion_reverse/cc_adamantium_frame",
        "nanochip/conversion_reverse/cc_adv_smd_capacitor",
        "nanochip/conversion_reverse/cc_adv_smd_diode",
        "nanochip/conversion_reverse/cc_adv_smd_inductor",
        "nanochip/conversion_reverse/cc_adv_smd_resistor",
        "nanochip/conversion_reverse/cc_adv_smd_transistor",
        "nanochip/conversion_reverse/cc_awakened_core",
        "nanochip/conversion_reverse/cc_bio_processing_unit",
        "nanochip/conversion_reverse/cc_bioware_assembly",
        "nanochip/conversion_reverse/cc_bioware_computer",
        "nanochip/conversion_reverse/cc_bioware_mainframe",
        "nanochip/conversion_reverse/cc_bioware_processor",
        "nanochip/conversion_reverse/cc_black_titanium_plate",
        "nanochip/conversion_reverse/cc_board_bio_mutated",
        "nanochip/conversion_reverse/cc_board_multifiberglass_elite",
        "nanochip/conversion_reverse/cc_board_optical",
        "nanochip/conversion_reverse/cc_board_wetware_lifesupport",
        "nanochip/conversion_reverse/cc_bolt_chromatic_glass",
        "nanochip/conversion_reverse/cc_bolt_cosmic_neutronium",
        "nanochip/conversion_reverse/cc_bolt_enriched_holmium",
        "nanochip/conversion_reverse/cc_bolt_transcendent_metal",
        "nanochip/conversion_reverse/cc_bolt_umv_superconductor",
        "nanochip/conversion_reverse/cc_bolt_white_dwarf_matter",
        "nanochip/conversion_reverse/cc_bolt_yttrium_barium_cuprate",
        "nanochip/conversion_reverse/cc_cable_optical_fiber",
        "nanochip/conversion_reverse/cc_chip_asoc",
        "nanochip/conversion_reverse/cc_chip_atto_pic",
        "nanochip/conversion_reverse/cc_chip_crystal_cpu",
        "nanochip/conversion_reverse/cc_chip_crystal_so_c",
        "nanochip/conversion_reverse/cc_chip_living_crystal",
        "nanochip/conversion_reverse/cc_chip_nand",
        "nanochip/conversion_reverse/cc_chip_nano_cpu",
        "nanochip/conversion_reverse/cc_chip_nor",
        "nanochip/conversion_reverse/cc_chip_optical_cpu",
        "nanochip/conversion_reverse/cc_chip_piko_pic",
        "nanochip/conversion_reverse/cc_chip_quantum_pic",
        "nanochip/conversion_reverse/cc_chip_ram",
        "nanochip/conversion_reverse/cc_chip_raw_advanced_crystal",
        "nanochip/conversion_reverse/cc_chip_yocto_pic",
        "nanochip/conversion_reverse/cc_chip_zepto_pic",
        "nanochip/conversion_reverse/cc_cinobite_plate",
        "nanochip/conversion_reverse/cc_contained_exotic_matter",
        "nanochip/conversion_reverse/cc_cosmic_assembly",
        "nanochip/conversion_reverse/cc_cosmic_computer",
        "nanochip/conversion_reverse/cc_cosmic_fabric",
        "nanochip/conversion_reverse/cc_cosmic_mainframe",
        "nanochip/conversion_reverse/cc_cosmic_printed_circuit_board",
        "nanochip/conversion_reverse/cc_cosmic_processing_core",
        "nanochip/conversion_reverse/cc_cosmic_processing_unit_core",
        "nanochip/conversion_reverse/cc_cosmic_processor",
        "nanochip/conversion_reverse/cc_cosmic_ram_chip",
        "nanochip/conversion_reverse/cc_cosmicneutronium_plate",
        "nanochip/conversion_reverse/cc_crystal_assembly",
        "nanochip/conversion_reverse/cc_crystal_computer",
        "nanochip/conversion_reverse/cc_crystal_mainframe",
        "nanochip/conversion_reverse/cc_crystal_processor",
        "nanochip/conversion_reverse/cc_crystalmatrix_plate",
        "nanochip/conversion_reverse/cc_ctc_computational_unit",
        "nanochip/conversion_reverse/cc_data_module",
        "nanochip/conversion_reverse/cc_data_orb",
        "nanochip/conversion_reverse/cc_data_stick",
        "nanochip/conversion_reverse/cc_double_naquadriatictaranium_plate",
        "nanochip/conversion_reverse/cc_double_technetium_plate",
        "nanochip/conversion_reverse/cc_double_trinium_titanium_plate",
        "nanochip/conversion_reverse/cc_draconic_core",
        "nanochip/conversion_reverse/cc_draconiumawakened_double_wire",
        "nanochip/conversion_reverse/cc_duranium_plate",
        "nanochip/conversion_reverse/cc_echoite_double_wire",
        "nanochip/conversion_reverse/cc_eigenfolded_kerr_manifold",
        "nanochip/conversion_reverse/cc_enderite_double_wire",
        "nanochip/conversion_reverse/cc_enriched_naquadah_trinium_europium_duranide_double_wire",
        "nanochip/conversion_reverse/cc_europium_plate",
        "nanochip/conversion_reverse/cc_exotic_assembly",
        "nanochip/conversion_reverse/cc_exotic_computer",
        "nanochip/conversion_reverse/cc_exotic_mainframe",
        "nanochip/conversion_reverse/cc_exotic_printed_circuit_board",
        "nanochip/conversion_reverse/cc_exotic_processing_core",
        "nanochip/conversion_reverse/cc_exotic_processor",
        "nanochip/conversion_reverse/cc_exotic_ram_chip",
        "nanochip/conversion_reverse/cc_fine_cinobite_wire",
        "nanochip/conversion_reverse/cc_fine_dubnium_wire",
        "nanochip/conversion_reverse/cc_fine_heavy_quark_degenerate_matter_wire",
        "nanochip/conversion_reverse/cc_fine_naquadah_wire",
        "nanochip/conversion_reverse/cc_fm_chip",
        "nanochip/conversion_reverse/cc_foil_eternity",
        "nanochip/conversion_reverse/cc_foil_polybenzimidazole",
        "nanochip/conversion_reverse/cc_foil_radox_polymer",
        "nanochip/conversion_reverse/cc_foil_shirabon",
        "nanochip/conversion_reverse/cc_foil_silicone_rubber",
        "nanochip/conversion_reverse/cc_foil_styrene_rubber",
        "nanochip/conversion_reverse/cc_framebox_aluminium",
        "nanochip/conversion_reverse/cc_framebox_celestial_tungsten",
        "nanochip/conversion_reverse/cc_framebox_hypogen",
        "nanochip/conversion_reverse/cc_framebox_mag_matter",
        "nanochip/conversion_reverse/cc_framebox_tritanium",
        "nanochip/conversion_reverse/cc_fullerene_polymer_matrix_pulp_foil",
        "nanochip/conversion_reverse/cc_gravi_star",
        "nanochip/conversion_reverse/cc_highly_advanced_soc",
        "nanochip/conversion_reverse/cc_highurabilityompoundteel_plate",
        "nanochip/conversion_reverse/cc_hpic_chip",
        "nanochip/conversion_reverse/cc_hsse_frame",
        "nanochip/conversion_reverse/cc_infuscolium_plate",
        "nanochip/conversion_reverse/cc_legendarium_double_wire",
        "nanochip/conversion_reverse/cc_living_bio_chip",
        "nanochip/conversion_reverse/cc_manifold_oscillatory_power_cell",
        "nanochip/conversion_reverse/cc_microwormhole_generator",
        "nanochip/conversion_reverse/cc_mithril_plate",
        "nanochip/conversion_reverse/cc_naquadah_bolt",
        "nanochip/conversion_reverse/cc_neuro_processing_unit",
        "nanochip/conversion_reverse/cc_neutronium_plate",
        "nanochip/conversion_reverse/cc_niobium_titanium_single_wire",
        "nanochip/conversion_reverse/cc_nm_chip",
        "nanochip/conversion_reverse/cc_nuclear_star",
        "nanochip/conversion_reverse/cc_optical_assembly",
        "nanochip/conversion_reverse/cc_optical_computer",
        "nanochip/conversion_reverse/cc_optical_mainframe",
        "nanochip/conversion_reverse/cc_optical_processor",
        "nanochip/conversion_reverse/cc_optical_ram",
        "nanochip/conversion_reverse/cc_optical_smd_capacitor",
        "nanochip/conversion_reverse/cc_optical_smd_diode",
        "nanochip/conversion_reverse/cc_optical_smd_inductor",
        "nanochip/conversion_reverse/cc_optical_smd_resistor",
        "nanochip/conversion_reverse/cc_optical_smd_transistor",
        "nanochip/conversion_reverse/cc_optical_soc",
        "nanochip/conversion_reverse/cc_plate_hexanite",
        "nanochip/conversion_reverse/cc_plate_metastable_oganesson",
        "nanochip/conversion_reverse/cc_plate_rhugnor",
        "nanochip/conversion_reverse/cc_polyetheretherketone_foil",
        "nanochip/conversion_reverse/cc_proto_matter",
        "nanochip/conversion_reverse/cc_qbit_cpu_chip",
        "nanochip/conversion_reverse/cc_quantanium_frame",
        "nanochip/conversion_reverse/cc_quantumchromodynamically_confined_matter_plate",
        "nanochip/conversion_reverse/cc_radox_plate",
        "nanochip/conversion_reverse/cc_recursively_folded_negative_space",
        "nanochip/conversion_reverse/cc_ruthenium_trinium_americium_neutronate_double_wire",
        "nanochip/conversion_reverse/cc_seaborgium_plate",
        "nanochip/conversion_reverse/cc_smd_capacitor_bioware",
        "nanochip/conversion_reverse/cc_smd_capacitor_cosmic",
        "nanochip/conversion_reverse/cc_smd_capacitor_exotic",
        "nanochip/conversion_reverse/cc_smd_capacitor_supracausal",
        "nanochip/conversion_reverse/cc_smd_diode_bioware",
        "nanochip/conversion_reverse/cc_smd_diode_cosmic",
        "nanochip/conversion_reverse/cc_smd_diode_exotic",
        "nanochip/conversion_reverse/cc_smd_diode_supracausal",
        "nanochip/conversion_reverse/cc_smd_inductor_bioware",
        "nanochip/conversion_reverse/cc_smd_inductor_cosmic",
        "nanochip/conversion_reverse/cc_smd_inductor_exotic",
        "nanochip/conversion_reverse/cc_smd_inductor_supracausal",
        "nanochip/conversion_reverse/cc_smd_resistor_bioware",
        "nanochip/conversion_reverse/cc_smd_resistor_cosmic",
        "nanochip/conversion_reverse/cc_smd_resistor_exotic",
        "nanochip/conversion_reverse/cc_smd_resistor_supracausal",
        "nanochip/conversion_reverse/cc_smd_transistor_bioware",
        "nanochip/conversion_reverse/cc_smd_transistor_cosmic",
        "nanochip/conversion_reverse/cc_smd_transistor_exotic",
        "nanochip/conversion_reverse/cc_smd_transistor_supracausal",
        "nanochip/conversion_reverse/cc_starmetal_plate",
        "nanochip/conversion_reverse/cc_superconductor_lu_v",
        "nanochip/conversion_reverse/cc_superconductor_uev",
        "nanochip/conversion_reverse/cc_superconductor_uhv",
        "nanochip/conversion_reverse/cc_superconductor_uiv",
        "nanochip/conversion_reverse/cc_superconductor_umv",
        "nanochip/conversion_reverse/cc_superconductor_uv",
        "nanochip/conversion_reverse/cc_superconductor_zpm",
        "nanochip/conversion_reverse/cc_supracausal_assembly",
        "nanochip/conversion_reverse/cc_supracausal_computer",
        "nanochip/conversion_reverse/cc_supracausal_mainframe",
        "nanochip/conversion_reverse/cc_supracausal_printed_circuit_board",
        "nanochip/conversion_reverse/cc_supracausal_processing_core",
        "nanochip/conversion_reverse/cc_supracausal_processor",
        "nanochip/conversion_reverse/cc_supracausal_ram_chip",
        "nanochip/conversion_reverse/cc_thermal_superconductor",
        "nanochip/conversion_reverse/cc_titansteel_plate",
        "nanochip/conversion_reverse/cc_trinium_titanium_plate",
        "nanochip/conversion_reverse/cc_uhpic_chip",
        "nanochip/conversion_reverse/cc_ultrashort_pulse_laser",
        "nanochip/conversion_reverse/cc_unstable_star",
        "nanochip/conversion_reverse/cc_vibranium_frame",
        "nanochip/conversion_reverse/cc_wetware_assembly",
        "nanochip/conversion_reverse/cc_wetware_computer",
        "nanochip/conversion_reverse/cc_wetware_mainframe",
        "nanochip/conversion_reverse/cc_wetware_processor",
        "nanochip/conversion_reverse/cc_wire_hypogen",
        "nanochip/conversion_reverse/cc_wire_infinity",
        "nanochip/conversion_reverse/cc_wire_lumiium",
        "nanochip/conversion_reverse/cc_wire_mag_matter",
        "nanochip/conversion_reverse/cc_wire_niobium_titanium",
        "nanochip/conversion_reverse/cc_wire_proto_halkonite",
        "nanochip/conversion_reverse/cc_wire_yttrium_barium_cuprate",
        "nanochip/conversion_reverse/cc_wyvern_core",
        "nanochip/conversion_reverse/cc_zylon_foil",
        "nanochip/cosmic_organizer/001_cc_processed_cosmic_processing_core",
        "nanochip/cosmic_organizer/002_cc_processed_cosmic_ram_chip",
        "nanochip/cutting_chamber/001_cc_processed_chip_nano_cpu",
        "nanochip/cutting_chamber/002_cc_processed_chip_ram",
        "nanochip/cutting_chamber/003_cc_processed_chip_nor",
        "nanochip/cutting_chamber/004_cc_processed_chip_nand",
        "nanochip/cutting_chamber/006_cc_processed_chip_piko_pic",
        "nanochip/cutting_chamber/013_cc_processed_bolt_yttrium_barium_cuprate",
        "nanochip/cutting_chamber/018_cc_processed_framebox_aluminium",
        "nanochip/cutting_chamber/019_cc_processed_framebox_aluminium",
        "nanochip/cutting_chamber/020_cc_processed_framebox_tritanium",
        "nanochip/cutting_chamber/021_cc_processed_framebox_tritanium",
        "nanochip/cutting_chamber/022_cc_processed_framebox_celestial_tungsten",
        "nanochip/cutting_chamber/023_cc_processed_framebox_celestial_tungsten",
        "nanochip/cutting_chamber/026_cc_processed_framebox_mag_matter",
        "nanochip/cutting_chamber/027_cc_processed_framebox_mag_matter",
        "nanochip/cutting_chamber/032_cc_processed_highly_advanced_soc",
        "nanochip/cutting_chamber/034_cc_processed_uhpic_chip",
        "nanochip/cutting_chamber/035_cc_processed_nm_chip",
        "nanochip/cutting_chamber/036_cc_processed_fm_chip",
        "nanochip/cutting_chamber/038_cc_processed_trinium_titanium_plate",
        "nanochip/cutting_chamber/039_cc_processed_qbit_cpu_chip",
        "nanochip/cutting_chamber/040_cc_processed_duranium_plate",
        "nanochip/cutting_chamber/041_cc_processed_neutronium_plate",
        "nanochip/cutting_chamber/042_cc_processed_mithril_plate",
        "nanochip/cutting_chamber/043_cc_processed_highurabilityompoundteel_plate",
        "nanochip/cutting_chamber/044_cc_processed_seaborgium_plate",
        "nanochip/cutting_chamber/045_cc_processed_quantanium_frame",
        "nanochip/cutting_chamber/046_cc_processed_titansteel_plate",
        "nanochip/cutting_chamber/047_cc_processed_infuscolium_plate",
        "nanochip/cutting_chamber/048_cc_processed_adamantine_plate",
        "nanochip/cutting_chamber/049_cc_processed_adamantium_frame",
        "nanochip/cutting_chamber/050_cc_processed_black_titanium_plate",
        "nanochip/cutting_chamber/051_cc_processed_double_technetium_plate",
        "nanochip/cutting_chamber/052_cc_processed_cinobite_plate",
        "nanochip/cutting_chamber/053_cc_processed_double_trinium_titanium_plate",
        "nanochip/cutting_chamber/054_cc_processed_vibranium_frame",
        "nanochip/cutting_chamber/055_cc_processed_double_naquadriatictaranium_plate",
        "nanochip/cutting_chamber/056_cc_processed_crystalmatrix_plate",
        "nanochip/cutting_chamber/057_cc_processed_optical_soc",
        "nanochip/cutting_chamber/058_cc_processed_starmetal_plate",
        "nanochip/cutting_chamber/059_cc_processed_cosmicneutronium_plate",
        "nanochip/cutting_chamber/060_cc_processed_radox_plate",
        "nanochip/cutting_chamber/061_cc_processed_quantumchromodynamically_confined_matter_plate",
        "nanochip/cutting_chamber/062_cc_processed_hsse_frame",
        "nanochip/cutting_chamber/063_cc_processed_hpic_chip",
        "nanochip/cutting_chamber/064_cc_processed_naquadah_bolt",
        "nanochip/cutting_chamber/065_cc_processed_europium_plate",
        // 只取快的那条派生；否则同一产物两条分支只差时长 ⇒ 机器选谁取决于加载顺序，快的会被压住）。
        "nanochip/cutting_chamber_superfluid/001_cc_processed_chip_nano_cpu",
        "nanochip/cutting_chamber_superfluid/002_cc_processed_chip_ram",
        "nanochip/cutting_chamber_superfluid/003_cc_processed_chip_nor",
        "nanochip/cutting_chamber_superfluid/004_cc_processed_chip_nand",
        "nanochip/cutting_chamber_superfluid/006_cc_processed_chip_piko_pic",
        "nanochip/cutting_chamber_superfluid/013_cc_processed_bolt_yttrium_barium_cuprate",
        "nanochip/cutting_chamber_superfluid/019_cc_processed_framebox_aluminium",
        "nanochip/cutting_chamber_superfluid/021_cc_processed_framebox_tritanium",
        "nanochip/cutting_chamber_superfluid/023_cc_processed_framebox_celestial_tungsten",
        "nanochip/cutting_chamber_superfluid/027_cc_processed_framebox_mag_matter",
        "nanochip/cutting_chamber_superfluid/032_cc_processed_highly_advanced_soc",
        "nanochip/cutting_chamber_superfluid/034_cc_processed_uhpic_chip",
        "nanochip/cutting_chamber_superfluid/035_cc_processed_nm_chip",
        "nanochip/cutting_chamber_superfluid/036_cc_processed_fm_chip",
        "nanochip/cutting_chamber_superfluid/038_cc_processed_trinium_titanium_plate",
        "nanochip/cutting_chamber_superfluid/039_cc_processed_qbit_cpu_chip",
        "nanochip/cutting_chamber_superfluid/040_cc_processed_duranium_plate",
        "nanochip/cutting_chamber_superfluid/041_cc_processed_neutronium_plate",
        "nanochip/cutting_chamber_superfluid/042_cc_processed_mithril_plate",
        "nanochip/cutting_chamber_superfluid/043_cc_processed_highurabilityompoundteel_plate",
        "nanochip/cutting_chamber_superfluid/044_cc_processed_seaborgium_plate",
        "nanochip/cutting_chamber_superfluid/045_cc_processed_quantanium_frame",
        "nanochip/cutting_chamber_superfluid/046_cc_processed_titansteel_plate",
        "nanochip/cutting_chamber_superfluid/047_cc_processed_infuscolium_plate",
        "nanochip/cutting_chamber_superfluid/048_cc_processed_adamantine_plate",
        "nanochip/cutting_chamber_superfluid/049_cc_processed_adamantium_frame",
        "nanochip/cutting_chamber_superfluid/050_cc_processed_black_titanium_plate",
        "nanochip/cutting_chamber_superfluid/051_cc_processed_double_technetium_plate",
        "nanochip/cutting_chamber_superfluid/052_cc_processed_cinobite_plate",
        "nanochip/cutting_chamber_superfluid/053_cc_processed_double_trinium_titanium_plate",
        "nanochip/cutting_chamber_superfluid/054_cc_processed_vibranium_frame",
        "nanochip/cutting_chamber_superfluid/055_cc_processed_double_naquadriatictaranium_plate",
        "nanochip/cutting_chamber_superfluid/056_cc_processed_crystalmatrix_plate",
        "nanochip/cutting_chamber_superfluid/057_cc_processed_optical_soc",
        "nanochip/cutting_chamber_superfluid/058_cc_processed_starmetal_plate",
        "nanochip/cutting_chamber_superfluid/059_cc_processed_cosmicneutronium_plate",
        "nanochip/cutting_chamber_superfluid/060_cc_processed_radox_plate",
        "nanochip/cutting_chamber_superfluid/061_cc_processed_quantumchromodynamically_confined_matter_plate",
        "nanochip/cutting_chamber_superfluid/062_cc_processed_hsse_frame",
        "nanochip/cutting_chamber_superfluid/063_cc_processed_hpic_chip",
        "nanochip/cutting_chamber_superfluid/064_cc_processed_naquadah_bolt",
        "nanochip/cutting_chamber_superfluid/065_cc_processed_europium_plate",
        "nanochip/encasement_wrapper/008_cc_processed_foil_polybenzimidazole",
        "nanochip/encasement_wrapper/009_cc_processed_foil_silicone_rubber",
        "nanochip/encasement_wrapper/010_cc_processed_foil_styrene_rubber",
        "nanochip/encasement_wrapper/011_cc_processed_foil_radox_polymer",
        "nanochip/encasement_wrapper/014_cc_processed_polyetheretherketone_foil",
        "nanochip/encasement_wrapper/015_cc_processed_fullerene_polymer_matrix_pulp_foil",
        "nanochip/encasement_wrapper/016_cc_processed_zylon_foil",
        "nanochip/etching_array/001_cc_processed_chip_crystal_cpu",
        "nanochip/etching_array/003_cc_processed_chip_crystal_so_c",
        "nanochip/exotic_organizer/001_cc_processed_exotic_processing_core",
        "nanochip/exotic_organizer/002_cc_processed_exotic_ram_chip",
        "nanochip/optical_organizer/001_cc_processed_chip_optical_cpu",
        "nanochip/optical_organizer/002_cc_processed_optical_ram",
        "nanochip/smd_processor/001_cc_processed_adv_smd_resistor",
        "nanochip/smd_processor/002_cc_processed_adv_smd_transistor",
        "nanochip/smd_processor/003_cc_processed_adv_smd_inductor",
        "nanochip/smd_processor/004_cc_processed_adv_smd_capacitor",
        "nanochip/smd_processor/005_cc_processed_adv_smd_diode",
        "nanochip/smd_processor/006_cc_processed_optical_smd_resistor",
        "nanochip/smd_processor/007_cc_processed_optical_smd_transistor",
        "nanochip/smd_processor/008_cc_processed_optical_smd_inductor",
        "nanochip/smd_processor/009_cc_processed_optical_smd_capacitor",
        "nanochip/smd_processor/010_cc_processed_optical_smd_diode",
        "nanochip/smd_processor/011_cc_processed_smd_capacitor_bioware",
        "nanochip/smd_processor/012_cc_processed_smd_transistor_bioware",
        "nanochip/smd_processor/013_cc_processed_smd_capacitor_exotic",
        "nanochip/smd_processor/014_cc_processed_smd_transistor_exotic",
        "nanochip/smd_processor/015_cc_processed_smd_capacitor_cosmic",
        "nanochip/smd_processor/016_cc_processed_smd_transistor_cosmic",
        "nanochip/smd_processor/017_cc_processed_smd_diode_bioware",
        "nanochip/smd_processor/018_cc_processed_smd_resistor_bioware",
        "nanochip/smd_processor/019_cc_processed_smd_inductor_bioware",
        "nanochip/smd_processor/020_cc_processed_smd_diode_exotic",
        "nanochip/smd_processor/021_cc_processed_smd_resistor_exotic",
        "nanochip/smd_processor/022_cc_processed_smd_inductor_exotic",
        "nanochip/smd_processor/023_cc_processed_smd_diode_cosmic",
        "nanochip/smd_processor/024_cc_processed_smd_resistor_cosmic",
        "nanochip/smd_processor/025_cc_processed_smd_inductor_cosmic",
        "nanochip/smd_processor/026_cc_processed_smd_capacitor_supracausal",
        "nanochip/smd_processor/027_cc_processed_smd_diode_supracausal",
        "nanochip/smd_processor/028_cc_processed_smd_resistor_supracausal",
        "nanochip/smd_processor/029_cc_processed_smd_transistor_supracausal",
        "nanochip/smd_processor/030_cc_processed_smd_inductor_supracausal",
        "nanochip/superconductor_splitter/005_cc_processed_superconductor_uev",
        "nanochip/superconductor_splitter/006_cc_processed_superconductor_uiv",
        "nanochip/superconductor_splitter/007_cc_processed_superconductor_umv",
        "nanochip/supracausal_organizer/001_cc_processed_supracausal_processing_core",
        "nanochip/supracausal_organizer/002_cc_processed_supracausal_ram_chip",
        "nanochip/wire_tracer/001_cc_processed_wire_niobium_titanium",
        "nanochip/wire_tracer/002_cc_processed_wire_yttrium_barium_cuprate",
        "nanochip/wire_tracer/010_cc_processed_fine_cinobite_wire",
        "nanochip/wire_tracer/011_cc_processed_fine_naquadah_wire",
        "nanochip/wire_tracer/012_cc_processed_fine_dubnium_wire",
        "nanochip/wire_tracer/013_cc_processed_ruthenium_trinium_americium_neutronate_double_wire",
        "nanochip/wire_tracer/014_cc_processed_enderite_double_wire",
        "nanochip/wire_tracer/015_cc_processed_echoite_double_wire",
        "nanochip/wire_tracer/016_cc_processed_legendarium_double_wire",
        "nanochip/wire_tracer/017_cc_processed_fine_heavy_quark_degenerate_matter_wire",
        "nanochip/wire_tracer/018_cc_processed_draconiumawakened_double_wire",
        "nanochip/wire_tracer/019_cc_processed_niobium_titanium_single_wire",
        "nanochip/wire_tracer/020_cc_processed_enriched_naquadah_trinium_europium_duranide_double_wire",
        "nanochip_assembly_complex",
        "nanochip_assembly_matrix",
        "nanochip_biological_coordinator",
        "nanochip_board_processor",
        "nanochip_complex_glass",
        "nanochip_computational_matrix_casing",
        "nanochip_computational_matrix_casing_eco",
        "nanochip_cosmic_organizer",
        "nanochip_cutting_chamber",
        "nanochip_encasement_wrapper",
        "nanochip_etching_array",
        "nanochip_exotic_organizer",
        "nanochip_firewall_projection_casing",
        "nanochip_firewall_projection_casing_eco",
        "nanochip_mesh_interface_casing",
        "nanochip_optical_organizer",
        "nanochip_reinforcement_casing",
        "nanochip_smd_processor",
        "nanochip_splitter",
        "nanochip_superconductor_splitter",
        "nanochip_supracausal_organizer",
        "nanochip_vacuum_input_hatch",
        "nanochip_vacuum_output_hatch",
        "nanochip_vacuum_pipe",
        "nanochip_wire_tracer",
        "naquadah_alloy_sheetmetal",
        "naquadria_reinforced_water_plant_casing",
        "non_photonic_matter_exclusion_glass",
        "octiron_frame_crafting",
        "radox_frame_crafting",
        "shielded_accelerator_casing",
        "super_me_pattern_assembly",
        "superconductor_uev_base_dust_mix",
        "superconductor_uev_base_frame_crafting",
        "superconductor_uev_base_sheetmetal",
        "superconductor_uhv_base_dust_mix",
        "superconductor_uhv_base_frame_crafting",
        "superconductor_uhv_base_vf",
        "uev_me_pattern_assembly",
        "uev_solenoid_superconductor_coil",
        "uhv_me_pattern_assembly",
        "uhv_solenoid_superconductor_coil",
        "uiv_me_pattern_assembly",
        "uv_me_pattern_assembly",
        "nanochip/conversion/cc_casing_black_dwarf_matter",
        "nanochip/conversion/cc_casing_creon",
        "nanochip/conversion/cc_casing_eternity",
        "nanochip/conversion/cc_casing_uev_superconductor",
        "nanochip/conversion/cc_chip_planck_pic",
        "nanochip/conversion/cc_screw_astral_titanium",
        "nanochip/conversion/cc_screw_six_phased_copper",
        "nanochip/conversion/cc_screw_universium",
        "nanochip/assembly_complex/001_cc_crystal_processor_super_solder",
        "nanochip/assembly_complex/006_cc_wetware_processor_super_solder",
        "nanochip/assembly_complex/011_cc_bioware_processor_super_solder",
        "nanochip/assembly_complex/015_cc_optical_processor_super_solder",
        "nanochip/assembly_complex/019_cc_exotic_processor_super_solder",
        "nanochip/assembly_complex/023_cc_cosmic_processor_super_solder",
        "nanochip/assembly_complex/027_cc_supracausal_processor_super_solder",
        "nanochip/assembly_matrix/002_cc_crystal_processor_super_solder",
        "nanochip/assembly_matrix/003_cc_crystal_assembly_super_solder",
        "nanochip/assembly_matrix/004_cc_crystal_computer_super_solder",
        "nanochip/assembly_matrix/005_cc_crystal_mainframe_super_solder",
        "nanochip/assembly_matrix/007_cc_wetware_processor_super_solder",
        "nanochip/assembly_matrix/008_cc_wetware_assembly_super_solder",
        "nanochip/assembly_matrix/009_cc_wetware_computer_super_solder",
        "nanochip/assembly_matrix/010_cc_wetware_mainframe_super_solder",
        "nanochip/assembly_matrix/012_cc_bioware_assembly_super_solder",
        "nanochip/assembly_matrix/013_cc_bioware_computer_super_solder",
        "nanochip/assembly_matrix/014_cc_bioware_mainframe_super_solder",
        "nanochip/assembly_matrix/016_cc_optical_assembly_super_solder",
        "nanochip/assembly_matrix/017_cc_optical_computer_super_solder",
        "nanochip/assembly_matrix/018_cc_optical_mainframe_super_solder",
        "nanochip/assembly_matrix/020_cc_exotic_assembly_super_solder",
        "nanochip/assembly_matrix/021_cc_exotic_computer_super_solder",
        "nanochip/assembly_matrix/022_cc_exotic_mainframe_super_solder",
        "nanochip/assembly_matrix/024_cc_cosmic_assembly_super_solder",
        "nanochip/assembly_matrix/025_cc_cosmic_computer_super_solder",
        "nanochip/assembly_matrix/026_cc_cosmic_mainframe_super_solder",
        "nanochip/assembly_matrix/028_cc_supracausal_assembly_super_solder",
        "nanochip/assembly_matrix/029_cc_supracausal_computer_super_solder",
        "nanochip/assembly_matrix/030_cc_supracausal_mainframe_super_solder",
        "zpm_me_pattern_assembly",
    };

    private static void recipeChecks(List<String> out, MinecraftServer server) {
        if (server == null) {
            out.add("- 配方检查跳过（没有服务器实例）");
            return;
        }
        var recipes = server.getRecipeManager().getRecipes();
        long ours = 0;
        long circuits = 0;
        Set<String> loaded = new HashSet<>();
        for (Recipe<?> recipe : recipes) {
            if (GTLModular.MOD_ID.equals(recipe.getId().getNamespace())) {
                ours++;
                loaded.add(recipe.getId().getPath());
            }
            if (recipe.getType() == GTRecipeTypes.CIRCUIT_ASSEMBLER_RECIPES) {
                circuits++;
            }
        }
        int expected = EXPECTED_RECIPES.length;
        out.add((ours == expected ? "✓" : "✗") + " 本模组配方加载: " + ours + " / " + expected);
        int missing = 0;
        for (String id : EXPECTED_RECIPES) {
            if (!loaded.contains(id)) {
                missing++;
                out.add("✗ 配方缺失: gtlmodular:" + id);
            }
        }
        out.add(
            (missing == 0 ? "✓" : "✗") + " 配方清单齐全: " + (expected - missing) + "/" + expected + "（逐条点名，不只是总数）"
        );
        final List<String> expectedList = Arrays.asList(EXPECTED_RECIPES);
        int extra = 0;
        for (String path : loaded) {
            if (!expectedList.contains(path)) {
                extra++;
                out.add("✗ 配方未登记进 EXPECTED_RECIPES（清单漏了它）: gtlmodular:" + path);
            }
        }
        out.add((extra == 0 ? "✓" : "✗") + " 配方清单无遗漏: 额外未登记 " + extra + " 条");
        out.add(
            (circuits > 0 ? "✓" : "✗") + " 电路组装机配方总数（GTCEu 原生表；★ 2026-10-14 起 NAC 不再借用它，" + "仅作上游表非空的哨兵）: " + circuits
        );
    }

    private static void materialFormChecks(List<String> out) {
        if (GTCEuAPI.materialManager == null) {
            out.add("- 材料形态检查跳过（GTCEu 材料管理器未就绪）");
            return;
        }
        checkMaterialForm(out, "enriched_holmium", 3000);
        checkMaterialForm(out, "superconductor_uhv_base", 10800);
        checkMaterialForm(out, "superconductor_uev_base", 11800);
    }

    private static void checkMaterialForm(List<String> out, String name, int expectedBlastTemp) {
        Material material = GTCEuAPI.materialManager.getMaterial(name);
        if (material == null) {
            out.add("✗ 材料未注册: gtceu:" + name);
            return;
        }
        boolean dust = material.hasProperty(PropertyKey.DUST);
        boolean ingot = material.hasProperty(PropertyKey.INGOT);
        int blastTemp = material.getBlastTemperature();
        boolean ok = dust && ingot && blastTemp == expectedBlastTemp;
        out.add(
            (ok ? "✓" : "✗") + " 材料形态 gtceu:" + name + " DUST=" + dust + " INGOT=" + ingot + " blastTemp=" + blastTemp +
                "（期望 " + expectedBlastTemp + "；EBF/VF 自动链的前提）"
        );
    }

    private static void autoChainChecks(List<String> out, MinecraftServer server) {
        if (server == null) {
            out.add("- EBF/VF 自动链检查跳过（没有服务器实例）");
            return;
        }
        final String[] neededItems = {
            "gtceu:enriched_holmium_dust",
            "gtceu:enriched_holmium_ingot",
            "gtceu:hot_enriched_holmium_ingot",
            "gtceu:superconductor_uhv_base_dust",
            "gtceu:superconductor_uhv_base_ingot",
            "gtceu:hot_superconductor_uhv_base_ingot",
            "gtceu:superconductor_uev_base_dust",
            "gtceu:superconductor_uev_base_ingot",
            "gtceu:hot_superconductor_uev_base_ingot",
        };
        for (String id : neededItems) {
            boolean present = ForgeRegistries.ITEMS.containsKey(new ResourceLocation(id));
            out.add((present ? "✓" : "✗") + " 形态物品已注册: " + id);
        }
        countAutoRecipes(
            out,
            server,
            "EBF(BLAST_RECIPES)",
            GTRecipeTypes.BLAST_RECIPES,
            "gtceu:hot_enriched_holmium_ingot",
            "gtceu:hot_superconductor_uhv_base_ingot",
            "gtceu:hot_superconductor_uev_base_ingot"
        );
        countAutoRecipes(
            out,
            server,
            "VF(VACUUM_RECIPES)",
            GTRecipeTypes.VACUUM_RECIPES,
            "gtceu:enriched_holmium_ingot",
            "gtceu:superconductor_uhv_base_ingot",
            "gtceu:superconductor_uev_base_ingot"
        );
    }

    private static void countAutoRecipes(
        List<String> out,
        MinecraftServer server,
        String label,
        GTRecipeType type,
        String... expectedOutputs
    ) {
        Set<String> found = new HashSet<>();
        int total = 0;
        for (Recipe<?> recipe : server.getRecipeManager().getRecipes()) {
            if (recipe.getType() != type) {
                continue;
            }
            total++;
            if (!(recipe instanceof GTRecipe gtRecipe)) {
                continue;
            }
            for (Content content : gtRecipe.getOutputContents(ItemRecipeCapability.CAP)) {
                String id = itemIdOf(content.getContent());
                if (id != null) {
                    found.add(id);
                }
            }
        }
        for (String id : expectedOutputs) {
            out.add(
                (found.contains(id) ? "✓" : "✗") + " " + label + " 自动配方产出: " + id + "（该表共 " + total + " 条配方，已扫到不同产出 " +
                    found.size() + " 种）"
            );
        }
    }

    private static String itemIdOf(Object content) {
        if (content instanceof ItemStack stack) {
            return stack.isEmpty() ? null : String.valueOf(ForgeRegistries.ITEMS.getKey(stack.getItem()));
        }
        if (content instanceof ItemStack[] stacks) {
            return firstItemId(stacks);
        }
        if (content instanceof Ingredient ingredient) {
            try {
                return firstItemId(ingredient.getItems());
            } catch (Throwable ignored) {
                return null;
            }
        }
        return null;
    }

    private static String firstItemId(ItemStack[] stacks) {
        for (ItemStack stack : stacks) {
            if (stack != null && !stack.isEmpty()) {
                return String.valueOf(ForgeRegistries.ITEMS.getKey(stack.getItem()));
            }
        }
        return null;
    }

    private static void fluidChecks(List<String> out) {
        for (String id : UPKEEP_FLUIDS) {
            ResourceLocation rl = new ResourceLocation(id);
            boolean present = ForgeRegistries.FLUIDS.containsKey(rl);
            out.add((present ? "✓" : "✗") + " 模块耗材流体存在: " + id);
        }
        int grades = 0;
        for (int i = 1; i <= 16; i++) {
            if (
                ForgeRegistries.FLUIDS.containsKey(
                    new ResourceLocation("gtceu", "grade_" + i + "_purified_water")
                )
            ) {
                grades++;
            }
        }
        out.add((grades == 16 ? "✓" : "✗") + " 净化水等级 1~16: " + grades + "/16（光学整理器按等级给加成）");
    }

    private static void configChecks(List<String> out) {
        out.add(
            "· NAC 配置: 直通档并行上限=" + GTLModularConfig.getNanochipDirectParallelCap() + " 每配方杂质=" +
                GTLModularConfig.getNanochipImpurityPerRecipe() + "%" + " 调试日志=" +
                GTLModularConfig.isNanochipDebugLogsEnabled()
        );
        out.add(
            "· 真空路由模式: " + NanochipAssemblyComplexMachine.routingModeText() +
                "（配置项 nanochipComplex.vacuumRequiresPipes=" + GTLModularConfig.isVacuumRequiresPipes() + "）"
        );
        String denominatorSpec;
        if (NanochipCalibration.useFullWindowDenominator()) {
            long tier1 = Math.round(
                NanochipCalibration.Family.CRYSTAL.threshold(1) * NanochipCalibration.HISTORY_SIZE
            );
            denominatorSpec = "固定 " + NanochipCalibration.HISTORY_SIZE + "（原版硬编码 · 照原版；第一档 20％ = " + tier1 + " 个对应电路）";
        } else {
            denominatorSpec = "已记录数（移植版早期行为，窗口没攒满时升档更快）";
        }
        out.add(
            "· 校准规格: 历史窗口=" + NanochipCalibration.HISTORY_SIZE + " 个电路（" + NanochipCalibration.BATCH_COUNT + " 批 × " +
                NanochipCalibration.BATCH_SIZE + "）" + " 判定分母=" + denominatorSpec
        );
        out.add(
            "· 超频/份数规格: 封顶 " + NanochipAssemblyComplexMachine.MAX_OVERCLOCKS + " 次 · 时长下限 全流程 " +
                NanochipAssemblyComplexMachine.FULL_MIN_DURATION_TICKS / 20 + "s / 直通 " +
                NanochipAssemblyComplexMachine.DIRECT_MIN_DURATION_TICKS / 20 + "s"
        );
        out.add(
            "· 分流器规则上限: " + NanochipSplitterRules.MAX_RULES + " 条，每次单规则搬运上限 " +
                NanochipSplitterRules.MAX_TRANSFER_PER_RULE
        );
        out.add(
            "· 结构尺寸: NAC " + NanochipComplexPattern.NAC_W + "×" + NanochipComplexPattern.NAC_H + "×" +
                NanochipComplexPattern.NAC_D + " / 模块 " + NanochipComplexPattern.MOD_W + "×" +
                NanochipComplexPattern.MOD_H + "×" + NanochipComplexPattern.MOD_D
        );
    }
}
