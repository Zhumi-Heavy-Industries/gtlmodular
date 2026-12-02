package com.gtlmodular.mixin.gtladditions;

import com.gtladd.gtladditions.common.machine.multiblock.structure.layout.ExoticChemicalBlockLayout;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.lang.reflect.Method;

@Mixin(
    value = ExoticChemicalBlockLayout.class,
    remap = false
)
public abstract class ExoticChemicalTierCoilMixin {

    private static final String COILS = "~*+";

    @Inject(method = "tiers$lambda$6", at = @At("RETURN"), cancellable = true, remap = false)
    private static void gtlmodular$coilAsTier0(
        int aisle, int row, int column, CallbackInfoReturnable<Integer> cir
    ) {
        if (cir.getReturnValue() == null || cir.getReturnValue() == 0) {
            return;
        }
        try {
            Class<?> owner = Class.forName(
                "com.gtladd.gtladditions.common.machine.multiblock.structure.layout.ExoticChemicalBlockLayout",
                false,
                ExoticChemicalTierCoilMixin.class.getClassLoader()
            );
            Object instance = owner.getField("INSTANCE").get(null);
            Method getAisles = owner.getDeclaredMethod("getAisles");
            getAisles.setAccessible(true);
            String[][] aisles = (String[][]) getAisles.invoke(instance);
            if (aisle < 0 || aisle >= aisles.length || row < 0 || row >= aisles[aisle].length) {
                return;
            }
            String line = aisles[aisle][row];
            if (column < 0 || column >= line.length()) {
                return;
            }
            char symbol = line.charAt(column);
            if (COILS.indexOf(symbol) >= 0) {
                cir.setReturnValue(0);
            }
        } catch (Throwable ignored) {
            // 反射拿不到时保持 Add 原样，避免引入新的崩溃
        }
    }
}
