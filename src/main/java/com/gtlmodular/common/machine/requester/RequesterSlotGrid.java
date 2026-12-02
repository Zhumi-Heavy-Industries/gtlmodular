package com.gtlmodular.common.machine.requester;

import com.lowdragmc.lowdraglib.gui.widget.WidgetGroup;

public class RequesterSlotGrid extends WidgetGroup {

    private static final int CELL = RequesterMachine.SLOT_SIZE;
    private static final int COLUMN_PITCH = CELL;
    private static final int ROW_PITCH = RequesterMachine.SLOT_HEIGHT + 2;

    public static int width() {
        return RequesterMachine.COLUMNS * COLUMN_PITCH;
    }

    public static int height() {
        return RequesterMachine.ROWS * ROW_PITCH - 2;
    }

    private final RequesterMachine machine;
    private final RequesterSlotWidget[] widgets = new RequesterSlotWidget[RequesterMachine.SLOT_COUNT];
    private RequesterAmountBox amountBox;
    private int shownPage = -1;

    public RequesterSlotGrid(RequesterMachine machine, int x, int y) {
        super(x, y, width(), height());
        this.machine = machine;

        for (int page = 0; page < RequesterMachine.PAGES; page++) {
            for (int row = 0; row < RequesterMachine.ROWS; row++) {
                for (int col = 0; col < RequesterMachine.COLUMNS; col++) {
                    int globalIndex = page * RequesterMachine.PAGE_SIZE + row * RequesterMachine.COLUMNS + col;
                    RequesterSlotWidget widget = new RequesterSlotWidget(
                        machine, globalIndex, col * COLUMN_PITCH, row * ROW_PITCH
                    );
                    widget.attachGrid(this);
                    widgets[globalIndex] = widget;
                    addWidget(widget);
                }
            }
        }
        applyPageVisibility();
    }

    public void attachAmountBox(RequesterAmountBox amountBox) {
        this.amountBox = amountBox;
    }

    public void enableAmount(int globalIndex) {
        if (amountBox == null) return;
        if (globalIndex < 0 || globalIndex >= RequesterMachine.SLOT_COUNT) return;
        amountBox.openFor(globalIndex);
    }

    public void disableAmount() {
        if (amountBox != null) amountBox.close();
    }

    public boolean isAmountEditingEnabled() {
        return amountBox != null;
    }

    public int editingIndex() {
        return amountBox == null ? -1 : amountBox.editingIndex();
    }

    public int getSlotIndex(int visibleIndex) {
        return (machine.getPage() - 1) * RequesterMachine.PAGE_SIZE + visibleIndex;
    }

    public RequesterSlotWidget widgetAt(int globalIndex) {
        if (globalIndex < 0 || globalIndex >= widgets.length) return null;
        return widgets[globalIndex];
    }

    public RequesterSlot snapshotOf(int globalIndex) {
        RequesterSlotWidget widget = widgetAt(globalIndex);
        return widget == null ? null : widget.displayedSlot();
    }

    public int clientSelectedIndex() {
        int from = (machine.getPage() - 1) * RequesterMachine.PAGE_SIZE;
        int to = from + RequesterMachine.PAGE_SIZE;
        for (int i = from; i < to && i < widgets.length; i++) {
            RequesterSlotWidget widget = widgets[i];
            if (widget != null && widget.isClientSelected()) return i;
        }
        return -1;
    }

    private void applyPageVisibility() {
        int page = machine.getPage();
        if (page == shownPage) return;
        shownPage = page;
        // 否则弹层会停在上一页的某个行列位置上，编辑的却是新一页的格子。
        disableAmount();
        int visibleFrom = (page - 1) * RequesterMachine.PAGE_SIZE;
        int visibleTo = visibleFrom + RequesterMachine.PAGE_SIZE;
        for (int i = 0; i < widgets.length; i++) {
            boolean visible = i >= visibleFrom && i < visibleTo;
            RequesterSlotWidget widget = widgets[i];
            if (widget != null) {
                widget.setVisible(visible);
                widget.setActive(visible);
            }
        }
    }

    @Override
    public void detectAndSendChanges() {
        super.detectAndSendChanges();
        applyPageVisibility();
    }

    @Override
    public void updateScreen() {
        super.updateScreen();
        applyPageVisibility();
    }

    @Override
    public void initWidget() {
        super.initWidget();
        shownPage = -1;
        applyPageVisibility();
    }
}
