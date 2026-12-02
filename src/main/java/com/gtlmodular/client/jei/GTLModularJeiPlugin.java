package com.gtlmodular.client.jei;

import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.common.data.GTRecipeTypes;
import com.gregtechceu.gtceu.integration.jei.recipe.GTRecipeTypeCategory;
import com.gregtechceu.gtceu.integration.jei.recipe.GTRecipeWrapper;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraftforge.registries.ForgeRegistries;

import com.gtlmodular.GTLModular;
import com.gtlmodular.common.config.GTLModularConfig;
import com.gtlmodular.common.data.nanochip.NanochipRecipeTypes;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.ingredients.ITypedIngredient;
import mezz.jei.api.registration.IRecipeRegistration;
import mezz.jei.api.runtime.IEditModeConfig;
import mezz.jei.api.runtime.IJeiRuntime;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

@JeiPlugin
public final class GTLModularJeiPlugin implements IModPlugin {

    private static final ResourceLocation PLUGIN_UID = new ResourceLocation(GTLModular.MOD_ID, "jei_plugin");

    private static final String LIST_RESOURCE = "/assets/gtlmodular/jei/hidden_orphans.txt";

    private static final String ECO_LIST_RESOURCE = "/assets/gtlmodular/jei/hidden_eco_materials.txt";

    private static final List<String> ALWAYS_HIDDEN_MODULES = List.of(
        "gtlmodular:nanochip_splitter",
        "gtlmodular:nanochip_vacuum_input_hatch",
        "gtlmodular:nanochip_vacuum_output_hatch",
        "gtlmodular:nanochip_vacuum_pipe",
        "gtlmodular:nanochip_receiver_assembly",
        "gtlmodular:nanochip_sender_assembly"
    );

    private static final boolean REGISTER_ASSEMBLY_COMPLEX_RECIPES = false;

    /** 清单（惰性加载一次；不可变）。 */
    private static volatile List<String> hiddenIds;

    /** eco 专属隐藏清单（惰性加载一次；不可变）。 */
    private static volatile List<String> ecoHiddenIds;

    private static volatile IJeiRuntime runtime;

    @Override
    public ResourceLocation getPluginUid() {
        return PLUGIN_UID;
    }

    @Override
    public void registerRecipes(IRecipeRegistration registration) {
        registerAssemblyComplexRecipes(registration);
    }

    private static void registerAssemblyComplexRecipes(IRecipeRegistration registration) {
        if (!REGISTER_ASSEMBLY_COMPLEX_RECIPES) {
            return;
        }
        try {
            ClientPacketListener connection = Minecraft.getInstance().getConnection();
            if (connection == null) {
                return;
            }
            RecipeManager recipeManager = connection.getRecipeManager();
            List<GTRecipe> recipes = new ArrayList<>();
            for (Recipe<?> recipe : recipeManager.getAllRecipesFor(GTRecipeTypes.CIRCUIT_ASSEMBLER_RECIPES)) {
                if (recipe instanceof GTRecipe gtRecipe) {
                    recipes.add(gtRecipe);
                }
            }
            if (recipes.isEmpty()) {

                return;
            }
            registration.addRecipes(
                GTRecipeTypeCategory.TYPES.apply(NanochipRecipeTypes.ASSEMBLY_COMPLEX),
                recipes.stream().map(GTRecipeWrapper::new).toList()
            );

        } catch (Throwable t) {
            GTLModular.LOGGER.warn("[gtlmodular] JEI：登记主机分类配方失败（忽略）：{}", t.toString());
        }
    }

    @Override
    public void onRuntimeAvailable(IJeiRuntime jeiRuntime) {
        runtime = jeiRuntime;
        refresh();
    }

    @Override
    public void onRuntimeUnavailable() {
        runtime = null;
    }

    public static void refresh() {
        IJeiRuntime rt = runtime;
        if (rt == null) {
            return;
        }
        apply(rt, GTLModularConfig.isHideOrphanItemsEnabled());
        apply(rt, true, loadEcoIds(), "eco 材料");
        apply(rt, true, ALWAYS_HIDDEN_MODULES, "隐藏模块");
    }

    public static List<String> hiddenIds() {
        return loadIds();
    }

    private static void apply(IJeiRuntime rt, boolean hide) {
        apply(rt, hide, loadIds(), "孤儿件");
    }

    private static void apply(IJeiRuntime rt, boolean hide, List<String> ids, String label) {
        if (ids.isEmpty()) {
            return;
        }
        int changed = 0;
        int skipped = 0;
        for (String id : ids) {
            try {
                ResourceLocation rl = ResourceLocation.tryParse(id);
                if (rl == null) {
                    skipped++;
                    continue;
                }
                Item item = ForgeRegistries.ITEMS.getValue(rl);
                if (item == null) {
                    skipped++;
                    continue;
                }
                Optional<ITypedIngredient<ItemStack>> typed = rt.getIngredientManager()
                    .createTypedIngredient(
                        VanillaTypes.ITEM_STACK, new ItemStack(item)
                    );
                if (typed.isEmpty()) {
                    skipped++;
                    continue;
                }
                IEditModeConfig cfg = rt.getEditModeConfig();
                if (hide) {
                    cfg.hideIngredientUsingConfigFile(typed.get(), IEditModeConfig.HideMode.SINGLE);
                } else {
                    cfg.showIngredientUsingConfigFile(typed.get(), IEditModeConfig.HideMode.SINGLE);
                }
                changed++;
            } catch (Throwable t) {

            }
        }
    }

    private static List<String> loadIds() {
        List<String> cached = hiddenIds;
        if (cached != null) {
            return cached;
        }
        synchronized (GTLModularJeiPlugin.class) {
            if (hiddenIds != null) {
                return hiddenIds;
            }
            hiddenIds = Collections.unmodifiableList(readList(LIST_RESOURCE));
            return hiddenIds;
        }
    }

    private static List<String> loadEcoIds() {
        List<String> cached = ecoHiddenIds;
        if (cached != null) {
            return cached;
        }
        synchronized (GTLModularJeiPlugin.class) {
            if (ecoHiddenIds != null) {
                return ecoHiddenIds;
            }
            ecoHiddenIds = Collections.unmodifiableList(readList(ECO_LIST_RESOURCE));
            return ecoHiddenIds;
        }
    }

    private static List<String> readList(String resource) {
        Set<String> out = new LinkedHashSet<>();
        try (InputStream in = GTLModularJeiPlugin.class.getResourceAsStream(resource)) {
            if (in == null) {

                return new ArrayList<>();
            }
            try (BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
                String line;
                while ((line = r.readLine()) != null) {
                    String s = line.trim();
                    if (s.isEmpty() || s.startsWith("#")) {
                        continue;
                    }
                    out.add(s);
                }
            }
        } catch (Throwable t) {
            GTLModular.LOGGER.warn("[gtlmodular] 读取 JEI 隐藏清单失败（跳过隐藏）：{}", t.toString());
            return new ArrayList<>();
        }
        return new ArrayList<>(out);
    }
}
