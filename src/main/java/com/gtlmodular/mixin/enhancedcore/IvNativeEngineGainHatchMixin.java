package com.gtlmodular.mixin.enhancedcore;

import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.machine.feature.IOverclockMachine;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.RecipeHelper;

import com.gtl.enhancedcore.common.recipe.iv.IvNativeEngine;
import com.gtlmodular.common.machine.fuel.AccelerateHatchLogic;
import com.gtlmodular.common.machine.fuel.OverclockHatchLogic;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import java.lang.reflect.Field;

@Mixin(value = IvNativeEngine.class, remap = false)
public abstract class IvNativeEngineGainHatchMixin {

    @Redirect(
        method = "prepare(Lcom/gtl/enhancedcore/common/recipe/iv/IvNativeEngine$Ref;JJLjava/lang/String;)V",
        at = @At(
            value = "FIELD",
            target = "Lcom/gregtechceu/gtceu/api/recipe/GTRecipe;duration:I",
            opcode = 180
        ),
        remap = false
    )
    private int gtlmodular$adjustDuration(GTRecipe timing) {
        int duration = timing.duration;
        MetaMachine machine = gtlmodular$machine();
        if (machine == null || duration <= 0) {
            return duration;
        }
        int adjusted = AccelerateHatchLogic.applyToDuration(
            machine, duration, RecipeHelper.getRecipeEUtTier(timing)
        );
        long maxEUt = machine instanceof IOverclockMachine oc ? oc.getOverclockVoltage() : 0L;
        adjusted = OverclockHatchLogic.applyToDuration(
            machine, adjusted, maxEUt, RecipeHelper.getInputEUt(timing), 0.25D
        );
        return adjusted;
    }

    private MetaMachine gtlmodular$machine() {
        try {
            Field field = getClass().getDeclaredField("machine");
            field.setAccessible(true);
            Object value = field.get(this);
            if (value instanceof MetaMachine meta) {
                return meta;
            }
        } catch (ReflectiveOperationException | RuntimeException absent) {
            return null;
        }
        return null;
    }
}
