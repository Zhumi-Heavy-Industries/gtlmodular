package com.gtlmodular.client;

import com.gregtechceu.gtceu.api.GTCEuAPI;
import com.gregtechceu.gtceu.api.data.chemical.material.IMaterialRegistryManager;
import com.gregtechceu.gtceu.api.data.chemical.material.Material;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterColorHandlersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import com.gtlmodular.GTLModular;
import com.gtlmodular.common.data.nanochip.NanochipCircuitComponents;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

@Mod.EventBusSubscriber(
    modid = GTLModular.MOD_ID,
    bus = Mod.EventBusSubscriber.Bus.MOD,
    value = Dist.CLIENT
)
public final class CcItemColorSetup {

    private static final String MATERIAL_REF_PREFIX = "mat:";

    private static final int NO_TINT = -1;

    private static final Map<Item, Material> MATERIAL_BY_ITEM = new IdentityHashMap<>();

    private static final List<String> UNRESOLVED = new ArrayList<>();

    /** 幂等开关：颜色事件理论只来一次，但重复调用不应重复解析/重复注册。 */
    private static boolean resolved;

    private CcItemColorSetup() {}

    @SubscribeEvent
    public static void onRegisterItemColors(RegisterColorHandlersEvent.Item event) {
        resolveMaterials();
        if (MATERIAL_BY_ITEM.isEmpty()) {
            return;
        }
        Item[] items = MATERIAL_BY_ITEM.keySet().toArray(new Item[0]);
        event.register(CcItemColorSetup::colorOf, items);
    }

    private static int colorOf(ItemStack stack, int tintIndex) {
        if (tintIndex != 0) {
            return NO_TINT;
        }
        Material material = MATERIAL_BY_ITEM.get(stack.getItem());
        return material == null ? NO_TINT : material.getLayerARGB(0);
    }

    /** 现推「物品 → 材料」表（幂等；两条路都取不到就跳过，绝不返回白/黑）。 */
    private static void resolveMaterials() {
        if (resolved) {
            return;
        }
        resolved = true;
        // 必须在静态初始化之后调用：NanochipCircuitComponents 的静态块负责 addRows + 物品注册。
        IMaterialRegistryManager manager = GTCEuAPI.materialManager;
        if (manager == null) {

            return;
        }
        int byRegistry = 0;
        int byRecipe = 0;
        for (NanochipCircuitComponents.Entry entry : NanochipCircuitComponents.all()) {
            Material material = materialOfEntry(manager, entry);
            if (material == null) {
                continue;
            }
            Item item = entry.item();
            if (item == null) {
                UNRESOLVED.add(entry.itemId + "(物品未注册)");
                continue;
            }
            MATERIAL_BY_ITEM.put(item, material);
            if (entry.realRef != null && entry.realRef.startsWith(MATERIAL_REF_PREFIX)) {
                byRegistry++;
            } else {
                byRecipe++;
            }
        }

        if (!UNRESOLVED.isEmpty()) {}
    }

    private static Material materialOfEntry(
        IMaterialRegistryManager manager, NanochipCircuitComponents.Entry entry
    ) {
        String realRef = entry.realRef;
        if (realRef != null && realRef.startsWith(MATERIAL_REF_PREFIX)) {
            Material byRegistry = materialOf(manager, realRef);
            if (byRegistry == null) {
                UNRESOLVED.add(entry.itemId + "(" + realRef + "：材料查不到)");
            }
            return byRegistry;
        }
        String byRecipeName = CcMaterialByItem.MATERIALS.get(entry.itemId);
        if (byRecipeName == null) {
            return null;
        }
        Material byRecipe = manager.getMaterial(byRecipeName);
        if (byRecipe == null) {
            UNRESOLVED.add(entry.itemId + "(配方表材料查不到：" + byRecipeName + ")");
        }
        return byRecipe;
    }

    private static Material materialOf(IMaterialRegistryManager manager, String realRef) {
        String body = realRef.substring(MATERIAL_REF_PREFIX.length());
        int separator = body.indexOf(':');
        if (separator <= 0) {
            return null;
        }
        String materialName = body.substring(0, separator);
        return manager.getMaterial(materialName);
    }
}
