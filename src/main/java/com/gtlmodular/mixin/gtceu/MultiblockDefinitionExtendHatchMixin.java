package com.gtlmodular.mixin.gtceu;

import com.gregtechceu.gtceu.api.machine.MultiblockMachineDefinition;
import com.gregtechceu.gtceu.api.pattern.BlockPattern;

import net.minecraft.resources.ResourceLocation;

import com.gtlmodular.common.machine.fuel.ExtendHatchPredicate;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import java.util.function.Supplier;

@Mixin(value = MultiblockMachineDefinition.class, remap = false)
public abstract class MultiblockDefinitionExtendHatchMixin {

    @ModifyVariable(method = "setPatternFactory", at = @At("HEAD"), argsOnly = true, remap = false)
    private Supplier<BlockPattern> gtlmodular$tagExtendHatchBuild(Supplier<BlockPattern> original) {
        if (original == null) {
            return null;
        }
        MultiblockMachineDefinition definition = (MultiblockMachineDefinition) (Object) this;
        ResourceLocation id = definition == null ? null : definition.getId();
        if (!ExtendHatchPredicate.isExtendMachine(id)) {
            return original;
        }
        return () -> ExtendHatchPredicate.buildWithCredential(id, original);
    }
}
