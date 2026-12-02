package com.gtlmodular.mixin.eco;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;

import cn.dancingsnow.neoecoae.platform.ui.runtime.gui.factory.BlockUIMenuType;
import com.gtlmodular.common.item.RemoteTerminalGuard;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(
    value = BlockUIMenuType.BlockUIHolder.class,
    remap = false
)
public abstract class EcoBlockUIHolderMixin {

    @Shadow
    @Final
    public Player player;

    @Shadow
    @Final
    public BlockPos pos;

    @Inject(method = "isInvalid", at = @At("HEAD"), cancellable = true, remap = false)
    private void gtlmodular$allowRemoteTerminal(CallbackInfoReturnable<Boolean> cir) {
        if (RemoteTerminalGuard.hasTerminal(this.player)) {
            cir.setReturnValue(false);
        }
    }
}
