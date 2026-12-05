package com.gtlmodular.mixin;

import net.minecraftforge.fml.loading.LoadingModList;

import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

import java.util.List;
import java.util.Set;

public final class EcoMixinPlugin implements IMixinConfigPlugin {

    private static boolean ecoPresent;
    private static boolean adaptiveNetworkPresent;

    @Override
    public void onLoad(String mixinPackage) {
        adaptiveNetworkPresent = LoadingModList.get().getModFileById("gtmadvancedhatch") != null;
        try {
            ecoPresent = LoadingModList.get().getModFileById("neoecoae") != null;
        } catch (Throwable ignored) {
            ecoPresent = false;
        }
        if (!ecoPresent) {
            try {
                Class.forName(
                    "cn.dancingsnow.neoecoae.NeoECOAE",
                    false,
                    EcoMixinPlugin.class.getClassLoader()
                );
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
        if (mixinClassName != null && mixinClassName.contains(".kubejs.")) {
            return LoadingModList.get().getModFileById("kubejs") != null;
        }
        if (mixinClassName != null && mixinClassName.contains(".gtmadvancedhatch.")) {
            return adaptiveNetworkPresent;
        }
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
        if (mixinClassName != null && mixinClassName.contains(".eco.")) {
            return false;
        }
        return true;
    }

    @Override
    public void acceptTargets(Set<String> myTargets, Set<String> otherTargets) {}

    @Override
    public List<String> getMixins() {
        return null;
    }

    @Override
    public void preApply(
        String targetClassName,
        ClassNode targetClass,
        String mixinClassName,
        IMixinInfo mixinInfo
    ) {}

    @Override
    public void postApply(
        String targetClassName,
        ClassNode targetClass,
        String mixinClassName,
        IMixinInfo mixinInfo
    ) {}
}
