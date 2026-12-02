package com.gtlmodular.common.data.stellar;

import com.gregtechceu.gtceu.GTCEu;
import com.gregtechceu.gtceu.api.GTCEuAPI;
import com.gregtechceu.gtceu.api.data.chemical.material.Material;
import com.gregtechceu.gtceu.api.data.chemical.material.info.MaterialFlags;
import com.gregtechceu.gtceu.api.data.chemical.material.info.MaterialIconSet;
import com.gregtechceu.gtceu.common.data.GTMaterials;

public final class StellarForgeMaterials {

    private StellarForgeMaterials() {}

    /** 幂等闸门（与 addon 侧的 {@code materialsRegistered} 互相独立，双保险）。 */
    private static boolean registered;

    public static final String[] MATERIAL_IDS = {
        "babbitt_alloy",
        "depleted_uranium_alloy",
        "trinaquadalloy",
        "boron_carbide_ceramics",
        "magnesium_oxide_ceramic",
    };

    public static synchronized void register() {
        if (registered) {
            return;
        }
        registered = true;

        if (!skipIfPresent("babbitt_alloy")) {
            new Material.Builder(GTCEu.id("babbitt_alloy"))
                .color(0xA19CA4)
                .secondaryColor(lighten(0xA19CA4, 0.55F))
                .iconSet(MaterialIconSet.METALLIC)
                .dust()
                .ingot()
                .components(
                    GTMaterials.Tin,
                    5,
                    GTMaterials.Lead,
                    36,
                    GTMaterials.Antimony,
                    8,
                    GTMaterials.Astatine,
                    1
                )
                .blastTemp(737)
                .flags(
                    MaterialFlags.GENERATE_FRAME,
                    MaterialFlags.GENERATE_PLATE,
                    MaterialFlags.GENERATE_GEAR,
                    MaterialFlags.GENERATE_ROD
                )
                .buildAndRegister();
        }

        if (!skipIfPresent("depleted_uranium_alloy")) {
            new Material.Builder(GTCEu.id("depleted_uranium_alloy"))
                .color(0x444B42)
                .secondaryColor(lighten(0x444B42, 0.55F))
                .iconSet(MaterialIconSet.METALLIC)
                .dust()
                .ingot()
                .components(GTMaterials.Uranium238, 9, GTMaterials.Titanium, 1)
                .blastTemp(3450)
                .flags(
                    MaterialFlags.GENERATE_FRAME,
                    MaterialFlags.GENERATE_PLATE,
                    MaterialFlags.GENERATE_ROD
                )
                .buildAndRegister();
        }

        if (!skipIfPresent("trinaquadalloy")) {
            new Material.Builder(GTCEu.id("trinaquadalloy"))
                .color(0x281832)
                .secondaryColor(lighten(0x281832, 0.55F))
                .iconSet(MaterialIconSet.METALLIC)
                .dust()
                .ingot()
                .components(
                    GTMaterials.Trinium, 6, GTMaterials.Naquadah, 2, GTMaterials.Carbon, 1
                )
                .blastTemp(8747)
                .flags(
                    MaterialFlags.GENERATE_FRAME,
                    MaterialFlags.GENERATE_PLATE,
                    MaterialFlags.GENERATE_ROD
                )
                .buildAndRegister();
        }

        // dust.json_old）；模型按 BRIGHT→SHINY→METALLIC 的 parentIconset 链回退（javap 实测
        if (!skipIfPresent("boron_carbide_ceramics")) {
            new Material.Builder(GTCEu.id("boron_carbide_ceramics"))
                .color(0x2B2B31)
                .secondaryColor(lighten(0x2B2B31, 0.55F))
                .iconSet(MaterialIconSet.BRIGHT)
                .dust()
                .buildAndRegister();
        }

        if (!skipIfPresent("magnesium_oxide_ceramic")) {
            new Material.Builder(GTCEu.id("magnesium_oxide_ceramic"))
                .color(0xFFE198)
                .secondaryColor(lighten(0xFFE198, 0.55F))
                .iconSet(MaterialIconSet.BRIGHT)
                .dust()
                .buildAndRegister();
        }
    }

    private static boolean skipIfPresent(String id) {
        if (GTCEuAPI.materialManager == null) {
            return false;
        }
        if (GTCEuAPI.materialManager.getMaterial(id) != null) {

            return true;
        }
        return false;
    }

    private static int lighten(int rgb, float amount) {
        final float a = Math.max(0F, Math.min(1F, amount));
        final int r = (rgb >> 16) & 0xFF;
        final int g = (rgb >> 8) & 0xFF;
        final int b = rgb & 0xFF;
        final int nr = Math.round(r + (0xFF - r) * a);
        final int ng = Math.round(g + (0xFF - g) * a);
        final int nb = Math.round(b + (0xFF - b) * a);
        return (nr << 16) | (ng << 8) | nb;
    }
}
