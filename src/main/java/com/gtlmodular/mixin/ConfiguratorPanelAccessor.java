package com.gtlmodular.mixin;

import com.gregtechceu.gtceu.api.gui.fancy.ConfiguratorPanel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.List;

/** 读取 / 移除配置页签（ADD 机器配置页的实时显隐需要）。 */
@Mixin(value = ConfiguratorPanel.class, remap = false)
public interface ConfiguratorPanelAccessor {

    @Accessor("tabs")
    List<ConfiguratorPanel.Tab> gtlmodular$tabs();

    @Accessor("expanded")
    ConfiguratorPanel.Tab gtlmodular$expanded();
}
