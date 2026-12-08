package com.gtlmodular.mixin.gtmadvancedhatch;

import com.gregtechceu.gtceu.api.gui.fancy.IFancyConfigurator;
import com.gregtechceu.gtceu.api.machine.IMachineBlockEntity;
import com.gregtechceu.gtceu.api.machine.MetaMachine;

import net.minecraft.nbt.CompoundTag;

import com.gtlmodular.common.compat.adaptive.AdaptiveGainTerminalInventory;
import com.gtlmodular.common.compat.adaptive.AdaptiveHatchSlotsConfigurator;
import com.xingmot.gtmadvancedhatch.api.adaptivenet.NetHatchInvFancyConfigurator;
import com.xingmot.gtmadvancedhatch.common.machines.adaptivehatch.AdaptiveNetEnergyTerminal;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.function.Supplier;

@Mixin(value = AdaptiveNetEnergyTerminal.class, remap = false)
public abstract class AdaptiveGainTerminalMixin {

    @Unique
    private AdaptiveGainTerminalInventory gtlmodular$gainHatches;

    @Inject(method = "<init>", at = @At("RETURN"), require = 1)
    private void gtlmodular$createGainInventory(IMachineBlockEntity holder, CallbackInfo ci) {
        gtlmodular$gainHatches = new AdaptiveGainTerminalInventory((MetaMachine) (Object) this);
    }

    @ModifyArg(
        method = "attachConfigurators",
        at = @At(
            value = "INVOKE",
            target = "Lcom/gregtechceu/gtceu/api/gui/fancy/ConfiguratorPanel;attachConfigurators([Lcom/gregtechceu/gtceu/api/gui/fancy/IFancyConfigurator;)V"
        ),
        index = 0,
        require = 1
    )
    private IFancyConfigurator[] gtlmodular$mergeHatchSlots(IFancyConfigurator[] configurators) {
        for (int i = 0; i < configurators.length; i++) {
            if (configurators[i] instanceof NetHatchInvFancyConfigurator hatchSlots) {
                configurators[i] = new AdaptiveHatchSlotsConfigurator(
                    (AdaptiveNetEnergyTerminal) (Object) this, gtlmodular$gainHatches, hatchSlots
                );
            }
        }
        return configurators;
    }

    @Inject(method = "getData", at = @At("RETURN"), cancellable = true, require = 1)
    private void gtlmodular$publishGainTiers(CallbackInfoReturnable<Supplier<? extends CompoundTag>> cir) {
        AdaptiveNetEnergyTerminal terminal = (AdaptiveNetEnergyTerminal) (Object) this;
        if (!terminal.isSlave() && terminal.getFrequency() != 0) {
            CompoundTag data = cir.getReturnValue().get();
            gtlmodular$gainHatches.writeTiers(data);
            cir.setReturnValue(() -> data);
        }
    }

    @Inject(method = "onMachineRemoved", at = @At("HEAD"), require = 1)
    private void gtlmodular$dropGainHatches(CallbackInfo ci) {
        gtlmodular$gainHatches.dropContents();
    }
}
