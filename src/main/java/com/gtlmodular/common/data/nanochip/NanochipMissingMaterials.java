package com.gtlmodular.common.data.nanochip;

import com.gregtechceu.gtceu.GTCEu;
import com.gregtechceu.gtceu.api.data.chemical.material.Material;
import com.gregtechceu.gtceu.api.data.chemical.material.info.MaterialFlags;
import com.gregtechceu.gtceu.api.data.chemical.material.info.MaterialIconSet;

public final class NanochipMissingMaterials {

    private NanochipMissingMaterials() {}

    /** 本类是否已经跑过（幂等闸门；与 addon 的 {@code materialsRegistered} 互相独立，双保险）。 */
    private static boolean registered;

    public static final String[] IN_PACK_SUPERCONDUCTOR_TIERS = {
        "luv", "zpm", "uv", "uhv", "uev", "uiv", "umv"
    };

    public static final String[] IN_PACK_SUPERCONDUCTOR_WIRES = {
        "gtceu:indium_tin_barium_titanium_cuprate_single_wire",
        "gtceu:uranium_rhodium_dinaquadide_single_wire",
        "gtceu:enriched_naquadah_trinium_europium_duranide_single_wire",
        "gtceu:ruthenium_trinium_americium_neutronate_single_wire",
        // UEV V[10] / 32A —— gtlcore 字节码 + kubejs（realids 未收录）
        "gtceu:enderite_single_wire",
        // UIV V[11] / 32A —— gtlcore 字节码 + kubejs（realids 未收录）
        "gtceu:echoite_single_wire",
        // UMV→UXV V[12] / 64A —— 位置等价替代（gtlcore 字节码 + kubejs；realids 未收录）
        "gtceu:legendarium_single_wire",
    };

    public static String inPackSuperconductorWire(String tier) {
        for (int i = 0; i < IN_PACK_SUPERCONDUCTOR_TIERS.length; i++) {
            if (IN_PACK_SUPERCONDUCTOR_TIERS[i].equals(tier)) {
                return IN_PACK_SUPERCONDUCTOR_WIRES[i];
            }
        }
        return null;
    }

    public static final String[] RETAINED_MATERIALS = {
        "superconductor_uhv_base", "superconductor_uev_base"
    };

    public static synchronized void registerMissingMaterials() {
        if (registered) {
            return;
        }
        registered = true;

        newMaterial("chromatic_glass", 0x9397A1, MaterialIconSet.METALLIC)
            .flags(MaterialFlags.GENERATE_BOLT_SCREW, MaterialFlags.GENERATE_PLATE)
            .fluid()
            .plasma()
            .buildAndRegister();

        newMaterial("six_phased_copper", 0xFF7814, MaterialIconSet.SHINY)
            .blastTemp(14000)
            .flags(MaterialFlags.GENERATE_BOLT_SCREW)
            .buildAndRegister();

        newMaterial("universium", 0x263145, MaterialIconSet.SHINY)
            .flags(MaterialFlags.GENERATE_BOLT_SCREW)
            .buildAndRegister();

        // RADIOACTIVE 目录里只有 overlay 层（实测），plate 本体会走 GTCEu 图标集父链回退到 DULL
        // —— 与既有 4 味材料靠同一机制拿 frame 贴图同源；这条回退<b>没有实测验证</b>（见交付说明）。
        newMaterial("hexanite", 0x3FB094, MaterialIconSet.RADIOACTIVE)
            .flags(MaterialFlags.GENERATE_PLATE)
            .buildAndRegister();

        new Material.Builder(GTCEu.id("super_coolant"))
            .color(0x4FC3F7)
            .secondaryColor(lighten(0x4FC3F7, 0.55F))
            .iconSet(MaterialIconSet.FLUID)
            .fluid()
            .buildAndRegister();

        // 取证：GTCEu 1.4.4 的 Xenon 材料只有 `.gas()`（ElementMaterials 字节码偏移 7612）⇒ 没有等离子体形态；
        new Material.Builder(GTCEu.id("xenon_plasma"))
            .color(0x9FE7E7)
            .secondaryColor(lighten(0x9FE7E7, 0.55F))
            .iconSet(MaterialIconSet.FLUID)
            .fluid()
            .buildAndRegister();

        new Material.Builder(GTCEu.id("sulfur_plasma"))
            .color(0xF2E36B)
            .secondaryColor(lighten(0xF2E36B, 0.55F))
            .iconSet(MaterialIconSet.FLUID)
            .fluid()
            .buildAndRegister();

        // ⇒ 所以必须由本模组注册这一味**纯流体材料**。
        new Material.Builder(GTCEu.id("dimensionally_offset_superfluid"))
            .color(0x8E24AA)
            .secondaryColor(lighten(0x8E24AA, 0.55F))
            .iconSet(MaterialIconSet.FLUID)
            .fluid()
            .buildAndRegister();
    }

    private static Material.Builder newMaterial(String id, int color, MaterialIconSet iconSet) {
        return new Material.Builder(GTCEu.id(id))
            .color(color)
            .secondaryColor(lighten(color, 0.55F))
            .iconSet(iconSet)
            .dust();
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

    public static final String[] NEW_PLAIN_MATERIALS = {
        "chromatic_glass", "six_phased_copper", "universium", "hexanite"
    };
}
