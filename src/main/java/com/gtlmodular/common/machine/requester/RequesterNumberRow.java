package com.gtlmodular.common.machine.requester;

import com.gregtechceu.gtceu.api.gui.GuiTextures;

import com.lowdragmc.lowdraglib.gui.widget.ImageWidget;
import com.lowdragmc.lowdraglib.gui.widget.LabelWidget;
import com.lowdragmc.lowdraglib.gui.widget.TextFieldWidget;
import com.lowdragmc.lowdraglib.gui.widget.WidgetGroup;

import java.util.function.Consumer;
import java.util.function.IntSupplier;
import java.util.function.LongSupplier;

public class RequesterNumberRow extends WidgetGroup {

    private static final int HEIGHT = 14;

    public RequesterNumberRow(
        int x,
        int y,
        int width,
        String label,
        IntSupplier getter,
        Consumer<Long> setter
    ) {
        super(x, y, width, HEIGHT);
        addWidget(new LabelWidget(0, 3, label));
        int fieldX = 46;
        int fieldWidth = width - fieldX;
        addWidget(new ImageWidget(fieldX, 0, fieldWidth, 12, GuiTextures.DISPLAY));
        addWidget(
            new TextFieldWidget(
                fieldX + 2,
                1,
                fieldWidth - 4,
                10,
                () -> RequesterNumbers.display(getter.getAsInt()),
                raw -> {
                    long parsed = RequesterNumbers.parse(raw);
                    if (parsed >= 0L) {
                        setter.accept(parsed);
                    }
                }
            )
                .setMaxStringLength(20)
                .setBordered(false)
        );
    }

    public static class LongRow extends WidgetGroup {

        public LongRow(
            int x,
            int y,
            int width,
            String label,
            LongSupplier getter,
            Consumer<Long> setter
        ) {
            super(x, y, width, HEIGHT);
            addWidget(new LabelWidget(0, 3, label));
            int fieldX = 46;
            int fieldWidth = width - fieldX;
            addWidget(new ImageWidget(fieldX, 0, fieldWidth, 12, GuiTextures.DISPLAY));
            addWidget(
                new TextFieldWidget(
                    fieldX + 2,
                    1,
                    fieldWidth - 4,
                    10,
                    () -> RequesterNumbers.display(getter.getAsLong()),
                    raw -> {
                        long parsed = RequesterNumbers.parse(raw);
                        if (parsed >= 0L) {
                            setter.accept(parsed);
                        }
                    }
                )
                    .setMaxStringLength(20)
                    .setBordered(false)
            );
        }
    }
}
