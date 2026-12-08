package com.gtlmodular.mixin;

import com.gregtechceu.gtceu.api.gui.fancy.FancyMachineUIWidget;
import com.gtlmodular.common.mode.AddModePanelSupport;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.gregtechceu.gtceu.api.gui.fancy.ConfiguratorPanel;
import com.gregtechceu.gtceu.api.gui.fancy.IFancyUIProvider;

/**
 * 在「机器自己把所有配置页挂完」之后，补挂 / 去掉「GTLADD 机器配置」页。
 *
 * <h2>为什么必须挂在这里</h2>
 * <ul>
 *   <li>{@code FancyMachineUIWidget.setupFancyUI} 先 {@code fancyUI.attachConfigurators(panel)}，
 *       紧接着用 {@code panel.getSize().height} 算 {@code setSelfPosition}。
 *       在这里（attach 之后、算位置之前）补页 ⇒ 面板高度已含新页，位置天然正确，
 *       不会出现「后挂的页签凸出到面板外」。</li>
 *   <li>补在机器自己挂完之后 ⇒ ADD 页排在最后一格（与 ADD 原生机器一致），
 *       不会插到能量/模式/批处理之前。</li>
 *   <li>{@code setupFancyUI} 服务端与客户端都会执行（控件树双端各自创建），
 *       所以两端的页签数量与顺序一致，LDLib 按「第几个控件」寻址的点击/同步才不会错位。</li>
 * </ul>
 *
 * <p>gtlcore 的批处理页（{@code BatchConfiguratorMixin}）用的是同一个注入点，可作参照。
 */
@Mixin(value = FancyMachineUIWidget.class, remap = false)
public abstract class FancyMachineUIAddModeMixin {

    @Shadow
    @Final
    protected ConfiguratorPanel configuratorPanel;

    @Inject(
        method = "setupFancyUI(Lcom/gregtechceu/gtceu/api/gui/fancy/IFancyUIProvider;Z)V",
        at = @At(
            value = "INVOKE",
            target = "Lcom/gregtechceu/gtceu/api/gui/fancy/IFancyUIProvider;attachConfigurators(Lcom/gregtechceu/gtceu/api/gui/fancy/ConfiguratorPanel;)V",
            shift = At.Shift.AFTER
        ),
        remap = false
    )
    private void gtlmodular$ensureAddModePage(IFancyUIProvider page, boolean showInventory, CallbackInfo ci) {
        if (page != null && page == ((FancyMachineUIWidget) (Object) this).getMainPage()) {
            try {
                AddModePanelSupport.ensure(configuratorPanel);
            } catch (RuntimeException | LinkageError ignored) {
                // 界面修补不能影响正常界面构建
            }
        }
    }
}
