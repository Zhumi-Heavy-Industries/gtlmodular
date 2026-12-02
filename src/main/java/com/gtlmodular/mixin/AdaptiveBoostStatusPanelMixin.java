package com.gtlmodular.mixin;

import com.gregtechceu.gtceu.api.GTValues;
import com.xingmot.gtmadvancedhatch.api.adaptivenet.ActiveAdaptiveNetStatistics;
import com.xingmot.gtmadvancedhatch.common.machines.adaptivehatch.AdaptiveNetEnergyTerminal;
import net.minecraft.ChatFormatting;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

/**
 * 在自适配终端主页面追加「加速仓 / 超频仓」两行，风格对齐上游并行仓。
 */
@Mixin(targets = "com.xingmot.gtmadvancedhatch.common.machines.adaptivehatch.AdaptiveNetEnergyTerminal$1", remap = false)
public abstract class AdaptiveBoostStatusPanelMixin {

    @Shadow
    @Final
    private AdaptiveNetEnergyTerminal this$0;

    /** 服务端收集已加载数量；统计签名两版一致，可直接调用。 */
    @Inject(method = "detectAndSendChanges", at = @At("TAIL"), remap = false)
    private void gtlmodular$collectBoostStats(CallbackInfo ci) {
        AdaptiveTerminalAccessor acc = (AdaptiveTerminalAccessor) this$0;
        long freq = acc.gtlmodular$getFrequency();
        acc.gtlmodular$setAccelerateStat(ActiveAdaptiveNetStatistics.getNum(
                "energy", freq, acc.gtlmodular$getUuid(), "accelerate_hatch"));
        acc.gtlmodular$setOverclockStat(ActiveAdaptiveNetStatistics.getNum(
                "energy", freq, acc.gtlmodular$getUuid(), "overclock_hatch"));
    }

    @Inject(method = "readUpdateInfo", at = @At("TAIL"), remap = false)
    private void gtlmodular$appendBoostStatus(int id, FriendlyByteBuf buffer, CallbackInfo ci) {
        if (id != 2) {
            return;
        }
        AdaptiveTerminalAccessor acc = (AdaptiveTerminalAccessor) this$0;
        ComponentPanelWidgetAccessor panel = (ComponentPanelWidgetAccessor) (Object) this;
        List<Component> text = panel.gtlmodular$getLastText();

        int accTier = AdaptiveNetTerminalMixin.tierOf(
                acc.gtlmodular$getAccelerateSlot().storage.getStackInSlot(0),
                AdaptiveNetTerminalMixin.ACC_PREFIX);
        int ocTier = AdaptiveNetTerminalMixin.tierOf(
                acc.gtlmodular$getOverclockSlot().storage.getStackInSlot(0),
                AdaptiveNetTerminalMixin.OC_PREFIX);

        text.add(Component.literal("加速仓：")
                .withStyle(ChatFormatting.AQUA)
                .append(Component.literal(accTier == 0 ? "未设置"
                        : GTValues.VNF[Math.min(accTier, GTValues.VNF.length - 1)]
                        + "  最快 " + Math.max(1, 52 - 2 * accTier) + "%")));
        text.add(Component.literal("  -已加载：")
                .withStyle(ChatFormatting.AQUA)
                .append(Component.literal(String.valueOf(acc.gtlmodular$getAccelerateStat()))
                        .withStyle(ChatFormatting.AQUA))
                .append(" 个"));

        text.add(Component.literal("超频仓：")
                .withStyle(ChatFormatting.LIGHT_PURPLE)
                .append(Component.literal(ocTier == 0 ? "未设置"
                        : GTValues.VNF[Math.min(ocTier, GTValues.VNF.length - 1)])));
        text.add(Component.literal("  -已加载：")
                .withStyle(ChatFormatting.LIGHT_PURPLE)
                .append(Component.literal(String.valueOf(acc.gtlmodular$getOverclockStat()))
                        .withStyle(ChatFormatting.AQUA))
                .append(" 个"));

        panel.gtlmodular$formatDisplayText();
        panel.gtlmodular$updateComponentTextSize();
    }
}
