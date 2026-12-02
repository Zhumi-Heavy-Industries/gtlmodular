package com.gtlmodular.common.machine.requester;

import com.gregtechceu.gtceu.api.gui.GuiTextures;

import com.lowdragmc.lowdraglib.gui.widget.ButtonWidget;
import com.lowdragmc.lowdraglib.gui.widget.LabelWidget;
import com.lowdragmc.lowdraglib.gui.widget.WidgetGroup;

import java.util.function.Supplier;

public class RequesterPageBar extends WidgetGroup {

    private static final int ARROW = 16;
    private static final int HEIGHT = 18;

    public RequesterPageBar(RequesterMachine machine, int x, int y, int width) {
        super(x, y, width, HEIGHT);

        addWidget(
            new ButtonWidget(
                0,
                1,
                ARROW,
                ARROW,
                GuiTextures.BUTTON_LEFT,
                data -> {
                    if (!data.isRemote) {
                        machine.setPage(machine.getPage() - 1);
                    }
                }
            )
        );
        addWidget(
            new ButtonWidget(
                width - ARROW,
                1,
                ARROW,
                ARROW,
                GuiTextures.BUTTON_RIGHT,
                data -> {
                    if (!data.isRemote) {
                        machine.setPage(machine.getPage() + 1);
                    }
                }
            )
        );
        addWidget(
            new LabelWidget(
                width / 2 - 12,
                5,
                (Supplier<String>) () -> machine.getPage() + " / " + RequesterMachine.PAGES
            )
        );
    }
}
