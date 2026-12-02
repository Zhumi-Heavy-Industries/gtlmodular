package com.gtlmodular.common.machine.requester;

import com.gregtechceu.gtceu.api.gui.GuiTextures;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import appeng.api.stacks.AEFluidKey;
import com.lowdragmc.lowdraglib.LDLib;
import com.lowdragmc.lowdraglib.gui.util.DrawerHelper;
import com.lowdragmc.lowdraglib.gui.widget.ImageWidget;
import com.lowdragmc.lowdraglib.gui.widget.TextFieldWidget;
import com.lowdragmc.lowdraglib.gui.widget.WidgetGroup;
import com.lowdragmc.lowdraglib.utils.Position;
import com.lowdragmc.lowdraglib.utils.Size;
import org.jetbrains.annotations.NotNull;

public class RequesterAmountBox extends WidgetGroup {

    public static final int WIDTH = 74;
    public static final int HEIGHT = 42;

    private static final int PAD = 3;
    private static final int LABEL_W = 15;
    private static final int FIELD_X = PAD + LABEL_W;
    private static final int FIELD_W = WIDTH - FIELD_X - PAD;
    private static final int FIELD_H = 14;
    private static final int ROW_TARGET = 2;
    private static final int ROW_BATCH = 23;

    private static final int COLUMN_PITCH = RequesterMachine.SLOT_SIZE;
    private static final int ROW_PITCH = RequesterMachine.SLOT_HEIGHT + 2;

    private final RequesterMachine machine;
    private final int gridX;
    private final int gridY;
    private RequesterSlotGrid grid;

    private int index = -1;

    private final TextFieldWidget targetField;
    private final TextFieldWidget batchField;

    public RequesterAmountBox(RequesterMachine machine, int gridX, int gridY) {
        super(new Position(gridX, gridY), new Size(WIDTH, HEIGHT));
        this.machine = machine;
        this.gridX = gridX;
        this.gridY = gridY;
        setBackground(GuiTextures.BACKGROUND);

        addWidget(new ImageWidget(FIELD_X, ROW_TARGET, FIELD_W, FIELD_H, GuiTextures.DISPLAY));
        this.targetField = createField(FIELD_X + 2, ROW_TARGET + 1, FIELD_W - 4, FIELD_H - 2, true);
        addWidget(targetField);

        addWidget(new ImageWidget(FIELD_X, ROW_BATCH, FIELD_W, FIELD_H, GuiTextures.DISPLAY));
        this.batchField = createField(FIELD_X + 2, ROW_BATCH + 1, FIELD_W - 4, FIELD_H - 2, false);
        addWidget(batchField);

        setVisible(false);
        setEditable(false);
    }

    private TextFieldWidget createField(int x, int y, int width, int height, boolean target) {
        return new TextFieldWidget(x, y, width, height, null, raw -> apply(raw, target))
            .setMaxStringLength(20)
            .setBordered(false);
    }

    public void attachGrid(RequesterSlotGrid grid) {
        this.grid = grid;
    }

    public void openFor(int globalIndex) {
        if (globalIndex < 0) {
            close();
            return;
        }
        this.index = globalIndex;
        moveTo(globalIndex);
        setVisible(true);
        setEditable(true);
        if (LDLib.isRemote()) {
            RequesterSlot slot = current();
            if (slot != null && !slot.isEmpty()) {
                targetField.setCurrentString(Long.toString(slot.target()));
                batchField.setCurrentString(slot.batch() > 0L ? Long.toString(slot.batch()) : "");
            }
        }
    }

    public void close() {
        if (index < 0 && !isVisible()) return;
        index = -1;
        setVisible(false);
        setEditable(false);
    }

    public boolean isEditing() {
        return index >= 0 && isVisible();
    }

    public int editingIndex() {
        return index;
    }

    private void setEditable(boolean editable) {
        if (targetField.isActive() != editable) targetField.setActive(editable);
        if (batchField.isActive() != editable) batchField.setActive(editable);
    }

    private void moveTo(int globalIndex) {
        int visible = globalIndex - (machine.getPage() - 1) * RequesterMachine.PAGE_SIZE;
        if (visible < 0 || visible >= RequesterMachine.PAGE_SIZE) visible = 0;
        int col = visible % RequesterMachine.COLUMNS;
        int row = visible / RequesterMachine.COLUMNS;

        int cellX = gridX + col * COLUMN_PITCH;
        int cellY = gridY + row * ROW_PITCH;
        int maxX = gridX + RequesterSlotGrid.width() - WIDTH;
        int maxY = gridY + RequesterSlotGrid.height() - HEIGHT;

        int x = cellX + RequesterMachine.SLOT_SIZE + 1;
        if (x > maxX) x = cellX - WIDTH - 1;
        setSelfPosition(new Position(clamp(x, gridX, maxX), clamp(cellY, gridY, maxY)));
    }

    private static int clamp(int value, int min, int max) {
        if (max < min) return min;
        return Math.max(min, Math.min(value, max));
    }

    private RequesterSlot current() {
        int sel = LDLib.isRemote() ? index : (machine.getSelectedSlot() >= 0 ? machine.getSelectedSlot() : index);
        if (sel < 0) return null;
        return LDLib.isRemote() ? (grid == null ? null : grid.snapshotOf(sel)) : machine.slot(sel);
    }

    private void apply(String raw, boolean target) {
        if (LDLib.isRemote()) return;
        int sel = machine.getSelectedSlot();
        if (sel < 0) return;
        if (machine.slot(sel).isEmpty()) return;
        long parsed = RequesterNumbers.parse(raw);
        if (parsed < 0L) return;
        if (target) {
            machine.setSlotTarget(sel, parsed);
        } else {
            machine.setSlotBatch(sel, parsed);
        }
    }

    @Override
    public void detectAndSendChanges() {
        super.detectAndSendChanges();
        RequesterSlot slot = current();
        if (slot == null || slot.isEmpty()) close();
    }

    @OnlyIn(Dist.CLIENT)
    @Override
    public void drawInBackground(
        @NotNull GuiGraphics graphics, int mouseX, int mouseY, float partialTicks
    ) {
        super.drawInBackground(graphics, mouseX, mouseY, partialTicks);
        if (!isVisible()) return;
        Position pos = getPosition();
        boolean fluid = isFluid();
        DrawerHelper.drawStringSized(
            graphics, "数量", pos.x + PAD, pos.y + ROW_TARGET + 3, 0x404040, false, 0.75F, false
        );
        DrawerHelper.drawStringSized(
            graphics, "并发", pos.x + PAD, pos.y + ROW_BATCH + 3, 0x404040, false, 0.75F, false
        );
        if (fluid) {
            int unitX = pos.x + WIDTH - PAD - 9;
            DrawerHelper.drawStringSized(
                graphics, "mB", unitX, pos.y + ROW_TARGET + 4, 0x808080, false, 0.5F, false
            );
            DrawerHelper.drawStringSized(
                graphics, "mB", unitX, pos.y + ROW_BATCH + 4, 0x808080, false, 0.5F, false
            );
        }
    }

    private boolean isFluid() {
        RequesterSlot slot = current();
        return slot != null && slot.key() instanceof AEFluidKey;
    }
}
