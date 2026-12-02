package com.gtlmodular.common.data.coolingtower;

import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.GTRecipeType;
import com.gregtechceu.gtceu.common.data.GTRecipeTypes;
import com.gregtechceu.gtceu.data.recipe.builder.GTRecipeBuilder;

import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.material.Fluid;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.registries.ForgeRegistries;

import com.gtlmodular.GTLModular;
import com.lowdragmc.lowdraglib.side.fluid.FluidStack;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class CoolingTowerRecipe {

    private CoolingTowerRecipe() {}

    private static final String[][] ITEM_INPUTS = {
        { "gtceu:cold_ice_freezer", "64" },
        { "kubejs:cryogenic_interface", "64" },
        { "kubejs:laser_cooling_unit", "64" },
        { "gtceu:mithril_frame", "16" },
        { "gtceu:sapphire_block", "16" },
        { "gtlmodular:quark_pipe", "2" },
        { "gtceu:crystalmatrix_double_wire", "16" },
        { "gtceu:double_ruridit_plate", "64" },
        { "gtceu:double_crystalmatrix_plate", "64" },
    };

    private static final String[][] FLUID_INPUTS = {
        { "gtceu:mithril", "2304" },
        { "gtceu:uruium", "2304" },
        { "gtceu:crystalmatrix", "4608" },
        { "gtceu:liquid_starlight", "4608" },
    };

    private static final TagKey<Item> CIRCUITS_UXV = TagKey
        .create(Registries.ITEM, new ResourceLocation("gtceu", "circuits/uxv"));

    private static final int EUT = 125_829_120;
    private static final int DURATION = 240;

    private static final String RESEARCH_STACK_ID = "gtceu:cold_ice_freezer";
    private static final String RESEARCH_DATA_ID = "gtceu:data_module";
    private static final int RESEARCH_CWUT = 640;
    private static final int RESEARCH_TOTAL_CWU = 2_560_000;

    private static Field byTypeField;
    private static boolean byTypeFailed;
    private static Map<RecipeType<?>, Map<ResourceLocation, Recipe<?>>> byTypeMap;

    public static void register() {
        MinecraftForge.EVENT_BUS.addListener(CoolingTowerRecipe::onServerStarted);
    }

    private static void onServerStarted(ServerStartedEvent event) {
        install(event.getServer());
    }

    public static synchronized void install(MinecraftServer server) {
        if (server == null) {
            return;
        }
        try {
            byTypeMap = byType(server.getRecipeManager());
            int ok = inject(GTRecipeTypes.ASSEMBLY_LINE_RECIPES, buildRecipe());

        } catch (Throwable t) {
            GTLModular.LOGGER.warn("[gtlmodular] 超级大冰箱：获取配方注入失败（已忽略，不影响启动）：{}", t.toString());
        }
    }

    private static GTRecipe buildRecipe() {
        Item output = item("gtlmodular:cooling_tower_condensation_center");
        if (output == null) {

            return null;
        }
        ItemStack researchStack = stack(RESEARCH_STACK_ID, 1);
        ItemStack dataStack = stack(RESEARCH_DATA_ID, 1);
        if (researchStack.isEmpty() || dataStack.isEmpty()) {

            return null;
        }

        GTRecipeBuilder builder = GTRecipeTypes.ASSEMBLY_LINE_RECIPES.recipeBuilder(
            new ResourceLocation(GTLModular.MOD_ID, "super_big_refrigerator")
        );
        List<String> missing = new ArrayList<>();
        for (String[] entry : ITEM_INPUTS) {
            ItemStack stack = stack(entry[0], Integer.parseInt(entry[1]));
            if (stack.isEmpty()) {
                missing.add(entry[0] + "×" + entry[1]);
                continue;
            }
            builder.inputItems(stack);
        }
        builder.inputItems(CIRCUITS_UXV, 16);
        List<FluidStack> fluids = new ArrayList<>();
        for (String[] entry : FLUID_INPUTS) {
            FluidStack stack = fluid(entry[0], Integer.parseInt(entry[1]));
            if (stack == null) {
                missing.add("流体:" + entry[0] + "×" + entry[1]);
                continue;
            }
            fluids.add(stack);
        }
        if (!missing.isEmpty()) {

            return null;
        }
        builder.inputFluids(fluids.toArray(new FluidStack[0]));
        builder.outputItems(new ItemStack(output));
        builder.EUt(EUT).duration(DURATION);
        builder.stationResearch(
            b -> b.researchStack(researchStack)
                .dataStack(dataStack)
                .EUt(EUT)
                .CWUt(RESEARCH_CWUT, RESEARCH_TOTAL_CWU)
        );

        GTRecipe recipe = builder.buildRawRecipe();
        for (GTRecipeBuilder.ResearchRecipeEntry entry : builder.researchRecipeEntries()) {
            GTRecipeTypes.ASSEMBLY_LINE_RECIPES.addDataStickEntry(entry.researchId(), recipe);

            injectStationResearch(entry);
        }
        return recipe;
    }

    private static int injectStationResearch(GTRecipeBuilder.ResearchRecipeEntry entry) {
        try {
            CompoundTag research = new CompoundTag();
            research.putString("research_id", entry.researchId());
            research.putString(
                "research_type", GTRecipeTypes.ASSEMBLY_LINE_RECIPES.registryName.toString()
            );
            ItemStack encoded = entry.dataStack().copy();
            encoded.setCount(1);
            encoded.getOrCreateTag().put("assembly_line_research", research);

            GTRecipeBuilder builder = GTRecipeTypes.RESEARCH_STATION_RECIPES
                .recipeBuilder(
                    new ResourceLocation(
                        GTLModular.MOD_ID, "super_big_refrigerator_research"
                    )
                )
                .inputItems(entry.dataStack())
                .inputItems(entry.researchStack().getItem())
                .outputItems(encoded)
                .EUt(entry.EUt())
                .CWUt(entry.CWUt())
                .totalCWU(entry.duration());
            int added = inject(GTRecipeTypes.RESEARCH_STATION_RECIPES, builder.buildRawRecipe());

            return added;
        } catch (Throwable t) {
            GTLModular.LOGGER.warn("[gtlmodular] 超级大冰箱：补研究站配方失败（研究门可能无法解开）：{}", t.toString());
            return 0;
        }
    }

    private static int inject(GTRecipeType type, GTRecipe recipe) {
        if (recipe == null || type == null) {
            return 0;
        }
        try {
            boolean added = type.getLookup().addRecipe(recipe);
            if (byTypeMap != null) {
                byTypeMap.computeIfAbsent(type, k -> new HashMap<>()).put(recipe.id, recipe);
            } else {

            }
            return added ? 1 : 0;
        } catch (Throwable t) {

            return 0;
        }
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
}
