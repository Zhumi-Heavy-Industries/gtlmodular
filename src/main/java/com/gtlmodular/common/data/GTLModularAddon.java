package com.gtlmodular.common.data;

import com.gregtechceu.gtceu.GTCEu;
import com.gregtechceu.gtceu.api.GTCEuAPI;
import com.gregtechceu.gtceu.api.addon.GTAddon;
import com.gregtechceu.gtceu.api.addon.IGTAddon;
import com.gregtechceu.gtceu.api.data.chemical.material.Material;
import com.gregtechceu.gtceu.api.data.chemical.material.event.MaterialEvent;
import com.gregtechceu.gtceu.api.data.chemical.material.info.MaterialFlags;
import com.gregtechceu.gtceu.api.data.chemical.material.info.MaterialIconSet;
import com.gregtechceu.gtceu.api.data.chemical.material.properties.DustProperty;
import com.gregtechceu.gtceu.api.data.chemical.material.properties.PropertyKey;
import com.gregtechceu.gtceu.api.registry.registrate.GTRegistrate;

import net.minecraft.data.recipes.FinishedRecipe;
import net.minecraft.resources.ResourceLocation;

import com.gtlmodular.GTLModular;
import com.gtlmodular.common.data.fieldforge.FieldExtruderPartsRecipes;
import com.gtlmodular.common.data.hpfc.HpfcMaterials;
import com.gtlmodular.common.data.nanochip.NanochipMissingMaterials;
import com.gtlmodular.common.data.stellar.StellarForgeMaterials;

import java.util.function.Consumer;

@GTAddon
public class GTLModularAddon implements IGTAddon {

    public static GTRegistrate registrate;

    /** 幂等闸门：{@link MaterialEvent} 与（旧版 GTCEu 的）{@code registerMaterials()} 只允许生效一次。 */
    private static boolean materialsRegistered;

    @Override
    public GTRegistrate getRegistrate() {
        if (registrate == null) {
            registrate = GTRegistrate.create(GTLModular.MOD_ID);
        }
        return registrate;
    }

    @Override
    public void initializeAddon() {}

    @Override
    public void addRecipes(Consumer<FinishedRecipe> provider) {
        FieldExtruderPartsRecipes.addRecipes(provider);
    }

    @Override
    public void removeRecipes(Consumer<ResourceLocation> consumer) {
        for (String material : new String[] { "babbitt_alloy", "depleted_uranium_alloy", "trinaquadalloy" }) {
            consumer.accept(GTCEu.id("assemble_" + material + "_frame"));
            consumer.accept(GTCEu.id("bend_" + material + "_to_plate"));
            consumer.accept(GTCEu.id("bend_" + material + "_plate_to_double_plate"));
        }
        for (String polymer : new String[] { "abs", "polystyrene" }) {
            consumer.accept(GTCEu.id("compress_" + polymer + "_to_block"));
            consumer.accept(GTCEu.id("compress_" + polymer + "_nugget_to_ingot"));
            consumer.accept(GTCEu.id("solidify_" + polymer + "_to_ingot"));
            consumer.accept(GTCEu.id("solidify_" + polymer + "_to_nugget"));
            consumer.accept(GTCEu.id("solidify_" + polymer + "_to_plate"));
            consumer.accept(GTCEu.id("solidify_" + polymer + "_block"));
        }
        consumer.accept(GTCEu.id("alloy_smelt_abs_to_ingot"));
        consumer.accept(GTCEu.id("solidify_chromatic_glass_to_plate"));
    }

    @Override
    public String addonModId() {
        return GTLModular.MOD_ID;
    }

    public static void onMaterialEvent(MaterialEvent event) {
        registerNacMaterials();
    }

    @Override
    public void registerMaterials() {
        registerNacMaterials();
    }

    private static synchronized void registerNacMaterials() {
        if (materialsRegistered) {
            return;
        }
        materialsRegistered = true;

        // （"必须走 EBF"由 blastTemp>0 隐式成立，GTCEu 没有 blastFurnaceRequired 这个方法）。
        new Material.Builder(GTCEu.id("enriched_holmium"))
            .color(0xE2E88F)
            .secondaryColor(0xA3A3A3)
            .iconSet(MaterialIconSet.METALLIC)
            .dust()
            .ingot()
            .fluid()
            .blastTemp(3000)
            .flags(MaterialFlags.GENERATE_FRAME)
            .buildAndRegister();

        new Material.Builder(GTCEu.id("octiron"))
            .color(0x3C3A44)
            .secondaryColor(0x8A8A96)
            .iconSet(MaterialIconSet.METALLIC)
            .dust()
            .fluid()
            .flags(MaterialFlags.GENERATE_FRAME)
            .buildAndRegister();

        new Material.Builder(GTCEu.id("superconductor_uhv_base"))
            .color(0x5292C5)
            .secondaryColor(0xE0E8F0)
            .iconSet(MaterialIconSet.METALLIC)
            .dust()
            .ingot()
            .fluid()
            .blastTemp(10800)
            .flags(MaterialFlags.GENERATE_FRAME)
            .buildAndRegister();

        new Material.Builder(GTCEu.id("superconductor_uev_base"))
            .color(0x7E869F)
            .secondaryColor(0xEDEFF5)
            .iconSet(MaterialIconSet.METALLIC)
            .dust()
            .ingot()
            .blastTemp(11800)
            .flags(MaterialFlags.GENERATE_FRAME, MaterialFlags.FORCE_GENERATE_BLOCK)
            .buildAndRegister();

        upgradeExistingMaterial("radox");
        upgradeExistingMaterial("kevlar");
        upgradeExistingMaterial("draconiumawakened");

        upgradeExistingMaterial("degenerate_rhenium");

        upgradeExistingMaterial("orichalcum");
        upgradeExistingMaterial("infuscolium");
        upgradeExistingMaterial("taranium");

        upgradeExistingMaterial("starmetal");

        // ⇒ 补 `GENERATE_ROD` + `GENERATE_BOLT_SCREW`（幂等：已有的不重复加），GTCEu 随后的材料物品注册
        upgradeSuperconductorBoltForm("enriched_naquadah_trinium_europium_duranide");
        upgradeSuperconductorBoltForm("ruthenium_trinium_americium_neutronate");
        upgradeSuperconductorBoltForm("enderite");
        upgradeSuperconductorBoltForm("echoite");
        upgradeSuperconductorBoltForm("legendarium");

        upgradeExistingMaterialFoil("rhodium_plated_palladium");

        NanochipMissingMaterials.registerMissingMaterials();

        // magnesium_oxide_ceramic）。同样必须在 MaterialEvent 窗口里注册，否则 GTCEu 不会为它们
        StellarForgeMaterials.register();

        // 所以必须在这个窗口注册；陶瓷只出粉（粗坯/块/砖/薄片是普通物品，见 HpfcItems）。
        HpfcMaterials.register();
    }

    private static void upgradeExistingMaterial(String name) {
        if (GTCEuAPI.materialManager == null) {

            return;
        }
        Material material = GTCEuAPI.materialManager.getMaterial(name);
        if (material == null) {

            return;
        }
        boolean addedDust = false;
        if (!material.hasProperty(PropertyKey.DUST)) {
            material.setProperty(PropertyKey.DUST, new DustProperty());
            addedDust = true;
        }
        boolean addedFlag = !material.hasFlags(MaterialFlags.GENERATE_FRAME);
        if (addedFlag) {
            material.addFlags(MaterialFlags.GENERATE_FRAME);
        }
    }

    private static void upgradeExistingMaterialFoil(String name) {
        if (GTCEuAPI.materialManager == null) {

            return;
        }
        Material material = GTCEuAPI.materialManager.getMaterial(name);
        if (material == null) {

            return;
        }
        boolean addedFlag = !material.hasFlags(MaterialFlags.GENERATE_FOIL);
        if (addedFlag) {
            material.addFlags(MaterialFlags.GENERATE_FOIL);
        }
    }

    private static void upgradeSuperconductorBoltForm(String name) {
        if (GTCEuAPI.materialManager == null) {

            return;
        }
        Material material = GTCEuAPI.materialManager.getMaterial(name);
        if (material == null) {

            return;
        }
        boolean addedRod = !material.hasFlags(MaterialFlags.GENERATE_ROD);
        boolean addedBolt = !material.hasFlags(MaterialFlags.GENERATE_BOLT_SCREW);
        if (addedRod) {
            material.addFlags(MaterialFlags.GENERATE_ROD);
        }
        if (addedBolt) {
            material.addFlags(MaterialFlags.GENERATE_BOLT_SCREW);
        }
    }
}
