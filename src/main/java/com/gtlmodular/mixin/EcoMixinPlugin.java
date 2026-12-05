package com.gtlmodular.mixin;

import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

import java.util.List;
import java.util.Set;

/**
 * 可选 mixin 插件：只有装了 Neo ECO AE（eco）时才应用 eco 相关 mixin，
 * 避免没装 eco 时因为找不到目标类导致启动崩溃。
 */
public final class EcoMixinPlugin implements IMixinConfigPlugin {

    private static boolean ecoPresent;
    private static boolean gtmahPresent;

    @Override
    public void onLoad(String mixinPackage) {
        try {
            ecoPresent = net.minecraftforge.fml.loading.LoadingModList.get()
                    .getModFileById("neoecoae") != null;
        } catch (Throwable ignored) {
            ecoPresent = false;
        }
        // 自适配电网终端的 Mixin 只在装了 GTMAdvancedHatch 时应用，避免软依赖缺失导致启动崩溃。
        try {
            gtmahPresent = net.minecraftforge.fml.loading.LoadingModList.get()
                    .getModFileById("gtmadvancedhatch") != null;
        } catch (Throwable ignored) {
            gtmahPresent = false;
        }
        if (!ecoPresent) {
            try {
                Class.forName("cn.dancingsnow.neoecoae.NeoECOAE", false,
                        EcoMixinPlugin.class.getClassLoader());
                ecoPresent = true;
            } catch (Throwable ignored) {
                ecoPresent = false;
            }
        }
    }

    @Override
    public String getRefMapperConfig() {
        return null;
    }

    @Override
    public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        // kubejs 是软依赖：没装时跳过，避免目标类缺失导致启动崩溃
        if (mixinClassName != null && mixinClassName.contains(".kubejs.")) {
            return net.minecraftforge.fml.loading.LoadingModList.get().getModFileById("kubejs") != null;
        }
        // 只对 eco 包下的 mixin 做门控，本模组其它 mixin 不受“没装 eco”影响
        if (mixinClassName != null && mixinClassName.endsWith("EcoCpuNameMixin")) {
            return ecoPresent;
        }
        if (mixinClassName != null && mixinClassName.endsWith("EcoForceNativeCraftMixin")) {
            return ecoPresent;
        }
        if (mixinClassName != null && mixinClassName.endsWith("EcoCraftDebugMixin")) {
            return ecoPresent;
        }
        if (mixinClassName != null && mixinClassName.endsWith("TerminalOrderEcoCpuMixin")) {
            return ecoPresent;
        }
        if (mixinClassName != null && (mixinClassName.endsWith("AdaptiveNetTerminalMixin")
                || mixinClassName.endsWith("AdaptiveBoostStatusPanelMixin"))) {
            return gtmahPresent;
        }
        // 3.3-fix15 没有 3.6 亚空间版 ADD 的 MutableRecipesLogic / ExoticChemicalBlockLayout
        // ⇒ 这两个 mixin 的目标类不存在，必须显式跳过，否则 mixin 会在启动期因找不到目标类直接崩。
        if (mixinClassName != null && mixinClassName.endsWith("MutableRecipesLogicGainHatchMixin")) {
            return classPresent("com.gtladd.gtladditions.api.machine.logic.MutableRecipesLogic");
        }
        if (mixinClassName != null && mixinClassName.endsWith("ExoticChemicalTierCoilMixin")) {
            return classPresent("com.gtladd.gtladditions.common.machine.multiblock.structure.layout.ExoticChemicalBlockLayout");
        }
        if (mixinClassName != null && mixinClassName.contains(".eco.")) {
            // 2026-10-27 临时停用：先确认 AE 下单卡住是否由我们的 eco mixin 引起
            return false;
        }
        return true;
    }

    @Override
    public void acceptTargets(Set<String> myTargets, Set<String> otherTargets) {
    }

    private static boolean classPresent(String className) {
        try {
            Class.forName(className, false, EcoMixinPlugin.class.getClassLoader());
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }

    @Override
    public List<String> getMixins() {
        return null;
    }

    @Override
    public void preApply(String targetClassName, ClassNode targetClass,
                         String mixinClassName, IMixinInfo mixinInfo) {
    }

    @Override
    public void postApply(String targetClassName, ClassNode targetClass,
                          String mixinClassName, IMixinInfo mixinInfo) {
    }
}
