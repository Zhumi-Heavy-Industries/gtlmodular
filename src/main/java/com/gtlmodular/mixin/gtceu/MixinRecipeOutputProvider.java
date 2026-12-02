package com.gtlmodular.mixin.gtceu;

import com.gregtechceu.gtceu.api.machine.trait.RecipeLogic;
import com.gregtechceu.gtceu.integration.jade.provider.RecipeOutputProvider;

import net.minecraft.nbt.CompoundTag;

import com.gtlmodular.common.machine.engine.ThreadedJadeOutputs;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = RecipeOutputProvider.class, remap = false)
public abstract class MixinRecipeOutputProvider {

    @Inject(
        method = "write(Lnet/minecraft/nbt/CompoundTag;Lcom/gregtechceu/gtceu/api/machine/trait/RecipeLogic;)V",
        at = @At("TAIL"),
        remap = false
    )
    private void gtlmodular$sumThreadOutputs(
        CompoundTag data, RecipeLogic recipeLogic, CallbackInfo ci
    ) {
        ThreadedJadeOutputs.rewrite(data, recipeLogic);
    }
}
