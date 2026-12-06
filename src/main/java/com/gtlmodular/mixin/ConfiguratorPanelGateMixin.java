package com.gtlmodular.mixin;

import com.gregtechceu.gtceu.api.gui.fancy.ConfiguratorPanel;
import com.gtlmodular.common.mode.AddModePanelGate;
import net.minecraft.client.gui.GuiGraphics;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 面板每帧绘制前同步「GTLADD 机器配置」页：拆/装线程仓无需重开界面。 */
@Mixin(value = ConfiguratorPanel.class, remap = false)
public abstract class ConfiguratorPanelGateMixin {

    @Inject(method = "drawWidgetsBackground", at = @At("HEAD"), remap = false)
    private void gtlmodular$syncThreadGate(GuiGraphics graphics, int mouseX, int mouseY, float partialTick,
                                           CallbackInfo ci) {
        try {
            AddModePanelGate.sync((ConfiguratorPanel) (Object) this);
        } catch (RuntimeException | LinkageError ignored) {
            // 界面修补不能影响正常绘制
        }
    }
}
