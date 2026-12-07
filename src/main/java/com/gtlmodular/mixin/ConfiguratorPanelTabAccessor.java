package com.gtlmodular.mixin;

import com.gregtechceu.gtceu.api.gui.fancy.ConfiguratorPanel;
import com.gregtechceu.gtceu.api.gui.fancy.IFancyConfigurator;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** 读取页签对应的配置器实例。 */
@Mixin(targets = "com.gregtechceu.gtceu.api.gui.fancy.ConfiguratorPanel$Tab", remap = false)
public interface ConfiguratorPanelTabAccessor {

    @Accessor("configurator")
    IFancyConfigurator gtlmodular$configurator();
}
