package com.gtlmodular.mixin;

import com.lowdragmc.lowdraglib.gui.widget.ComponentPanelWidget;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

import java.util.List;

/** 暴露终端状态面板的文本列表与重排方法，用于追加两行增益仓状态。 */
@Mixin(ComponentPanelWidget.class)
public interface ComponentPanelWidgetAccessor {

    @Accessor("lastText")
    List<Component> gtlmodular$getLastText();

    @Invoker("formatDisplayText")
    void gtlmodular$formatDisplayText();

    @Invoker("updateComponentTextSize")
    void gtlmodular$updateComponentTextSize();
}
