package com.gtlmodular.mixin.gtceu;

import com.gregtechceu.gtceu.api.machine.MultiblockMachineDefinition;
import com.gregtechceu.gtceu.api.pattern.BlockPattern;

import net.minecraft.resources.ResourceLocation;

import com.google.common.base.Suppliers;
import com.gtlmodular.common.data.stellar.StellarForgeStructures;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import java.util.function.Supplier;

@Mixin(value = MultiblockMachineDefinition.class, remap = false)
public abstract class StellarForgePatternMixin {

    @ModifyVariable(method = "setPatternFactory", at = @At("HEAD"), argsOnly = true, remap = false)
    private Supplier<BlockPattern> gtlmodular$replaceStellarForgePattern(
        Supplier<BlockPattern> original
    ) {
        MultiblockMachineDefinition definition = (MultiblockMachineDefinition) (Object) this;
        ResourceLocation id = definition.getId();
        if (id == null || !"gtceu".equals(id.getNamespace()) || !"stellar_forge".equals(id.getPath())) {
            return original;
        }

        return Suppliers.memoize(() -> StellarForgeStructures.build(definition));
    }
}
