package com.gtlmodular.mixin.kubejs;

import com.gtlmodular.common.data.circuit.KjsCircuitSubstitution;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.latvian.mods.kubejs.event.EventHandlerContainer;
import dev.latvian.mods.kubejs.event.EventJS;
import dev.latvian.mods.kubejs.event.IEventHandler;
import dev.latvian.mods.kubejs.recipe.RecipesEventJS;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = EventHandlerContainer.class, remap = false)
public abstract class KjsRecipeOrderMixin {

    @WrapOperation(
        method = "handle",
        at = @At(
            value = "INVOKE",
            target = "Ldev/latvian/mods/kubejs/event/IEventHandler;onEvent(Ldev/latvian/mods/kubejs/event/EventJS;)Ljava/lang/Object;"
        )
    )
    private Object gtlmodular$beforeLateRecipeRemovals(
        IEventHandler handler,
        EventJS event,
        Operation<Object> original,
        @Local(index = 3) EventHandlerContainer current
    ) {
        // The removed script ran before these two final removal callbacks.
        if (
            event instanceof RecipesEventJS recipes &&
                (current.source.endsWith("stellar_vortex_retirement.js") ||
                    current.source.endsWith("echo_shard_recipe_unification.js"))
        ) {
            KjsCircuitSubstitution.apply(recipes);
        }
        return original.call(handler, event);
    }
}
