package com.gtlmodular.common.machine.requester;

import com.gregtechceu.gtceu.api.gui.fancy.FancyMachineUIWidget;
import com.gregtechceu.gtceu.api.machine.IMachineBlockEntity;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.machine.TickableSubscription;
import com.gregtechceu.gtceu.api.machine.feature.IFancyUIMachine;
import com.gregtechceu.gtceu.api.machine.feature.IMachineLife;
import com.gregtechceu.gtceu.integration.ae2.machine.feature.IGridConnectedMachine;
import com.gregtechceu.gtceu.integration.ae2.machine.trait.GridNodeHolder;

import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import appeng.api.networking.IGridNodeListener.State;
import appeng.api.networking.IManagedGridNode;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.GenericStack;
import com.lowdragmc.lowdraglib.gui.modular.ModularUI;
import com.lowdragmc.lowdraglib.gui.widget.LabelWidget;
import com.lowdragmc.lowdraglib.gui.widget.Widget;
import com.lowdragmc.lowdraglib.gui.widget.WidgetGroup;
import com.lowdragmc.lowdraglib.syncdata.annotation.DescSynced;
import com.lowdragmc.lowdraglib.syncdata.annotation.Persisted;
import com.lowdragmc.lowdraglib.syncdata.field.ManagedFieldHolder;

import java.util.EnumSet;
import java.util.function.Supplier;

public class RequesterMachine extends MetaMachine
    implements IFancyUIMachine, IGridConnectedMachine, IMachineLife {

    public static final ManagedFieldHolder MANAGED_FIELD_HOLDER = new ManagedFieldHolder(
        RequesterMachine.class, MetaMachine.MANAGED_FIELD_HOLDER
    );

    @Override
    public ManagedFieldHolder getFieldHolder() {
        return MANAGED_FIELD_HOLDER;
    }

    public static final int ROWS = 2;
    public static final int COLUMNS = 8;
    public static final int PAGE_SIZE = ROWS * COLUMNS;
    public static final int PAGES = 4;
    public static final int SLOT_COUNT = PAGE_SIZE * PAGES;

    public static final int SLOT_SIZE = 18;
    public static final int SLOT_HEIGHT = SLOT_SIZE * 2;

    public static final int GRID_X = 3;
    public static final int GRID_Y = 10;

    public static final int GUI_WIDTH = 150;

    public static final int PAGE_BAR_Y = GRID_Y + RequesterSlotGrid.height() + 3;

    public static final int HINT_Y = 108;

    public static final int GUI_HEIGHT = 122;

    public static final char STATUS_IDLE = '0';
    public static final char STATUS_IN_FLIGHT = '1';
    public static final char STATUS_ORDERING = '2';
    public static final char STATUS_BLOCKED = '3';
    public static final char STATUS_IMPOSSIBLE = '4';
    public static final char STATUS_OFFLINE = '5';

    private static final String TAG_PAGE = "Page";

    @Persisted
    private final RequesterSlots slots = new RequesterSlots(SLOT_COUNT);

    @Persisted
    @DescSynced
    private int defaultItemBatch = 64;

    @Persisted
    @DescSynced
    private int defaultFluidBatch = 1000;

    @Persisted
    @DescSynced
    private int page = 1;

    @Persisted
    @DescSynced
    private int selectedSlot = -1;

    @Persisted
    @DescSynced
    private String slotStatus = zeroStatus();

    @Persisted
    @DescSynced
    private String blockedText = "";

    @DescSynced
    protected boolean isOnline;

    @Persisted
    protected final GridNodeHolder nodeHolder = new GridNodeHolder(this);

    protected final IActionSource actionSource = IActionSource.ofMachine(this);

    /** 下单引擎（future 不可序列化，不持久化）。 */
    private final RequesterOrderEngine engine = new RequesterOrderEngine(this);

    private TickableSubscription tickSubscription;

    public RequesterMachine(IMachineBlockEntity holder) {
        super(holder);
        this.nodeHolder.getMainNode().setExposedOnSides(EnumSet.allOf(Direction.class));
    }

    private static String zeroStatus() {
        StringBuilder sb = new StringBuilder(SLOT_COUNT);
        for (int i = 0; i < SLOT_COUNT; i++) sb.append(STATUS_IDLE);
        return sb.toString();
    }

    public IManagedGridNode getMainNode() {
        return nodeHolder.getMainNode();
    }

    public IActionSource getActionSource() {
        return actionSource;
    }

    @Override
    public void onMainNodeStateChanged(State reason) {
        IGridConnectedMachine.super.onMainNodeStateChanged(reason);
        if (!isRemote()) {
            engine.onNetworkStateChanged(isOnline);
        }
    }

    @Override
    public boolean isOnline() {
        return isOnline;
    }

    @Override
    public void setOnline(boolean online) {
        this.isOnline = online;
    }

    @Override
    public void onMachinePlaced(LivingEntity player, ItemStack stack) {
        if (player instanceof Player p && !p.level().isClientSide()) {
            getMainNode().setOwningPlayer(p);
        }
    }

    @Override
    public void onRotated(Direction oldFacing, Direction newFacing) {
        super.onRotated(oldFacing, newFacing);
        getMainNode().setExposedOnSides(EnumSet.allOf(Direction.class));
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (isRemote()) return;
        updateMEStatus();
        engine.subscribe();
    }

    @Override
    public void onUnload() {
        engine.unsubscribe();
        if (tickSubscription != null) {
            tickSubscription.unsubscribe();
            tickSubscription = null;
        }
        super.onUnload();
    }

    public TickableSubscription subscribeTick(Runnable runnable) {
        tickSubscription = subscribeServerTick(tickSubscription, runnable);
        return tickSubscription;
    }

    public RequesterSlots slots() {
        return slots;
    }

    public RequesterSlot slot(int index) {
        return slots.slot(index);
    }

    public boolean acceptStack(int index, GenericStack stack) {
        return slots.mutate(index, i -> slots.slot(i).accept(stack));
    }

    public boolean clearSlot(int index) {
        return slots.mutate(index, i -> slots.slot(i).setKey(null));
    }

    public boolean setSlotTarget(int index, long target) {
        return slots.mutate(index, i -> slots.slot(i).setTarget(target));
    }

    public boolean setSlotBatch(int index, long batch) {
        return slots.mutate(index, i -> slots.slot(i).setBatch(batch));
    }

    public void setSlotStock(int index, long stock) {
        slots.setStockSilently(index, stock);
    }

    /** 槽位有效批量：逐格优先，否则用同类默认值。 */
    public long batchAt(int index) {
        RequesterSlot slot = slot(index);
        boolean fluid = slot.key() instanceof AEFluidKey;
        return slot.effectiveBatch(fluid ? getDefaultFluidBatch() : getDefaultItemBatch());
    }

    public void setSlotStatus(int index, char status) {
        if (index < 0 || index >= SLOT_COUNT) return;
        if (slotStatus.length() != SLOT_COUNT) slotStatus = zeroStatus();
        if (slotStatus.charAt(index) == status) return;
        char[] chars = slotStatus.toCharArray();
        chars[index] = status;
        slotStatus = new String(chars);
    }

    public char slotStatusAt(int index) {
        if (index < 0 || index >= SLOT_COUNT || slotStatus.length() != SLOT_COUNT)
            return STATUS_IDLE;
        return slotStatus.charAt(index);
    }

    public void setBlockedText(String text) {
        String next = text == null ? "" : text;
        if (!next.equals(blockedText)) blockedText = next;
    }

    public String getBlockedText() {
        return blockedText;
    }

    public int getDefaultItemBatch() {
        return Math.max(1, defaultItemBatch);
    }

    public void setDefaultItemBatch(long value) {
        int next = (int) Math.max(1L, Math.min(value, RequesterSlot.MAX_AMOUNT));
        if (next == defaultItemBatch) return;
        defaultItemBatch = next;
        markDirty();
    }

    public int getDefaultFluidBatch() {
        return Math.max(1, defaultFluidBatch);
    }

    public void setDefaultFluidBatch(long value) {
        int next = (int) Math.max(1L, Math.min(value, RequesterSlot.MAX_AMOUNT));
        if (next == defaultFluidBatch) return;
        defaultFluidBatch = next;
        markDirty();
    }

    public int getPage() {
        return Math.max(1, Math.min(page, PAGES));
    }

    public void setPage(int value) {
        int next = Math.max(1, Math.min(value, PAGES));
        if (next == page) return;
        page = next;
        // 翻页后原选中格不在本页了：清掉选中，避免弹层编辑一个看不见的格子。
        int from = (next - 1) * PAGE_SIZE;
        if (selectedSlot >= 0 && (selectedSlot < from || selectedSlot >= from + PAGE_SIZE)) {
            selectedSlot = -1;
        }
        markDirty();
    }

    public int getSelectedSlot() {
        if (selectedSlot < 0 || selectedSlot >= SLOT_COUNT) return -1;
        return selectedSlot;
    }

    public void setSelectedSlot(int index) {
        int from = (getPage() - 1) * PAGE_SIZE;
        int next = (index < from || index >= from + PAGE_SIZE) ? -1 : index;
        if (next == selectedSlot) return;
        selectedSlot = next;
        markDirty();
    }

    public void clearSelectedSlot() {
        setSelectedSlot(-1);
    }

    public int[] statusCounts() {
        int[] counts = new int[6];
        for (int i = 0; i < SLOT_COUNT; i++) {
            int idx = slotStatusAt(i) - '0';
            if (idx >= 0 && idx < counts.length) counts[idx]++;
        }
        return counts;
    }

    public int configuredSlots() {
        return slots.configuredCount();
    }

    @Override
    public ModularUI createUI(Player player) {
        return new ModularUI(176, 180, this, player)
            .widget(new FancyMachineUIWidget(this, 176, 185));
    }

    @Override
    public Widget createUIWidget() {
        RequesterSlotGrid grid = new RequesterSlotGrid(this, GRID_X, GRID_Y);
        RequesterAmountBox amountBox = new RequesterAmountBox(this, GRID_X, GRID_Y);
        amountBox.attachGrid(grid);
        grid.attachAmountBox(amountBox);

        WidgetGroup group = new WidgetGroup(0, 0, GUI_WIDTH, GUI_HEIGHT) {

            @OnlyIn(Dist.CLIENT)
            @Override
            public boolean mouseClicked(double mouseX, double mouseY, int button) {
                if (amountBox.isVisible() && !amountBox.isMouseOverElement(mouseX, mouseY)) {
                    grid.disableAmount();
                }
                return super.mouseClicked(mouseX, mouseY, button);
            }
        };

        group.addWidget(
            new LabelWidget(
                GRID_X,
                0,
                (Supplier<String>) () -> isOnline ? "网络状态：§2在线§r" : "网络状态：§4离线§r"
            )
        );

        group.addWidget(grid);
        group.addWidget(new RequesterPageBar(this, GRID_X, PAGE_BAR_Y, RequesterSlotGrid.width()));
        group.addWidget(new LabelWidget(GRID_X, HINT_Y, (Supplier<String>) this::blockedLine));
        group.addWidget(amountBox);
        return group;
    }

    private String statusLine() {
        int[] counts = statusCounts();
        String head = isOnline ? "§a网络状态: 在线" : "§c网络状态: 离线";
        return head + "§r §7充足" + counts[0] + " 在途" + counts[1] + " 计算" + counts[2] + " 阻塞" + counts[3] + " 无解" +
            counts[4];
    }

    public String blockedLine() {
        return blockedText.isEmpty() ? "" : "§c" + blockedText;
    }

    public void engineTick() {
        if (isRemote()) return;
        if (!isOnline || shouldSyncME()) {
            updateMEStatus();
        }
        engine.tick(getLevel() == null ? 0L : getLevel().getGameTime());
    }

    @Override
    public void saveCustomPersistedData(CompoundTag tag, boolean forDrop) {
        super.saveCustomPersistedData(tag, forDrop);
        tag.putInt(TAG_PAGE, page);
    }

    @Override
    public void loadCustomPersistedData(CompoundTag tag) {
        super.loadCustomPersistedData(tag);
        if (tag.contains(TAG_PAGE)) {
            int loaded = tag.getInt(TAG_PAGE);
            page = Math.max(1, Math.min(loaded, PAGES));
        }
    }
}
