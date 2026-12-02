package com.gtlmodular.common.data.print;

import com.gregtechceu.gtceu.api.GTCEuAPI;
import com.gregtechceu.gtceu.api.data.chemical.material.Material;
import com.gregtechceu.gtceu.api.data.chemical.material.properties.PropertyKey;
import com.gregtechceu.gtceu.api.data.chemical.material.properties.ToolProperty;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.GTRecipeType;
import com.gregtechceu.gtceu.api.recipe.lookup.GTRecipeLookup;
import com.gregtechceu.gtceu.common.data.GTMaterials;
import com.gregtechceu.gtceu.common.data.GTRecipeTypes;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

import com.gtlmodular.GTLModular;
import com.lowdragmc.lowdraglib.side.fluid.FluidStack;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Mod.EventBusSubscriber(modid = GTLModular.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class DisposableToolPrintRecipes {

    public static final int FLUID_PER_TOOL = 72;

    public static final long PRINT_EUT = 30L;

    public static final int MOLD_STEEL = 576;

    public static final long MOLD_EUT = 30L;
    public static final int MOLD_DURATION = 800;

    private static final List<PrintMaterial> ALLOWED_MATERIALS = List.of(
        new PrintMaterial("iron"),
        new PrintMaterial("steel"),
        new PrintMaterial("titanium"),
        new PrintMaterial("naquadah_alloy"),
        new PrintMaterial("neutronium"),
        new PrintMaterial("quantanium")
    );

    private record PrintMaterial(String materialName) {}

    private static List<GTRecipe> toolRecipes;
    private static Map<ResourceLocation, GTRecipe> toolRecipeMap;
    private static List<GTRecipe> moldRecipes;
    private static Map<ResourceLocation, GTRecipe> moldRecipeMap;
    private static boolean installed;

    private static Map<RecipeType<?>, Map<ResourceLocation, Recipe<?>>> byTypeMap;

    private DisposableToolPrintRecipes() {}

    @SubscribeEvent
    public static void onServerStarted(ServerStartedEvent event) {
        install(event.getServer());
    }

    /** 构建并注入两批配方（幂等：重复调用覆盖自己那一份，不会重复累加）。 */
    public static synchronized void install(MinecraftServer server) {
        if (server == null) {
            return;
        }
        try {
            buildIfNeeded();
            if (toolRecipes == null || toolRecipes.isEmpty()) {
                GTLModular.LOGGER.warn("[gtlmodular] 一次性工具 3D 打印：没有生成任何配方" + "（材料表为空或脆弱工具物品未注册？）");
                return;
            }
            byTypeMap = byType(server.getRecipeManager());
            injectToolRecipes(
                DisposableToolPrintTypes.DISPOSABLE_TOOL_PRINTING, toolRecipes, toolRecipeMap
            );
            injectMoldRecipes(server.getRecipeManager());
            installed = true;

        } catch (Throwable t) {
            GTLModular.LOGGER.warn("[gtlmodular] 一次性工具 3D 打印配方注入失败（已忽略，不影响启动）：{}", t.toString());
        }
    }

    public static boolean isInstalled() {
        return installed;
    }

    private static void buildIfNeeded() {
        if (toolRecipes != null) {
            return;
        }
        List<GTRecipe> tools = new ArrayList<>();
        Map<ResourceLocation, GTRecipe> toolsById = new LinkedHashMap<>();
        List<GTRecipe> molds = new ArrayList<>();
        Map<ResourceLocation, GTRecipe> moldsById = new LinkedHashMap<>();

        for (DisposableTools tool : DisposableTools.values()) {
            Item fragile = fragileItem(tool);
            if (fragile == null) {

                continue;
            }
            ItemStack mold = DisposableToolPrintItems.mold(tool);
            if (mold.isEmpty()) {
                continue;
            }

            GTRecipe moldRecipe = GTRecipeTypes.FLUID_SOLIDFICATION_RECIPES
                .recipeBuilder(
                    new ResourceLocation(
                        GTLModular.MOD_ID, "disposable_" + tool.path + "_mold"
                    )
                )
                .inputItems(toolTag(tool))
                .inputFluids(GTMaterials.Steel.getFluid(MOLD_STEEL))
                .outputItems(mold.copy())
                .duration(MOLD_DURATION)
                .EUt(MOLD_EUT)
                .buildRawRecipe();
            molds.add(moldRecipe);
            moldsById.put(moldRecipe.id, moldRecipe);

            for (PrintMaterial spec : ALLOWED_MATERIALS) {
                Material material = GTCEuAPI.materialManager.getMaterial(spec.materialName());
                if (material == null) {

                    continue;
                }
                if (!material.hasFluid()) {

                    continue;
                }
                ToolProperty toolProperty = material.getProperty(PropertyKey.TOOL);
                int durability = toolProperty != null ? Math.max(1, toolProperty.getDurability()) :
                    fallbackDurability();
                FluidStack fluid = material.getFluid(FLUID_PER_TOOL);
                if (fluid == null || fluid.getAmount() <= 0) {
                    continue;
                }
                int count = Math.max(1, durability / tool.consume);
                int duration = (int) Math.max(1L, Math.min(Integer.MAX_VALUE, material.getMass()));
                GTRecipe recipe = DisposableToolPrintTypes.DISPOSABLE_TOOL_PRINTING
                    .recipeBuilder(
                        new ResourceLocation(
                            GTLModular.MOD_ID,
                            safePath(material.getName() + "_to_" + tool.path)
                        )
                    )
                    .notConsumable(mold.copy())
                    .inputFluids(fluid.copy())
                    .outputItems(new ItemStack(fragile, count))
                    .duration(duration)
                    .EUt(PRINT_EUT)
                    .buildRawRecipe();
                tools.add(recipe);
                toolsById.put(recipe.id, recipe);
            }
        }

        toolRecipes = tools;
        toolRecipeMap = toolsById;
        moldRecipes = molds;
        moldRecipeMap = moldsById;
    }

    /** 无 TOOL 属性材料（目前只有液态量子）的耐久回退值：优先借中子素，其次 4096。 */
    private static int fallbackDurability() {
        Material neutronium = GTCEuAPI.materialManager.getMaterial("neutronium");
        if (neutronium != null && neutronium.hasProperty(PropertyKey.TOOL)) {
            ToolProperty property = neutronium.getProperty(PropertyKey.TOOL);
            if (property != null && property.getDurability() > 0) {
                return property.getDurability();
            }
        }
        return 4096;
    }

    private static String safePath(String raw) {
        return raw.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9/._-]", "_");
    }

    private static Item fragileItem(DisposableTools tool) {
        Item item = ForgeRegistries.ITEMS.getValue(new ResourceLocation(tool.fragileItemId()));
        return item == null ? null : item;
    }

    private static TagKey<Item> toolTag(DisposableTools tool) {
        return TagKey.create(
            Registries.ITEM, new ResourceLocation("forge", "tools/" + tool.tagPath)
        );
    }

    private static void injectToolRecipes(
        GTRecipeType type, List<GTRecipe> recipes, Map<ResourceLocation, GTRecipe> byId
    ) {
        GTRecipeLookup lookup = type.getLookup();
        // 本表没有数据包 JSON，清掉上一轮注入的对象再灌，天然幂等
        lookup.removeAllRecipes();
        int ok = 0;
        int rejected = 0;
        for (GTRecipe recipe : recipes) {
            if (lookup.addRecipe(recipe)) {
                ok++;
            } else {
                rejected++;
            }
        }
        if (rejected > 0) {}

        if (byTypeMap != null) {
            byTypeMap.computeIfAbsent(type, k -> new HashMap<>()).putAll(byId);
        }
    }

    private static void injectMoldRecipes(RecipeManager manager) {
        byTypeMap = byType(manager);
        if (moldRecipes == null || moldRecipes.isEmpty()) {
            return;
        }
        GTRecipeLookup lookup = GTRecipeTypes.FLUID_SOLIDFICATION_RECIPES.getLookup();
        for (GTRecipe recipe : moldRecipes) {
            lookup.addRecipe(recipe);
        }
        if (byTypeMap != null) {
            Map<ResourceLocation, Recipe<?>> solid = byTypeMap.computeIfAbsent(
                GTRecipeTypes.FLUID_SOLIDFICATION_RECIPES, k -> new HashMap<>()
            );
            for (Map.Entry<ResourceLocation, GTRecipe> entry : moldRecipeMap.entrySet()) {
                solid.put(entry.getKey(), entry.getValue());
            }
        }
    }

    private static Field byTypeField;
    private static boolean byTypeFailed;

    @SuppressWarnings("unchecked")
    private static Map<RecipeType<?>, Map<ResourceLocation, Recipe<?>>> byType(
        RecipeManager manager
    ) {
        if (byTypeFailed) {
            return null;
        }
        try {
            if (byTypeField == null) {
                for (String name : new String[] { "f_44007_", "recipes" }) {
                    try {
                        Field field = RecipeManager.class.getDeclaredField(name);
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
