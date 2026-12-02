package com.gtlmodular.mixin.gtceu;

import com.gregtechceu.gtceu.api.machine.fancyconfigurator.MachineModeFancyConfigurator;

import net.minecraft.network.chat.Component;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;

@Mixin(value = MachineModeFancyConfigurator.class, remap = false)
public abstract class MachineModeTooltipMixin {

    @Inject(method = "getTabTooltips", at = @At("RETURN"), cancellable = true, remap = false)
    private void gtlmodular$translateMachineModeTooltip(
        CallbackInfoReturnable<List<Component>> callback
    ) {
        callback.setReturnValue(
            List.of(Component.translatable("gtlmodular.gui.machine_mode.tooltip"))
        );
    }
}
