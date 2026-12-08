package com.gtlmodular.common.compat.adaptive;

import com.gregtechceu.gtceu.api.gui.fancy.IFancyConfigurator;

import net.minecraft.network.chat.Component;

import com.lowdragmc.lowdraglib.gui.texture.IGuiTexture;
import com.lowdragmc.lowdraglib.gui.widget.LabelWidget;
import com.lowdragmc.lowdraglib.gui.widget.SlotWidget;
import com.lowdragmc.lowdraglib.gui.widget.Widget;
import com.lowdragmc.lowdraglib.gui.widget.WidgetGroup;
import com.lowdragmc.lowdraglib.misc.ItemStackTransfer;
import com.xingmot.gtmadvancedhatch.api.adaptivenet.NetHatchInvFancyConfigurator;
import com.xingmot.gtmadvancedhatch.common.machines.adaptivehatch.AdaptiveNetEnergyTerminal;

import java.util.List;

public final class AdaptiveHatchSlotsConfigurator implements IFancyConfigurator {

    private static final List<String> ENERGY_SLOTS = List.of(
        "gtlmodular.adaptive_hatch.energy_output",
        "gtlmodular.adaptive_hatch.energy_input",
        "gtlmodular.adaptive_hatch.laser_output",
        "gtlmodular.adaptive_hatch.laser_input"
    );
    private static final int WIDTH = 132;
    private static final int ROW_HEIGHT = 20;

    private final AdaptiveNetEnergyTerminal terminal;
    private final AdaptiveGainTerminalInventory gainHatches;
    private final NetHatchInvFancyConfigurator original;

    public AdaptiveHatchSlotsConfigurator(
        AdaptiveNetEnergyTerminal terminal,
        AdaptiveGainTerminalInventory gainHatches,
        NetHatchInvFancyConfigurator original
    ) {
        this.terminal = terminal;
        this.gainHatches = gainHatches;
        this.original = original;
    }

    @Override
    public Component getTitle() {
        return Component.translatable("gtlmodular.adaptive_hatch.terminal");
    }

    @Override
    public IGuiTexture getIcon() {
        return original.getIcon();
    }

    @Override
    public List<Component> getTooltips() {
        return List.of(getTitle(), requiredCount());
    }

    @Override
    public Widget createConfigurator() {
        AdaptiveGainHatchKind[] kinds = AdaptiveGainHatchKind.values();
        int parallelRow = ENERGY_SLOTS.size();
        WidgetGroup panel = new WidgetGroup(0, 0, WIDTH, 6 + ROW_HEIGHT * (parallelRow + 1 + kinds.length));
        var energyInventories = terminal.getNetEnergyInventory();
        for (int i = 0; i < parallelRow; i++) {
            addSlot(panel, i, ENERGY_SLOTS.get(i), energyInventories[i].storage, 0);
        }
        addSlot(
            panel, parallelRow, "gtlmodular.adaptive_hatch.parallel", terminal.getNetParallelInventory().storage, 0
        );
        for (AdaptiveGainHatchKind kind : kinds) {
            addSlot(
                panel, parallelRow + 1 + kind.ordinal(), kind.translationKey(), gainHatches.templates(), kind.ordinal()
            );
        }
        return panel;
    }

    private static void addSlot(WidgetGroup panel, int row, String label, ItemStackTransfer inventory, int slot) {
        int y = 4 + row * ROW_HEIGHT;
        // LDLib 1.0.33.b 的 Component 构造器不初始化服务端同步所用的 textSupplier。
        panel.addWidget(new LabelWidget(5, y + 5, label));
        panel.addWidget(
            new SlotWidget(inventory, slot, WIDTH - 23, y, true, true)
                .setBackgroundTexture(SlotWidget.ITEM_SLOT_TEXTURE)
                .setOnAddedTooltips((widget, lines) -> lines.add(requiredCount()))
        );
    }

    private static Component requiredCount() {
        return Component.translatable("gtlmodular.adaptive_hatch.required", AdaptiveGainHatchKind.REQUIRED_COUNT);
    }
}
