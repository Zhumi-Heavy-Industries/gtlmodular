package com.gtlmodular.common.data.hpfc;

import com.gregtechceu.gtceu.GTCEu;
import com.gregtechceu.gtceu.api.GTCEuAPI;
import com.gregtechceu.gtceu.api.data.chemical.material.Material;
import com.gregtechceu.gtceu.api.data.chemical.material.info.MaterialFlags;
import com.gregtechceu.gtceu.api.data.chemical.material.info.MaterialIconSet;
import com.gregtechceu.gtceu.api.fluids.FluidBuilder;

public final class HpfcMaterials {

    private HpfcMaterials() {}

    private static boolean registered;

    public static final String[] MATERIAL_IDS = {
        "abs",
        "polystyrene",
        "strontium_sulfate",
        "cobalt_oxide_ceramic",
        "strontium_carbonate_ceramic",
    };

    public static synchronized void register() {
        if (registered) {
            return;
        }
        registered = true;

        if (!skipIfPresent("abs")) {
            new Material.Builder(GTCEu.id("abs"))
                .polymer()
                .dust()
                .ingot()
                .fluid()
                .color(0xE8E7E5)
                .secondaryColor(lighten(0xE8E7E5, 0.55F))
                .iconSet(MaterialIconSet.DULL)
                .flags(
                    MaterialFlags.GENERATE_PLATE,
                    MaterialFlags.FORCE_GENERATE_BLOCK,
                    MaterialFlags.DISABLE_DECOMPOSITION
                )
                .buildAndRegister()
                .setFormula("(C8H8·C4H6·C3H3N)n", false);
        }

        if (!skipIfPresent("polystyrene")) {
            new Material.Builder(GTCEu.id("polystyrene"))
                .polymer(1)
                .dust()
                .ingot()
                .liquid(new FluidBuilder().temperature(240))
                .color(0xC6C6C6)
                .secondaryColor(lighten(0xC6C6C6, 0.55F))
                .iconSet(MaterialIconSet.DULL)
                .flags(
                    MaterialFlags.GENERATE_FOIL,
                    MaterialFlags.GENERATE_PLATE,
                    MaterialFlags.FORCE_GENERATE_BLOCK
                )
                .buildAndRegister()
                .setFormula("(C8H8)n", false);
        }

        if (!skipIfPresent("strontium_sulfate")) {
            new Material.Builder(GTCEu.id("strontium_sulfate"))
                .dust()
                .color(0x6A67F1)
                .iconSet(MaterialIconSet.DULL)
                .buildAndRegister()
                .setFormula("SrSO4", false);
        }

        if (!skipIfPresent("cobalt_oxide_ceramic")) {
            new Material.Builder(GTCEu.id("cobalt_oxide_ceramic"))
                .dust()
                .color(0x222534)
                .iconSet(MaterialIconSet.BRIGHT)
                .buildAndRegister()
                .setFormula("CoO", false);
        }

        if (!skipIfPresent("strontium_carbonate_ceramic")) {
            new Material.Builder(GTCEu.id("strontium_carbonate_ceramic"))
                .dust()
                .color(0xC5C5C5)
                .iconSet(MaterialIconSet.BRIGHT)
                .buildAndRegister()
                .setFormula("SrCO3", false);
        }
    }

    private static boolean skipIfPresent(String name) {
        if (GTCEuAPI.materialManager == null) {
            return false;
        }
        Material existing = GTCEuAPI.materialManager.getMaterial(name);
        if (existing != null) {

            return true;
        }
        return false;
    }

    private static int lighten(int rgb, float factor) {
        int r = (int) (((rgb >> 16) & 0xFF) * factor);
        int g = (int) (((rgb >> 8) & 0xFF) * factor);
        int b = (int) ((rgb & 0xFF) * factor);
        return (r << 16) | (g << 8) | b;
    }
}
