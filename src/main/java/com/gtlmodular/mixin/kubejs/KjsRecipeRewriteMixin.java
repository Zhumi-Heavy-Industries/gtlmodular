package com.gtlmodular.mixin.kubejs;

import com.gtlmodular.common.data.circuit.KjsCircuitSubstitution;
import dev.latvian.mods.kubejs.recipe.RecipesEventJS;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = RecipesEventJS.class, remap = false)
public abstract class KjsRecipeRewriteMixin {

    @Inject(
        method = "post",
        at = @At(
            value = "INVOKE",
            target = "Ldev/latvian/mods/kubejs/event/EventHandler;post(Ldev/latvian/mods/kubejs/script/ScriptTypeHolder;Ldev/latvian/mods/kubejs/event/EventJS;)Ldev/latvian/mods/kubejs/event/EventResult;",
            shift = At.Shift.AFTER
        )
    )
    private void gtlmodular$rewriteRecipesWithoutLateCallbacks(CallbackInfo callback) {
        KjsCircuitSubstitution.apply((RecipesEventJS) (Object) this);
    }
}
