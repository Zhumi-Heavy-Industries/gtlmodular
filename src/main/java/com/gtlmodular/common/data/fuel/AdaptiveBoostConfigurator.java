package com.gtlmodular.common.data.fuel;

import com.gregtechceu.gtceu.api.gui.fancy.IFancyConfigurator;
import com.lowdragmc.lowdraglib.gui.texture.GuiTextureGroup;
import com.lowdragmc.lowdraglib.gui.texture.IGuiTexture;
import com.lowdragmc.lowdraglib.gui.texture.ResourceTexture;
import com.lowdragmc.lowdraglib.gui.widget.LabelWidget;
import com.lowdragmc.lowdraglib.gui.widget.SlotWidget;
import com.lowdragmc.lowdraglib.gui.widget.Widget;
import com.lowdragmc.lowdraglib.gui.widget.WidgetGroup;
import com.lowdragmc.lowdraglib.misc.ItemStackTransfer;
import net.minecraft.network.chat.Component;

/**
 * 自适配电网终端的附加配置页：两张槽位分别放普通加速仓 / 超频仓样品，
 * 终端从样品 id 解析档位并下发给所有已绑定的自适配舱。
 *
 * <p>不替换上游的 {@code NetHatchInvFancyConfigurator}，而是单独追加一页，
 * 这样上游 0.1.9 / 0.1.10 的 5 槽界面都不受影响。
 */
public final class AdaptiveBoostConfigurator implements IFancyConfigurator {

    private final ItemStackTransfer accelerateSlot;
    private final ItemStackTransfer overclockSlot;
    private final ItemStackTransfer parallelSlot;
    private final ItemStackTransfer threadSlot;

    public AdaptiveBoostConfigurator(ItemStackTransfer accelerateSlot, ItemStackTransfer overclockSlot,
                                     ItemStackTransfer parallelSlot, ItemStackTransfer threadSlot) {
        this.accelerateSlot = accelerateSlot;
        this.overclockSlot = overclockSlot;
        this.parallelSlot = parallelSlot;
        this.threadSlot = threadSlot;
    }

    @Override
    public Component getTitle() {
        return Component.translatable("gtlmodular.adaptive_hatch.gui.title");
    }

    @Override
    public IGuiTexture getIcon() {
        return new GuiTextureGroup(new IGuiTexture[]{new ResourceTexture("gtceu:textures/gui/widget/energy_bar_overlay.png")});
    }

    @Override
    public Widget createConfigurator() {
        WidgetGroup group = new WidgetGroup(0, 0, 82, 76);
        group.addWidget(new LabelWidget(9, 8, "gtlmodular.adaptive_hatch.gui.accelerate"));
        group.addWidget(new SlotWidget(accelerateSlot, 0, 8, 24, true, true));
        group.addWidget(new LabelWidget(47, 8, "gtlmodular.adaptive_hatch.gui.overclock"));
        group.addWidget(new SlotWidget(overclockSlot, 0, 46, 24, true, true));
        group.addWidget(new LabelWidget(9, 42, "gtlmodular.adaptive_hatch.gui.parallel"));
        group.addWidget(new SlotWidget(parallelSlot, 0, 8, 58, true, true));
        group.addWidget(new LabelWidget(47, 42, "gtlmodular.adaptive_hatch.gui.thread"));
        group.addWidget(new SlotWidget(threadSlot, 0, 46, 58, true, true));
        return group;
    }
}
