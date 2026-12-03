package com.gtlmodular.mixin;

import com.gregtechceu.gtceu.api.GTValues;
import com.gtlmodular.common.machine.fuel.AdaptiveTerminalReflect;
import com.lowdragmc.lowdraglib.gui.widget.ComponentPanelWidget;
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
import java.util.UUID;

/**
 * 在自适配终端主页面追加「加速仓 / 超频仓」两行，风格对齐上游并行仓。
 *
 * <p>字段访问走 {@link AdaptiveTerminalReflect}（反射），不用 Mixin interface accessor——
 * 实测后者在 0.1.10 运行包只织入接口声明、不生成方法实现，会抛 AbstractMethodError。
 */
@Mixin(targets = "com.xingmot.gtmadvancedhatch.common.machines.adaptivehatch.AdaptiveNetEnergyTerminal$1", remap = false)
public abstract class AdaptiveBoostStatusPanelMixin {

    @Shadow
    @Final
    private AdaptiveNetEnergyTerminal this$0;

    /** 服务端收集已加载数量；统计签名两版一致，可直接调用。 */
    @Inject(method = "detectAndSendChanges", at = @At("TAIL"), remap = false)
    private void gtlmodular$collectBoostStats(CallbackInfo ci) {
        long freq = AdaptiveTerminalReflect.frequency(this$0);
        UUID uuid = AdaptiveTerminalReflect.uuid(this$0);
        if (uuid == null) {
            return;
        }
        AdaptiveTerminalReflect.setAccelerateStat(this$0,
                ActiveAdaptiveNetStatistics.getNum("energy", freq, uuid, "accelerate_hatch"));
        AdaptiveTerminalReflect.setOverclockStat(this$0,
                ActiveAdaptiveNetStatistics.getNum("energy", freq, uuid, "overclock_hatch"));
    }

    @Inject(method = "readUpdateInfo", at = @At("TAIL"), remap = false)
    private void gtlmodular$appendBoostStatus(int id, FriendlyByteBuf buffer, CallbackInfo ci) {
        if (id != 2) {
            return;
        }
        ComponentPanelWidget panel = (ComponentPanelWidget) (Object) this;
        List<Component> text = AdaptiveTerminalReflect.lastText(panel);
        if (text == null) {
            return;
        }

        int accTier = AdaptiveNetTerminalMixin.tierOf(
                AdaptiveTerminalReflect.accelerateSample(this$0),
                AdaptiveNetTerminalMixin.ACC_PREFIX);
        int ocTier = AdaptiveNetTerminalMixin.tierOf(
                AdaptiveTerminalReflect.overclockSample(this$0),
                AdaptiveNetTerminalMixin.OC_PREFIX);

        text.add(Component.literal("加速仓：")
                .withStyle(ChatFormatting.AQUA)
                .append(Component.literal(accTier == 0 ? "未设置"
                        : GTValues.VNF[Math.min(accTier, GTValues.VNF.length - 1)]
                        + "  最快 " + Math.max(1, 52 - 2 * accTier) + "%")));
        text.add(Component.literal("  -已加载：")
                .withStyle(ChatFormatting.AQUA)
                .append(Component.literal(String.valueOf(AdaptiveTerminalReflect.accelerateStat(this$0)))
                        .withStyle(ChatFormatting.AQUA))
                .append(" 个"));

        text.add(Component.literal("超频仓：")
                .withStyle(ChatFormatting.LIGHT_PURPLE)
                .append(Component.literal(ocTier == 0 ? "未设置"
                        : GTValues.VNF[Math.min(ocTier, GTValues.VNF.length - 1)])));
        text.add(Component.literal("  -已加载：")
                .withStyle(ChatFormatting.LIGHT_PURPLE)
                .append(Component.literal(String.valueOf(AdaptiveTerminalReflect.overclockStat(this$0)))
                        .withStyle(ChatFormatting.AQUA))
                .append(" 个"));

        AdaptiveTerminalReflect.refresh(panel);
    }
}
