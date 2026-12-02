package com.gtlmodular.mixin.eco;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

import cn.dancingsnow.neoecoae.blocks.computation.ECOComputationSystem;
import com.gtlmodular.common.item.RemoteTerminalGuard;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = ECOComputationSystem.class, remap = false)
public abstract class EcoComputationSystemMixin {

    @Inject(method = "isPlayerCloseEnough", at = @At("HEAD"), cancellable = true, remap = false)
    private static void gtlmodular$allowRemoteHost(
        Level level, BlockPos pos, Player player, CallbackInfoReturnable<Boolean> cir
    ) {
        if (RemoteTerminalGuard.hasTerminal(player)) {
            cir.setReturnValue(true);
        }
    }
}
