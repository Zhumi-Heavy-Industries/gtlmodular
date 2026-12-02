package com.gtlmodular.common.machine.requester;

import com.gregtechceu.gtceu.api.gui.GuiTextures;
import com.gregtechceu.gtceu.integration.ae2.utils.AEUtil;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.GenericStack;
import com.lowdragmc.lowdraglib.LDLib;
import com.lowdragmc.lowdraglib.gui.ingredient.IGhostIngredientTarget;
import com.lowdragmc.lowdraglib.gui.ingredient.Target;
import com.lowdragmc.lowdraglib.gui.util.DrawerHelper;
import com.lowdragmc.lowdraglib.gui.util.TextFormattingUtil;
import com.lowdragmc.lowdraglib.gui.widget.PhantomFluidWidget;
import com.lowdragmc.lowdraglib.gui.widget.Widget;
import com.lowdragmc.lowdraglib.side.fluid.FluidStack;
import com.lowdragmc.lowdraglib.side.fluid.FluidTransferHelper;
import com.lowdragmc.lowdraglib.utils.Position;
import com.lowdragmc.lowdraglib.utils.Size;
import mezz.jei.api.ingredients.ITypedIngredient;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class RequesterSlotWidget extends Widget implements IGhostIngredientTarget {

    private static final int ACTION_SET_ITEM = 1;
    private static final int ACTION_SET_FLUID = 2;
    private static final int ACTION_CLEAR = 3;
    private static final int ACTION_SELECT = 4;
    private static final int ACTION_WHEEL = 5;
    private static final int UPDATE_SLOT = 100;

    private static final int CELL = RequesterMachine.SLOT_SIZE;

    private final RequesterMachine machine;
    private final int index;

    private RequesterSlot clientSlot = RequesterSlot.EMPTY;

    /** 服务端用：上一次推给客户端的内容，避免每 tick 刷包。 */
    private RequesterSlot lastSent = RequesterSlot.EMPTY;

    private boolean lastSentSelected;

    public RequesterSlotWidget(RequesterMachine machine, int index, int x, int y) {
        super(new Position(x, y), new Size(CELL, RequesterMachine.SLOT_HEIGHT));
        this.machine = machine;
        this.index = index;
    }

    private RequesterSlot displaySlot() {
        return isRemote() ? clientSlot : machine.slot(index);
    }

    public RequesterSlot displayedSlot() {
        return displaySlot();
    }

    public int slotIndex() {
        return index;
    }

    private boolean isSelected() {
        if (isRemote()) {
            // 客户端：选中态也是服务端字段，走 widget 自己的同步，避免主界面重建
            return clientSelected;
        }
        return machine.getSelectedSlot() == index;
    }

    public boolean isClientSelected() {
        return isRemote() ? clientSelected : machine.getSelectedSlot() == index;
    }

    private boolean clientSelected;
    private RequesterSlotGrid grid;

    @OnlyIn(Dist.CLIENT)
    @Override
    public void drawInBackground(
        @NotNull GuiGraphics graphics, int mouseX, int mouseY, float partialTicks
    ) {
        super.drawInBackground(graphics, mouseX, mouseY, partialTicks);
        Position pos = getPosition();
        RequesterSlot slot = displaySlot();
        boolean fluid = slot.key() instanceof AEFluidKey;

        if (slot.isEmpty()) {
            GuiTextures.SLOT_DARK.draw(graphics, mouseX, mouseY, pos.x, pos.y, CELL, CELL);
            GuiTextures.CONFIG_ARROW_DARK.draw(graphics, mouseX, mouseY, pos.x, pos.y, CELL, CELL);
        } else if (fluid) {
            GuiTextures.FLUID_SLOT.draw(graphics, mouseX, mouseY, pos.x, pos.y, CELL, CELL);
            GuiTextures.CONFIG_ARROW.draw(graphics, mouseX, mouseY, pos.x, pos.y, CELL, CELL);
        } else {
            GuiTextures.SLOT.draw(graphics, mouseX, mouseY, pos.x, pos.y, CELL, CELL);
            GuiTextures.CONFIG_ARROW.draw(graphics, mouseX, mouseY, pos.x, pos.y, CELL, CELL);
        }
        if (isSelected()) {
            GuiTextures.SELECT_BOX.draw(graphics, mouseX, mouseY, pos.x, pos.y, CELL, CELL);
        }

        GuiTextures.SLOT_DARK.draw(graphics, mouseX, mouseY, pos.x, pos.y + CELL, CELL, CELL);

        AEKey key = slot.key();
        if (key != null) {
            drawKey(graphics, key, pos.x + 1, pos.y + 1, slot.target());
            drawKey(graphics, key, pos.x + 1, pos.y + CELL + 1, slot.stock());

            char status = machine.slotStatusAt(index);
            if (status != RequesterMachine.STATUS_IDLE) {
                String mark = statusMark(status);
                if (!mark.isEmpty()) {
                    DrawerHelper.drawStringSized(
                        graphics,
                        mark,
                        pos.x + 1,
                        pos.y + 1,
                        statusColor(status),
                        true,
                        0.5F,
                        false
                    );
                }
            }
            if (slot.target() > 0) {
                DrawerHelper.drawStringFixedCorner(
                    graphics,
                    compact(slot.target()),
                    pos.x + CELL - 1,
                    pos.y + CELL - 1,
                    0xFFFFFF,
                    true,
                    0.5F
                );
            }
            if (slot.stock() > 0) {
                DrawerHelper.drawStringFixedCorner(
                    graphics,
                    compact(slot.stock()),
                    pos.x + CELL - 1,
                    pos.y + CELL * 2 - 1,
                    0xFFFFFF,
                    true,
                    0.5F
                );
            }
            if (fluid) {
                DrawerHelper.drawStringSized(
                    graphics, "L", pos.x + 1, pos.y + CELL + 1, 0x66CCFF, true, 0.5F, false
                );
            }
        }
    }

    @OnlyIn(Dist.CLIENT)
    private static String compact(long amount) {
        return TextFormattingUtil.formatLongToCompactString(amount, 4);
    }

    @OnlyIn(Dist.CLIENT)
    private static void drawKey(GuiGraphics graphics, AEKey key, int x, int y, long amount) {
        if (key instanceof AEItemKey itemKey) {
            ItemStack stack = itemKey.toStack(1);
            DrawerHelper.drawItemStack(graphics, stack, x, y, -1, null);
        } else if (key instanceof AEFluidKey fluidKey) {
            long shown = Math.max(1L, amount);
            FluidStack fluidStack = FluidStack.create(fluidKey.getFluid(), shown, fluidKey.getTag());
            DrawerHelper.drawFluidForGui(graphics, fluidStack, shown, x, y, 16, 16);
        }
    }

    private static String statusMark(char status) {
        return switch (status) {
            case RequesterMachine.STATUS_IN_FLIGHT -> "…";
            case RequesterMachine.STATUS_ORDERING -> "*";
            case RequesterMachine.STATUS_BLOCKED -> "!";
            case RequesterMachine.STATUS_IMPOSSIBLE -> "×";
            case RequesterMachine.STATUS_OFFLINE -> "-";
            default -> "";
        };
    }

    private static int statusColor(char status) {
        return switch (status) {
            case RequesterMachine.STATUS_IN_FLIGHT -> 0x55AAFF;
            case RequesterMachine.STATUS_ORDERING -> 0xFFD700;
            case RequesterMachine.STATUS_BLOCKED -> 0xFFAA00;
            case RequesterMachine.STATUS_IMPOSSIBLE -> 0xFF5555;
            case RequesterMachine.STATUS_OFFLINE -> 0x888888;
            default -> 0xFFFFFF;
        };
    }

    @OnlyIn(Dist.CLIENT)
    @Override
    public void drawInForeground(
        @NotNull GuiGraphics graphics, int mouseX, int mouseY, float partialTicks
    ) {
        super.drawInForeground(graphics, mouseX, mouseY, partialTicks);
        if (!isMouseOverElement(mouseX, mouseY)) return;
        RequesterSlot slot = displaySlot();
        boolean fluid = slot.key() instanceof AEFluidKey;
        List<Component> lines = new ArrayList<>();
        if (slot.isEmpty()) {
            lines.add(slotText("drag").copy().withStyle(ChatFormatting.GRAY));
        } else {
            Component name = slot.key().getDisplayName();
            lines.add(fluid ? slotText("fluid", name) : name);
            String target = RequesterNumbers.displayFor(slot.target(), fluid);
            lines.add(
                slotText(
                    "target",
                    fluid ? target + " mB" : slotText("target_exact", target, slot.target())
                )
            );
            lines.add(slotText("stock", RequesterNumbers.displayFor(slot.stock(), fluid)));
            long batch = slot.effectiveBatch(
                fluid ? machine.getDefaultFluidBatch() : machine.getDefaultItemBatch()
            );
            String batchAmount = RequesterNumbers.displayFor(batch, fluid);
            lines.add(
                slotText(
                    "batch",
                    slot.batch() > 0L ? batchAmount : slotText("batch_default", batchAmount)
                )
            );
            lines.add(slotText("status", statusName(machine.slotStatusAt(index))));
            lines.add(slotText("edit"));
            lines.add(slotText("scroll"));
            lines.add(slotText("scale"));
        }
        lines.add(slotText("clear"));
        graphics.renderTooltip(
            Minecraft.getInstance().font, lines, Optional.empty(), mouseX, mouseY
        );
    }

    private static Component slotText(String key, Object... args) {
        return Component.translatable("gtlmodular.requester.slot." + key, args);
    }

    private static Component statusName(char status) {
        return slotText(
            switch (status) {
                case RequesterMachine.STATUS_IN_FLIGHT -> "in_flight";
                case RequesterMachine.STATUS_ORDERING -> "ordering";
                case RequesterMachine.STATUS_BLOCKED -> "blocked";
                case RequesterMachine.STATUS_IMPOSSIBLE -> "impossible";
                case RequesterMachine.STATUS_OFFLINE -> "offline";
                default -> "filled";
            }
        );
    }

    @OnlyIn(Dist.CLIENT)
    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (!isMouseOverElement(mouseX, mouseY)) return false;
        Position pos = getPosition();
        boolean overConfig = isMouseOver(pos.x, pos.y, CELL, CELL, mouseX, mouseY);
        if (button == 1) {
            writeClientAction(ACTION_CLEAR, buf -> {});
            return true;
        }
        if (button == 0) {
            if (!overConfig) return false;
            if (gui != null) {
                ItemStack held = gui.getModularUIContainer().getCarried();
                if (held != null && !held.isEmpty()) {
                    FluidStack fluid = FluidTransferHelper.getFluidContained(held);
                    if (fluid != null && !fluid.isEmpty()) {
                        writeClientAction(ACTION_SET_FLUID, fluid::writeToBuf);
                    } else {
                        writeClientAction(ACTION_SET_ITEM, buf -> buf.writeItem(held));
                    }
                    return true;
                }
            }
            writeClientAction(ACTION_SELECT, buf -> {});
            if (grid != null) {
                grid.enableAmount(index);
            }
            return true;
        }
        return false;
    }

    @OnlyIn(Dist.CLIENT)
    @Override
    public boolean mouseWheelMove(double mouseX, double mouseY, double wheelDelta) {
        if (wheelDelta == 0.0D || !isMouseOverElement(mouseX, mouseY)) return false;
        Position pos = getPosition();
        if (!isMouseOver(pos.x, pos.y, CELL, CELL, mouseX, mouseY)) return false;
        if (displaySlot().isEmpty()) return false;
        boolean up = wheelDelta > 0.0D;
        boolean ctrl = isCtrlDown();
        writeClientAction(
            ACTION_WHEEL,
            buf -> {
                buf.writeBoolean(up);
                buf.writeBoolean(ctrl);
            }
        );
        return true;
    }

    public void attachGrid(RequesterSlotGrid grid) {
        this.grid = grid;
    }

    @Override
    public void detectAndSendChanges() {
        super.detectAndSendChanges();
        if (isRemote()) return;
        RequesterSlot server = machine.slot(index);
        RequesterSlot snapshot = server.snapshot();
        boolean selected = machine.getSelectedSlot() == index;
        if (!snapshot.equals(lastSent) || selected != lastSentSelected) {
            lastSent = snapshot;
            lastSentSelected = selected;
            clientSlot = snapshot.copy();
            clientSelected = selected;
            writeUpdateInfo(
                UPDATE_SLOT,
                buffer -> {
                    writeSlot(buffer, snapshot);
                    buffer.writeBoolean(selected);
                }
            );
        }
    }

    @OnlyIn(Dist.CLIENT)
    @Override
    public void readUpdateInfo(int id, FriendlyByteBuf buffer) {
        super.readUpdateInfo(id, buffer);
        if (id == UPDATE_SLOT) {
            clientSlot = readSlot(buffer);
            clientSelected = buffer.readBoolean();
        }
    }

    @Override
    public void writeInitialData(FriendlyByteBuf buffer) {
        super.writeInitialData(buffer);
        if (!isRemote()) {
            RequesterSlot snapshot = machine.slot(index).snapshot();
            lastSent = snapshot;
            lastSentSelected = machine.getSelectedSlot() == index;
            writeSlot(buffer, snapshot);
            buffer.writeBoolean(lastSentSelected);
        }
    }

    @OnlyIn(Dist.CLIENT)
    @Override
    public void readInitialData(FriendlyByteBuf buffer) {
        super.readInitialData(buffer);
        clientSlot = readSlot(buffer);
        clientSelected = buffer.readBoolean();
    }

    private static void writeSlot(FriendlyByteBuf buffer, RequesterSlot slot) {
        CompoundTag tag = slot.serializeNBT();
        buffer.writeNbt(tag);
    }

    private static RequesterSlot readSlot(FriendlyByteBuf buffer) {
        CompoundTag tag = buffer.readNbt();
        RequesterSlot slot = new RequesterSlot(null, 0L, 0L);
        if (tag != null) slot.deserializeNBT(tag);
        return slot;
    }

    @Override
    public void handleClientAction(int id, FriendlyByteBuf buffer) {
        super.handleClientAction(id, buffer);
        switch (id) {
            case ACTION_CLEAR -> {
                machine.clearSlot(index);
                if (machine.getSelectedSlot() == index) machine.clearSelectedSlot();
            }
            case ACTION_SET_ITEM -> {
                ItemStack stack = buffer.readItem();
                GenericStack generic = GenericStack.fromItemStack(stack);
                if (generic != null) {
                    machine.acceptStack(index, generic);
                }
            }
            case ACTION_SET_FLUID -> {
                FluidStack fluid = FluidStack.readFromBuf(buffer);
                GenericStack generic = AEUtil.fromFluidStack(fluid);
                if (generic != null) {
                    machine.acceptStack(index, generic);
                }
            }
            case ACTION_SELECT -> machine.setSelectedSlot(index);
            case ACTION_WHEEL -> {
                boolean up = buffer.readBoolean();
                boolean ctrl = buffer.readBoolean();
                RequesterSlot slot = machine.slot(index);
                if (!slot.isEmpty()) {
                    long cur = slot.target();
                    long next;
                    if (ctrl) {
                        next = up ? (cur > RequesterSlot.MAX_AMOUNT / 2L ? RequesterSlot.MAX_AMOUNT : cur * 2L) :
                            cur / 2L;
                    } else {
                        next = up ? cur + 1L : cur - 1L;
                    }
                    machine.setSlotTarget(
                        index, Math.max(0L, Math.min(next, RequesterSlot.MAX_AMOUNT))
                    );
                }
            }
            default -> {}
        }
    }

    @OnlyIn(Dist.CLIENT)
    @Override
    public List<Target> getPhantomTargets(Object ingredient) {
        List<Target> targets = new ArrayList<>(2);

        ItemStack item = convertToItemStack(ingredient);
        if (item != null) {
            Rect2i area = configBox();
            targets.add(
                new Target() {

                    @NotNull
                    @Override
                    public Rect2i getArea() {
                        return area;
                    }

                    @Override
                    public void accept(@NotNull Object accepted) {
                        ItemStack stack = convertToItemStack(accepted);
                        if (stack != null) {
                            acceptItem(stack);
                        }
                    }
                }
            );
        }

        FluidStack fluid = convertToFluidStack(ingredient);
        if (fluid != null) {
            Rect2i area = configBox();
            targets.add(
                new Target() {

                    @NotNull
                    @Override
                    public Rect2i getArea() {
                        return area;
                    }

                    @Override
                    public void accept(@NotNull Object accepted) {
                        FluidStack stack = convertToFluidStack(accepted);
                        if (stack != null) {
                            acceptFluid(stack);
                        }
                    }
                }
            );
        }
        return targets;
    }

    @OnlyIn(Dist.CLIENT)
    private Rect2i configBox() {
        Rect2i box = toRectangleBox();
        return new Rect2i(box.getX(), box.getY(), box.getWidth(), CELL);
    }

    @OnlyIn(Dist.CLIENT)
    private static ItemStack convertToItemStack(Object ingredient) {
        if (ingredient instanceof ItemStack stack) {
            return stack.isEmpty() ? null : stack;
        }
        if (LDLib.isJeiLoaded() && ingredient instanceof ITypedIngredient<?> typed) {
            if (typed.getIngredient() instanceof net.minecraftforge.fluids.FluidStack) return null;
            ItemStack stack = typed.getItemStack().orElse(ItemStack.EMPTY);
            return stack.isEmpty() ? null : stack;
        }
        return null;
    }

    @OnlyIn(Dist.CLIENT)
    private static FluidStack convertToFluidStack(Object ingredient) {
        Object raw = unwrapFluidIngredient(ingredient);

        if (raw instanceof FluidStack ldlFluid) {
            return ldlFluid.isEmpty() ? null : ldlFluid.copy();
        }
        if (raw instanceof net.minecraftforge.fluids.FluidStack forgeFluid) {
            if (forgeFluid.isEmpty()) return null;
            return FluidStack.create(
                forgeFluid.getFluid(),
                Math.max(1, forgeFluid.getAmount()),
                forgeFluid.getTag()
            );
        }
        FluidStack drained = PhantomFluidWidget.drainFrom(raw == null ? ingredient : raw);
        return drained == null || drained.isEmpty() ? null : drained;
    }

    @OnlyIn(Dist.CLIENT)
    private static Object unwrapFluidIngredient(Object ingredient) {
        if (LDLib.isJeiLoaded() && ingredient instanceof ITypedIngredient<?> typed) {
            Object inner = typed.getIngredient();
            if (inner instanceof net.minecraftforge.fluids.FluidStack fluid && !fluid.isEmpty()) {
                return fluid;
            }
            if (inner instanceof FluidStack fluid && !fluid.isEmpty()) {
                return fluid;
            }
            return inner;
        }
        if (ingredient instanceof dev.architectury.fluid.FluidStack archFluid) {
            return FluidStack.create(
                archFluid.getFluid(), Math.max(1, archFluid.getAmount()), archFluid.getTag()
            );
        }
        return ingredient;
    }

    @OnlyIn(Dist.CLIENT)
    private void acceptItem(ItemStack itemStack) {
        writeClientAction(ACTION_SET_ITEM, buf -> buf.writeItem(itemStack));
    }

    @OnlyIn(Dist.CLIENT)
    private void acceptFluid(FluidStack fluidStack) {
        writeClientAction(ACTION_SET_FLUID, fluidStack::writeToBuf);
    }
}
