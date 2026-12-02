package com.gtlmodular.mixin.gtladditions;

import com.gregtechceu.gtceu.api.machine.trait.RecipeLogic;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;

import com.gtladd.gtladditions.api.machine.logic.MutableRecipesLogic;
import com.gtlmodular.common.machine.fuel.AccelerateHatchLogic;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.lang.reflect.Field;

@Mixin(value = MutableRecipesLogic.class, remap = false)
public abstract class MutableRecipesLogicGainHatchMixin {

    @Inject(method = "findAndHandleRecipe", at = @At("RETURN"), remap = false)
    private void gtlmodular$applyAccelerate(CallbackInfo ci) {
        RecipeLogic self = (RecipeLogic) (Object) this;
        GTRecipe recipe = self.getLastRecipe();
        if (recipe == null) {
            return;
        }
        int before = recipe.duration;
        GTRecipe adjusted = AccelerateHatchLogic.applyIfNeeded(self.getMachine(), recipe);
        if (adjusted == null || adjusted.duration == before) {
            return;
        }
        gtlmodular$setDuration(self, Math.max(1, adjusted.duration));
    }

    /** 沿父类链反射写 {@code duration}，兼容被别的模组改写过的类。 */
    private static void gtlmodular$setDuration(RecipeLogic logic, int value) {
        Class<?> type = logic.getClass();
        while (type != null) {
            try {
                Field field = type.getDeclaredField("duration");
                field.setAccessible(true);
                field.setInt(logic, value);
                return;
            } catch (NoSuchFieldException ignored) {
                type = type.getSuperclass();
            } catch (ReflectiveOperationException | RuntimeException ignored) {
                return;
            }
        }
    }
}
