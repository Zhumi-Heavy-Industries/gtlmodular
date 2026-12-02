package com.gtlmodular.common.machine.nanochip;

import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.gui.fancy.ConfiguratorPanel;
import com.gregtechceu.gtceu.api.gui.fancy.IFancyConfigurator;
import com.gregtechceu.gtceu.api.gui.widget.IntInputWidget;
import com.gregtechceu.gtceu.api.machine.IMachineBlockEntity;
import com.gregtechceu.gtceu.api.machine.feature.IInteractedMachine;
import com.gregtechceu.gtceu.api.machine.feature.multiblock.IMultiController;
import com.gregtechceu.gtceu.api.machine.trait.IRecipeHandlerTrait;
import com.gregtechceu.gtceu.api.machine.trait.NotifiableItemStackHandler;
import com.gregtechceu.gtceu.common.data.GTItems;
import com.gregtechceu.gtceu.common.machine.multiblock.part.ItemBusPartMachine;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

import appeng.api.crafting.IPatternDetails;
import appeng.api.crafting.PatternDetailsHelper;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.GenericStack;
import com.lowdragmc.lowdraglib.gui.texture.ColorBorderTexture;
import com.lowdragmc.lowdraglib.gui.texture.ColorRectTexture;
import com.lowdragmc.lowdraglib.gui.texture.GuiTextureGroup;
import com.lowdragmc.lowdraglib.gui.texture.IGuiTexture;
import com.lowdragmc.lowdraglib.gui.texture.ResourceTexture;
import com.lowdragmc.lowdraglib.gui.widget.ButtonWidget;
import com.lowdragmc.lowdraglib.gui.widget.LabelWidget;
import com.lowdragmc.lowdraglib.gui.widget.SlotWidget;
import com.lowdragmc.lowdraglib.gui.widget.Widget;
import com.lowdragmc.lowdraglib.gui.widget.WidgetGroup;
import com.lowdragmc.lowdraglib.syncdata.annotation.DescSynced;
import com.lowdragmc.lowdraglib.syncdata.annotation.Persisted;
import com.lowdragmc.lowdraglib.syncdata.field.ManagedFieldHolder;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

public abstract class NanochipPortPartMachine extends ItemBusPartMachine
    implements IInteractedMachine {

    public static final ManagedFieldHolder MANAGED_FIELD_HOLDER = new ManagedFieldHolder(
        NanochipPortPartMachine.class, ItemBusPartMachine.MANAGED_FIELD_HOLDER
    );

    @Override
    public ManagedFieldHolder getFieldHolder() {
        return MANAGED_FIELD_HOLDER;
    }

    public static final int SLOTS = 16;

    public static final int PATTERN_SLOTS = 9;

    public static final int MIN_FREQUENCY = 1;
    public static final int MAX_FREQUENCY = 9999;

    public static final int TINT_OVERLAY = 2;

    /** 存档键（与真空仓一样用 {@code GTLModular*} 前缀，避免与其它模组撞键）。 */
    private static final String NBT_FREQUENCY = "GTLModularPortFrequency";

    private static final String NBT_COLOR = "GTLModularPortColor";
    private static final String NBT_PATTERNS = "patternInventory";

    /** 闪存在物品 NBT 上存频道的键。公开出来给 {@code NanochipPortFlashHandler} 的潜行复制分支用。 */
    public static final String STICK_FREQUENCY = "GTLModularPortFrequency";

    @DescSynced
    private int frequency = MIN_FREQUENCY;

    @DescSynced
    private int colorIndex = NanochipColor.INDEX_UNPAINTED;

    private final NotifiableItemStackHandler patternInventory;

    private Set<Item> patternInputItems = Set.of();
    private Set<Item> patternOutputItems = Set.of();
    private int patternSignature = Integer.MIN_VALUE;

    @Persisted
    @DescSynced
    private long totalPushed;

    @Persisted
    @DescSynced
    private long totalReceived;

    @DescSynced
    private long pendingItems;

    @DescSynced
    private int lineSenderCount;

    @DescSynced
    private boolean casingFromStructure;

    private long lastConflictLogTick = Long.MIN_VALUE;

    protected NanochipPortPartMachine(IMachineBlockEntity holder, int tier, IO io) {
        super(holder, tier, io);
        this.patternInventory = new NotifiableItemStackHandler(this, PATTERN_SLOTS, IO.NONE);
        this.patternInventory.setFilter(PatternDetailsHelper::isEncodedPattern);
    }

    @Override
    public void onLoad() {
        super.onLoad();
        Level level = getLevel();
        if (level != null && !level.isClientSide) {
            NanochipPortNetwork.refresh(this);
        }
    }

    @Override
    public void onUnload() {
        NanochipPortNetwork.unregister(this);
        super.onUnload();
    }

    public NanochipPortNetwork.ChannelKey channelKey() {
        Level level = getLevel();
        if (level == null) {
            return null;
        }
        if (colorIndex < 0 || colorIndex >= NanochipColor.values().length) {
            return null;
        }
        return new NanochipPortNetwork.ChannelKey(level.dimension(), frequency, colorIndex);
    }

    public boolean isCasingFromStructure() {
        return casingFromStructure;
    }

    private void refreshCasingState() {
        Level level = getLevel();
        if (level == null || level.isClientSide) {
            return;
        }
        boolean merged = isFormed();
        if (merged != casingFromStructure) {
            casingFromStructure = merged;
        }
    }

    @Override
    public void addedToController(IMultiController controller) {
        super.addedToController(controller);
        refreshCasingState();
    }

    @Override
    public void removedFromController(IMultiController controller) {
        super.removedFromController(controller);
        refreshCasingState();
    }

    public long totalPushed() {
        return totalPushed;
    }

    public long totalReceived() {
        return totalReceived;
    }

    public long pendingItems() {
        return pendingItems;
    }

    public int lineSenderCount() {
        return lineSenderCount;
    }

    public boolean lineConflict() {
        return lineSenderCount > 1;
    }

    protected void accountPushed(int amount) {
        if (amount > 0) {
            totalPushed += amount;
        }
    }

    public void accountReceived(int amount) {
        if (amount > 0) {
            totalReceived += amount;
        }
    }

    @Override
    protected int getInventorySize() {
        return SLOTS;
    }

    @Override
    public List<IRecipeHandlerTrait> getRecipeHandlers() {
        for (IMultiController controller : getControllers()) {
            if (controller instanceof NanochipModuleMachine) {
                return super.getRecipeHandlers();
            }
        }
        return List.of();
    }

    @Override
    protected NotifiableItemStackHandler createInventory(Object... args) {
        return new NotifiableItemStackHandler(this, SLOTS, io, io == IO.OUT ? IO.BOTH : io);
    }

    @Override
    protected void autoIO() {}

    @Override
    public Widget createUIWidget() {
        Widget widget = super.createUIWidget();
        if (io == IO.OUT && widget instanceof WidgetGroup group) {
            for (SlotWidget slot : group.getWidgetsByType(SlotWidget.class)) {
                slot.setCanPutItems(true);
            }
        }
        return widget;
    }

    public int frequency() {
        return frequency;
    }

    public void setFrequency(int value) {
        int clamped = clampFrequency(value);
        if (clamped == frequency) {
            return;
        }
        this.frequency = clamped;
        // 这里再兜一层，避免客户端硬写字段与同步包打架。
        if (!isRemote()) {
            markDirty();
            NanochipPortNetwork.refresh(this);
        }
    }

    public static int clampFrequency(int value) {
        return Math.max(MIN_FREQUENCY, Math.min(MAX_FREQUENCY, value));
    }

    public NanochipColor color() {
        return NanochipColor.fromIndex(colorIndex);
    }

    public boolean isPainted() {
        return colorIndex >= 0;
    }

    public void setColor(NanochipColor color) {
        int next = color == null ? NanochipColor.INDEX_UNPAINTED : color.ordinal();
        if (next != colorIndex) {
            this.colorIndex = next;
            scheduleRenderUpdate();
            NanochipPortNetwork.refresh(this);
        }
        syncPaintingColor();
    }

    @Override
    public int tintColor(int index) {
        if (index == TINT_OVERLAY) {
            NanochipColor c = color();
            return c == null ? -1 : c.paintArgb();
        }
        return -1;
    }

    private void syncPaintingColor() {
        try {
            NanochipColor c = color();
            super.setPaintingColor(c == null ? 0xFFFFFFFF : c.paintArgb());
        } catch (Throwable ignored) {}
    }

    @Override
    public void setPaintingColor(int argb) {
        NanochipColor mapped = NanochipColor.ofArgb(argb);
        if (mapped != null) {
            setColor(mapped);
        }
        syncPaintingColor();
    }

    public NotifiableItemStackHandler getPatternInventory() {
        return patternInventory;
    }

    public boolean lineAccepts(ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        refreshPatternSets();
        if (patternInputItems.isEmpty() && patternOutputItems.isEmpty()) {
            return true;
        }
        return patternInputItems.contains(stack.getItem()) || patternOutputItems.contains(stack.getItem());
    }

    public boolean lineSends(ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        refreshPatternSets();
        if (patternInputItems.isEmpty() && patternOutputItems.isEmpty()) {
            return true;
        }
        return patternOutputItems.contains(stack.getItem());
    }

    private void refreshPatternSets() {
        Level level = getLevel();
        if (level == null) {
            return;
        }
        int sig = 1;
        for (int i = 0; i < patternInventory.getSlots(); i++) {
            ItemStack stack = patternInventory.getStackInSlot(i);
            sig = 31 * sig + (stack.isEmpty() ? 0 : Item.getId(stack.getItem()));
            sig = 31 * sig + stack.getCount();
        }
        if (sig == patternSignature) {
            return;
        }
        patternSignature = sig;
        Set<Item> inputs = new HashSet<>();
        Set<Item> outputs = new HashSet<>();
        for (int i = 0; i < patternInventory.getSlots(); i++) {
            ItemStack stack = patternInventory.getStackInSlot(i);
            if (stack.isEmpty()) {
                continue;
            }
            try {
                IPatternDetails details = PatternDetailsHelper.decodePattern(stack, level);
                if (details == null) {
                    continue;
                }
                for (IPatternDetails.IInput input : details.getInputs()) {
                    GenericStack[] possible = input == null ? null : input.getPossibleInputs();
                    if (possible == null) {
                        continue;
                    }
                    for (GenericStack gs : possible) {
                        if (gs != null && gs.what() instanceof AEItemKey key) {
                            inputs.add(key.getItem());
                        }
                    }
                }
                for (GenericStack gs : details.getOutputs()) {
                    if (gs != null && gs.what() instanceof AEItemKey key) {
                        outputs.add(key.getItem());
                    }
                }
            } catch (Throwable ignored) {}
        }
        patternInputItems = inputs;
        patternOutputItems = outputs;
    }

    public boolean hasPatterns() {
        for (int i = 0; i < patternInventory.getSlots(); i++) {
            if (!patternInventory.getStackInSlot(i).isEmpty()) {
                return true;
            }
        }
        return false;
    }

    @Override
    public InteractionResult onScrewdriverClick(
        Player player, InteractionHand hand, Direction gridSide, BlockHitResult hitResult
    ) {
        Level level = getLevel();
        if (level != null && !level.isClientSide) {
            NanochipColor current = color();
            NanochipColor next = current == null ? NanochipColor.WHITE : current.next();
            setColor(next);
            if (player != null) {
                player.displayClientMessage(
                    Component.literal("[NAC 总成] 颜色 → ")
                        .append(
                            Component.literal(next.nameZh())
                                .withStyle(
                                    style -> style.withColor(next.textColor())
                                )
                        ),
                    true
                );
            }
        }
        return InteractionResult.sidedSuccess(level != null && level.isClientSide);
    }

    @Override
    public InteractionResult onUse(
        BlockState state,
        Level level,
        BlockPos pos,
        Player player,
        InteractionHand hand,
        BlockHitResult hit
    ) {
        ItemStack stack = player.getItemInHand(hand);
        if (!stack.is(GTItems.TOOL_DATA_STICK.get())) {
            return InteractionResult.PASS;
        }
        if (player.isShiftKeyDown()) {
            // 潜行复制由 Forge 事件兜底（见 NanochipPortFlashHandler）；这里交回去，避免两条路都写一遍。
            return InteractionResult.PASS;
        }
        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }
        CompoundTag tag = stack.getOrCreateTag();
        if (tag.contains(STICK_FREQUENCY)) {
            setFrequency(tag.getInt(STICK_FREQUENCY));
            player.displayClientMessage(Component.literal("[NAC 总成] 已粘贴频道 → " + frequency), true);
        } else {
            tag.putInt(STICK_FREQUENCY, frequency);
            player.displayClientMessage(Component.literal("[NAC 总成] 已复制频道 → " + frequency), true);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public void onAddFancyInformationTooltip(List<Component> tooltips) {
        super.onAddFancyInformationTooltip(tooltips);
        tooltips.add(
            Component.translatable("gtlmodular.nanochip.port.frequency.line", frequency)
                .withStyle(ChatFormatting.GRAY)
        );
        NanochipColor c = color();
        if (c == null) {
            tooltips.add(
                Component.translatable("gtlmodular.nanochip.vacuum.color.unpainted")
                    .withStyle(ChatFormatting.GRAY)
            );
        } else {
            tooltips.add(
                Component.translatable(
                    "gtlmodular.nanochip.vacuum.color.line",
                    Component.literal(c.nameZh())
                        .withStyle(s -> s.withColor(c.textColor()))
                )
                    .withStyle(ChatFormatting.GRAY)
            );
        }
        if (!hasPatterns()) {
            tooltips.add(
                Component.translatable("gtlmodular.nanochip.port.pattern.empty")
                    .withStyle(ChatFormatting.DARK_GRAY)
            );
        }
        tooltips.add(
            Component.translatable(
                "gtlmodular.nanochip.port.account.line",
                totalPushed,
                totalReceived,
                pendingItems
            )
                .withStyle(ChatFormatting.GRAY)
        );
        if (lineConflict()) {
            tooltips.add(
                Component.translatable(
                    "gtlmodular.nanochip.port.conflict.line", lineSenderCount
                )
                    .withStyle(ChatFormatting.RED)
            );
        }
    }

    @Override
    public void saveCustomPersistedData(CompoundTag tag, boolean forDrop) {
        super.saveCustomPersistedData(tag, forDrop);
        tag.putInt(NBT_FREQUENCY, frequency);
        tag.putInt(NBT_COLOR, colorIndex);
        // 这里<b>再显式写一份</b>是为了「掉落也带走」—— 否则拆一次总成就丢光玩家写的样板。
        // 读侧 deserializeNBT 会覆盖 trait 自动还原的那份，两份内容同源、不会打架。
        tag.put(NBT_PATTERNS, patternInventory.storage.serializeNBT());
    }

    @Override
    public void loadCustomPersistedData(CompoundTag tag) {
        super.loadCustomPersistedData(tag);
        frequency = tag.contains(NBT_FREQUENCY) ? clampFrequency(tag.getInt(NBT_FREQUENCY)) : MIN_FREQUENCY;
        if (tag.contains(NBT_COLOR)) {
            int stored = tag.getInt(NBT_COLOR);
            colorIndex = (stored >= 0 && stored < NanochipColor.values().length) ? stored :
                NanochipColor.INDEX_UNPAINTED;
        } else {
            colorIndex = NanochipColor.INDEX_UNPAINTED;
        }
        if (tag.contains(NBT_PATTERNS, Tag.TAG_COMPOUND)) {
            patternInventory.storage.deserializeNBT(tag.getCompound(NBT_PATTERNS));
        }
        syncPaintingColor();
        NanochipPortNetwork.refresh(this);
    }

    @Override
    public void attachConfigurators(ConfiguratorPanel panel) {
        super.attachConfigurators(panel);
        panel.attachConfigurators(new ChannelConfigurator(this));
        panel.attachConfigurators(new PatternConfigurator(this));
        panel.attachConfigurators(new AccountConfigurator(this));
    }

    static final class ChannelConfigurator implements IFancyConfigurator {

        private final NanochipPortPartMachine machine;

        ChannelConfigurator(NanochipPortPartMachine machine) {
            this.machine = machine;
        }

        @Override
        public Component getTitle() {
            return Component.translatable("gtlmodular.nanochip.port.channel.title");
        }

        @Override
        public IGuiTexture getIcon() {
            return new ResourceTexture("gtceu:textures/item/portable_debug_scanner.png");
        }

        @Override
        public List<Component> getTooltips() {
            return List.of(Component.translatable("gtlmodular.nanochip.port.channel.title"));
        }

        @Override
        public Widget createConfigurator() {
            WidgetGroup group = new WidgetGroup(0, 0, 152, 116);
            group.addWidget(
                new LabelWidget(
                    4,
                    3,
                    Component.translatable("gtlmodular.nanochip.port.channel.title")
                        .getString()
                )
            );
            group.addWidget(
                new LabelWidget(
                    4,
                    20,
                    Component.translatable("gtlmodular.nanochip.port.frequency")
                        .getString()
                )
            );
            group.addWidget(
                new IntInputWidget(36, 17, 112, 16, machine::frequency, machine::setFrequency)
                    .setMin(MIN_FREQUENCY)
                    .setMax(MAX_FREQUENCY)
                    .setHoverTooltips(
                        Component.translatable(
                            "gtlmodular.nanochip.port.frequency.tip"
                        )
                    )
            );
            group.addWidget(
                new LabelWidget(
                    4,
                    37,
                    () -> {
                        NanochipColor cur = machine.color();
                        return cur == null ? Component.translatable(
                            "gtlmodular.nanochip.vacuum.color.unpainted"
                        )
                            .getString() :
                            Component.translatable(
                                "gtlmodular.nanochip.vacuum.color.current",
                                Component.literal(cur.nameZh())
                                    .withStyle(
                                        s -> s.withColor(
                                            cur
                                                .textColor()
                                        )
                                    )
                            )
                                .getString();
                    }
                )
            );
            for (int i = 0; i < 16; i++) {
                NanochipColor option = NanochipColor.fromIndex(i);
                int x = 4 + (i % 8) * 18;
                int y = 50 + (i / 8) * 18;
                ColorRectTexture swatch = new ColorRectTexture();
                swatch.color = 0xFF000000 | option.textColor();
                IGuiTexture texture = option == machine.color() ?
                    new GuiTextureGroup(swatch, new ColorBorderTexture(1, 0xFFFFFFFF)) : swatch;
                group.addWidget(
                    new ButtonWidget(x, y, 16, 16, texture, data -> machine.setColor(option))
                        .setHoverTooltips(Component.literal(option.nameZh()))
                );
            }
            group.addWidget(
                new LabelWidget(
                    4,
                    88,
                    Component.translatable("gtlmodular.nanochip.port.color.hint")
                        .getString()
                )
            );
            group.addWidget(
                new LabelWidget(
                    4,
                    102,
                    Component.translatable("gtlmodular.nanochip.port.frequency.hint")
                        .getString()
                )
            );
            return group;
        }
    }

    static final class PatternConfigurator implements IFancyConfigurator {

        private final NanochipPortPartMachine machine;

        PatternConfigurator(NanochipPortPartMachine machine) {
            this.machine = machine;
        }

        @Override
        public Component getTitle() {
            return Component.translatable("gtlmodular.nanochip.port.pattern.title");
        }

        @Override
        public IGuiTexture getIcon() {
            return new ResourceTexture("gtceu:textures/item/portable_debug_scanner.png");
        }

        @Override
        public List<Component> getTooltips() {
            return List.of(Component.translatable("gtlmodular.nanochip.port.pattern.title"));
        }

        @Override
        public Widget createConfigurator() {
            WidgetGroup group = new WidgetGroup(0, 0, 152, 96);
            group.addWidget(
                new LabelWidget(
                    4,
                    3,
                    Component.translatable("gtlmodular.nanochip.port.pattern.title")
                        .getString()
                )
            );
            for (int i = 0; i < PATTERN_SLOTS; i++) {
                int x = 4 + (i % 3) * 20;
                int y = 18 + (i / 3) * 20;
                group.addWidget(
                    new SlotWidget(machine.patternInventory.storage, i, x, y, true, true)
                        .setBackgroundTexture(new ColorRectTexture(0xFF2B2B2B))
                        .setHoverTooltips(
                            Component.translatable(
                                "gtlmodular.nanochip.port.pattern.slot.tip"
                            )
                        )
                );
            }
            group.addWidget(
                new LabelWidget(
                    4,
                    80,
                    Component.translatable("gtlmodular.nanochip.port.pattern.hint")
                        .getString()
                )
            );
            return group;
        }
    }

    static final class AccountConfigurator implements IFancyConfigurator {

        private final NanochipPortPartMachine machine;

        AccountConfigurator(NanochipPortPartMachine machine) {
            this.machine = machine;
        }

        @Override
        public Component getTitle() {
            return Component.translatable("gtlmodular.nanochip.port.account.title");
        }

        @Override
        public IGuiTexture getIcon() {
            return new ResourceTexture("gtceu:textures/item/portable_debug_scanner.png");
        }

        @Override
        public List<Component> getTooltips() {
            return List.of(Component.translatable("gtlmodular.nanochip.port.account.title"));
        }

        @Override
        public Widget createConfigurator() {
            WidgetGroup group = new WidgetGroup(0, 0, 152, 76);
            group.addWidget(
                new LabelWidget(
                    4,
                    3,
                    Component.translatable("gtlmodular.nanochip.port.account.title")
                        .getString()
                )
            );
            group.addWidget(
                new LabelWidget(
                    4,
                    18,
                    () -> Component.translatable(
                        "gtlmodular.nanochip.port.account.pushed",
                        machine.totalPushed()
                    )
                        .getString()
                )
            );
            group.addWidget(
                new LabelWidget(
                    4,
                    32,
                    () -> Component.translatable(
                        "gtlmodular.nanochip.port.account.received",
                        machine.totalReceived()
                    )
                        .getString()
                )
            );
            group.addWidget(
                new LabelWidget(
                    4,
                    46,
                    () -> Component.translatable(
                        "gtlmodular.nanochip.port.account.pending",
                        machine.pendingItems()
                    )
                        .getString()
                )
            );
            group.addWidget(
                new LabelWidget(
                    4,
                    60,
                    () -> machine.lineConflict() ? Component.translatable(
                        "gtlmodular.nanochip.port.conflict.line",
                        machine.lineSenderCount()
                    )
                        .getString() : ""
                )
            );
            return group;
        }
    }
}
