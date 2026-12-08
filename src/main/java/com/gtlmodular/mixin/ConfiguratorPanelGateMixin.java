package com.gtlmodular.mixin;

import com.gregtechceu.gtceu.api.gui.fancy.ConfiguratorPanel;
import com.gregtechceu.gtceu.api.gui.fancy.IFancyConfigurator;
import com.gtlmodular.common.mode.AddModePanelSupport;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * 「GTLADD 机器配置」页的挂载闸门 —— <b>只在挂载这一刻决定，不再每帧改页签</b>。
 *
 * <p>为什么不能在客户端每帧增删页签（0.3.640~0.3.642 的做法）：
 * <ul>
 *   <li>LDLib 的控件点击/同步都按“第几个控件”寻址（{@code WidgetGroup#readUpdateInfo} /
 *       {@code handleClientAction} 里的 {@code widgetIndex}）。只在客户端增删页签 ⇒ 两端下标错位
 *       ⇒ 配方最短耗时、模式按钮、批处理开关全部“点了没反应”；</li>
 *   <li>面板高度变了没人重算 {@code setSelfPosition} ⇒ 后挂的页签凸出到面板外；</li>
 *   <li>增强版机器本来由 ADD 自己挂好这一页，被客户端删掉 ⇒ 页签整个消失。</li>
 * </ul>
 *
 * <p>本 Mixin 只负责「拦下不该挂的那一页」（filter）；
 * 补挂由 {@code FancyMachineUIAddModeMixin} 在「机器把自己所有页挂完、面板算尺寸之前」做，
 * 这样 ADD 页才会排在最后一格，且面板高度已含它。
 */
@Mixin(value = ConfiguratorPanel.class, remap = false)
public abstract class ConfiguratorPanelGateMixin {

    @ModifyVariable(method = "attachConfigurators", at = @At("HEAD"), argsOnly = true, remap = false)
    private IFancyConfigurator[] gtlmodular$filterAddModePage(IFancyConfigurator[] configurators) {
        try {
            return AddModePanelSupport.filter((ConfiguratorPanel) (Object) this, configurators);
        } catch (RuntimeException | LinkageError ignored) {
            // 界面修补不能影响正常注册
            return configurators;
        }
    }
}
