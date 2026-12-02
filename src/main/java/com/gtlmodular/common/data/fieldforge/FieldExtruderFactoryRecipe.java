package com.gtlmodular.common.data.fieldforge;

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

public final class FieldExtruderFactoryRecipe {

    private FieldExtruderFactoryRecipe() {}

    private static final String[][] ITEM_INPUTS = {
        { "gtceu:uev_extruder", "4" },
        { "gtceu:uev_compressor", "4" },
        { "gtceu:uev_field_generator", "8" },
        { "gtceu:uev_emitter", "4" },
        { "gtceu:field_extruder_factory", "12" },
        { "gtceu:rhenium_nanoswarm", "4" },
        { "gtceu:stress_proof_casing", "64" },
        { "gtceu:dalisenite_plate", "64" },
    };

    private static final String[][] FLUID_INPUTS = {
        { "gtceu:mutated_living_solder", "2304" },
        { "gtceu:platinum", "4608" },
        { "gtceu:reinforced_epoxy_resin", "4608" },
        { "gtceu:uranium_rhodium_dinaquadide", "4608" },
    };

    private static final TagKey<Item> CIRCUITS_UEV = TagKey
        .create(Registries.ITEM, new ResourceLocation("gtceu", "circuits/uev"));

    private static final int EUT = 134_217_728;
    private static final int DURATION = 800;

    private static final String RESEARCH_STACK_ID = "gtceu:field_extruder_factory";
    private static final String RESEARCH_DATA_ID = "gtceu:data_module";
    private static final int RESEARCH_CWUT = 256;
    private static final int RESEARCH_TOTAL_CWU = 256 * DURATION;

    private static Field byTypeField;
    private static boolean byTypeFailed;
    private static Map<RecipeType<?>, Map<ResourceLocation, Recipe<?>>> byTypeMap;

    public static void register() {
        MinecraftForge.EVENT_BUS.addListener(FieldExtruderFactoryRecipe::onServerStarted);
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
            GTLModular.LOGGER.warn("[gtlmodular] 力场压模零件工厂：获取配方注入失败（已忽略，不影响启动）：{}", t.toString());
        }
    }

    private static GTRecipe buildRecipe() {
        Item output = item("gtlmodular:field_extruder_factory");
        if (output == null) {

            return null;
        }
        ItemStack researchStack = stack(RESEARCH_STACK_ID, 1);
        ItemStack dataStack = stack(RESEARCH_DATA_ID, 1);
        if (researchStack.isEmpty() || dataStack.isEmpty()) {

            return null;
        }

        GTRecipeBuilder builder = GTRecipeTypes.ASSEMBLY_LINE_RECIPES.recipeBuilder(
            new ResourceLocation(GTLModular.MOD_ID, "field_extruder_factory")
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
        builder.inputItems(CIRCUITS_UEV, 4);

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
                        GTLModular.MOD_ID, "field_extruder_factory_research"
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
            GTLModular.LOGGER.warn("[gtlmodular] 力场压模零件工厂：补研究站配方失败（研究门可能无法解开）：{}", t.toString());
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
                        Field f = RecipeManager.class.getDeclaredField(name);
                        f.setAccessible(true);
                        byTypeField = f;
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
        Item it = ForgeRegistries.ITEMS.getValue(new ResourceLocation(id));
        return it;
    }

    private static ItemStack stack(String id, int count) {
        Item it = item(id);
        if (it == null) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = new ItemStack(it, count);
        return stack.isEmpty() ? ItemStack.EMPTY : stack;
    }

    private static FluidStack fluid(String id, int amount) {
        Fluid f = ForgeRegistries.FLUIDS.getValue(new ResourceLocation(id));
        if (f == null) {
            return null;
        }
        return FluidStack.create(f, amount);
    }
}
