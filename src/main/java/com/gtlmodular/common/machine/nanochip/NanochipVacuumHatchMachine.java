package com.gtlmodular.common.machine.nanochip;

import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.gui.fancy.ConfiguratorPanel;
import com.gregtechceu.gtceu.api.gui.fancy.IFancyConfigurator;
import com.gregtechceu.gtceu.api.gui.widget.IntInputWidget;
import com.gregtechceu.gtceu.api.machine.IMachineBlockEntity;
import com.gregtechceu.gtceu.api.machine.feature.multiblock.IMultiController;
import com.gregtechceu.gtceu.api.machine.trait.NotifiableItemStackHandler;
import com.gregtechceu.gtceu.common.machine.multiblock.part.ItemBusPartMachine;

import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.items.IItemHandler;

import com.gtlmodular.common.config.GTLModularConfig;
import com.lowdragmc.lowdraglib.gui.texture.IGuiTexture;
import com.lowdragmc.lowdraglib.gui.texture.ResourceTexture;
import com.lowdragmc.lowdraglib.gui.widget.LabelWidget;
import com.lowdragmc.lowdraglib.gui.widget.SlotWidget;
import com.lowdragmc.lowdraglib.gui.widget.Widget;
import com.lowdragmc.lowdraglib.gui.widget.WidgetGroup;
import com.lowdragmc.lowdraglib.syncdata.annotation.DescSynced;
import com.lowdragmc.lowdraglib.syncdata.field.ManagedFieldHolder;

import java.util.List;
import java.util.Locale;

public class NanochipVacuumHatchMachine extends ItemBusPartMachine {

    public static final ManagedFieldHolder MANAGED_FIELD_HOLDER = new ManagedFieldHolder(
        NanochipVacuumHatchMachine.class, ItemBusPartMachine.MANAGED_FIELD_HOLDER
    );

    @Override
    public ManagedFieldHolder getFieldHolder() {
        return MANAGED_FIELD_HOLDER;
    }

    public static final int ROOM_ENCAPSULATE_INTERVAL = 100;

    public static final int TRANSFER_INTERVAL = 20;

    public static final int VACUUM_MOVE_TICK = 17;

    private static final int TRANSFER_BATCH = 64;

    public static final int SLOTS = 16;

    public static final boolean TRANSPORT_ENABLED = false;

    @DescSynced
    private int colorIndex = NanochipColor.INDEX_UNPAINTED;

    @DescSynced
    private boolean casingFromStructure;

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

    private long lastWorkTick = Long.MIN_VALUE;

    public static final int WORK_ANIM_WINDOW = 110;

    public boolean isVacuumWorking() {
        Level level = getLevel();
        // ⚠️ 必须挡掉 `Long.MIN_VALUE`：`gameTime − Long.MIN_VALUE` 在 long 上会**溢出**成一个大负数，
        return level != null && lastWorkTick != Long.MIN_VALUE && level.getGameTime() - lastWorkTick < WORK_ANIM_WINDOW;
    }

    public NanochipVacuumHatchMachine(IMachineBlockEntity holder, int tier, IO io) {
        super(holder, tier, io);
    }

    @Override
    protected int getInventorySize() {
        return SLOTS;
    }

    @Override
    protected NotifiableItemStackHandler createInventory(Object... args) {
        return NanochipVacuumIo.createInventory(this, io);
    }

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

    public NanochipColor color() {
        return NanochipColor.fromIndex(colorIndex);
    }

    public boolean isPainted() {
        return colorIndex >= 0;
    }

    public boolean canConnectOnSide(Direction dir) {
        return NanochipVacuumIo.canConnectOnSide(dir, getFrontFacing());
    }

    public void setColor(NanochipColor color) {
        int next = color == null ? NanochipColor.INDEX_UNPAINTED : color.ordinal();
        if (next != colorIndex) {
            this.colorIndex = next;
            scheduleRenderUpdate();
            NanochipPipeGraph.bumpTopologyEpoch();
        }
        syncPaintingColor();
    }

    private void syncPaintingColor() {
        try {
            NanochipColor c = color();
            super.setPaintingColor(NanochipVacuumIo.paintingArgb(c));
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

    public static final int TINT_OVERLAY = 2;

    @Override
    public int tintColor(int index) {
        return NanochipVacuumIo.tintColor(this, index);
    }

    @Override
    public void onAddFancyInformationTooltip(List<Component> tooltips) {
        super.onAddFancyInformationTooltip(tooltips);
        NanochipVacuumIo.addColorTooltip(color(), tooltips);
    }

    // ---------- 存档：颜色必须存下来（否则重载后所有端口都变回白色） ----------

    @Override
    public void saveCustomPersistedData(CompoundTag tag, boolean forDrop) {
        super.saveCustomPersistedData(tag, forDrop);
        tag.putInt("GTLModularHatchColor", colorIndex);
    }

    @Override
    public void loadCustomPersistedData(CompoundTag tag) {
        super.loadCustomPersistedData(tag);
        if (tag.contains("GTLModularHatchColor")) {
            int stored = tag.getInt("GTLModularHatchColor");
            colorIndex = (stored >= 0 && stored < NanochipColor.values().length) ? stored :
                NanochipColor.INDEX_UNPAINTED;
        } else {
            colorIndex = NanochipColor.INDEX_UNPAINTED;
        }
        syncPaintingColor();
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
                    Component.literal("[真空传送] 颜色 → ")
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
    public void onLoad() {
        super.onLoad();
        Level level = getLevel();
        if (level != null && !level.isClientSide) {
            syncPaintingColor();
        }
    }

    @Override
    public void onUnload() {
        NanochipPipeGraph.bumpTopologyEpoch();
        super.onUnload();
    }

    @Override
    protected void autoIO() {
        if (!(currentController() instanceof NanochipAssemblyComplexMachine)) {
            return;
        }
        if (getOffsetTimer() % 5L != 0L || !isWorkingEnabled()) {
            return;
        }
        Level level = getLevel();
        if (level == null) {
            return;
        }
        Direction front = getFrontFacing();
        var be = level.getBlockEntity(getPos().relative(front));
        if (be == null) {
            return;
        }
        var resolved = be.getCapability(ForgeCapabilities.ITEM_HANDLER, front.getOpposite()).resolve();
        if (resolved.isEmpty()) {
            return;
        }
        IItemHandler target = resolved.get();
        if (this.io == IO.OUT) {
            for (int s = 0; s < target.getSlots(); s++) {
                ItemStack peek = target.extractItem(s, TRANSFER_BATCH, true);
                if (peek.isEmpty()) {
                    continue;
                }
                ItemStack rest = insertIntoInventory(peek);
                int moved = peek.getCount() - rest.getCount();
                if (moved > 0) {
                    target.extractItem(s, moved, false);
                }
            }
        } else {
            int slots = slotCount();
            for (int s = 0; s < slots; s++) {
                ItemStack st = getInventory().storage.getStackInSlot(s);
                if (st.isEmpty()) {
                    continue;
                }
                if (NanochipConversionMap.isCc(st)) {}

                ItemStack rest = st.copy();
                for (int t = 0; t < target.getSlots() && !rest.isEmpty(); t++) {
                    rest = target.insertItem(t, rest, false);
                }
                int moved = st.getCount() - rest.getCount();
                if (moved > 0) {
                    getInventory().storage.extractItem(s, moved, false);
                }
            }
        }
    }

    private void tickVacuum() {
        if (!TRANSPORT_ENABLED) {
            return;
        }
        Level level = getLevel();
        if (level == null || level.isClientSide) {
            return;
        }
        refreshCasingState();
        // 移植版必须在这里也挡住，否则 NanochipVacuumNetwork 会拿到 null 颜色作键
        NanochipColor myColor = color();
        if (myColor == null) {
            return;
        }
        IMultiController controller = currentController();
        if (controller == null) {
            return;
        }
        boolean room = controller instanceof NanochipAssemblyComplexMachine;
        NanochipAssemblyComplexMachine nac;
        NanochipModuleMachine module = null;
        if (controller instanceof NanochipAssemblyComplexMachine host) {
            nac = host;
        } else if (controller instanceof NanochipModuleMachine mod) {
            module = mod;
            nac = mod.getHost();
        } else {
            return;
        }
        if (nac == null || !nac.isFormed()) {
            return;
        }

        boolean input = this.io == IO.IN;
        long now = level.getGameTime();
        boolean roomEncapsulates = room && !input;
        int period = roomEncapsulates ? ROOM_ENCAPSULATE_INTERVAL : TRANSFER_INTERVAL;
        if (now % period != VACUUM_MOVE_TICK % period) {
            return;
        }

        NanochipConversionMap.ensure(level.getServer());
        NanochipVacuumNetwork net = nac.vacuumNetwork();
        NanochipColor color = myColor;
        final int comp = GTLModularConfig.isVacuumRequiresPipes() ?
            nac.pipeGraph().componentOf(level, color, getPos()) : 0;
        boolean changed;
        if (input) {
            changed = room ? roomMaterialize(net, color, comp) : modulePull(net, color, comp, module);
        } else {
            changed = room ? roomEncapsulate(net, color, comp) : modulePush(net, color, comp, module);
        }
        if (changed) {
            lastWorkTick = now;
            nac.markVacuumDirty();
            if (now - this.lastVacuumLogTick >= 20L) {
                this.lastVacuumLogTick = now;
            }
        } else {
            logNoWork(net, color, room, input);
        }
    }

    private long lastVacuumLogTick = -10_000L;

    private long lastNoWorkLogTick = -10_000L;

    private void logNoWork(
        NanochipVacuumNetwork net, NanochipColor color, boolean room, boolean input
    ) {
        Level level = getLevel();
        if (level == null) {
            return;
        }
        long now = level.getGameTime();
        if (now - this.lastNoWorkLogTick < 100L) {
            return;
        }
        int slots = slotCount();
        ItemStack first = ItemStack.EMPTY;
        for (int i = 0; i < slots; i++) {
            ItemStack st = getInventory().storage.getStackInSlot(i);
            if (!st.isEmpty()) {
                first = st;
                break;
            }
        }
        long channelTotal = net.totalOf(color);
        if (input && room) {
            if (channelTotal > 0L) {
                this.lastNoWorkLogTick = now;

            } else if (!first.isEmpty()) {
                this.lastNoWorkLogTick = now;
            }
        } else if (!input && room && !first.isEmpty()) {
            ItemStack payload = NanochipConversionMap.encapsulate(first);
            this.lastNoWorkLogTick = now;
        }
    }

    private IMultiController currentController() {
        List<IMultiController> controllers = getControllers();
        return controllers.isEmpty() ? null : controllers.get(0);
    }

    private int slotCount() {
        var storage = getInventory().storage;
        if (storage.getSlots() != SLOTS) {
            storage.setSize(SLOTS);
        }
        return Math.min(SLOTS, storage.getSlots());
    }

    private boolean roomEncapsulate(NanochipVacuumNetwork net, NanochipColor color, int comp) {
        boolean changed = false;
        int slots = slotCount();
        for (int i = 0; i < slots; i++) {
            ItemStack stack = getInventory().storage.getStackInSlot(i);
            if (stack.isEmpty()) {
                continue;
            }
            ItemStack payload = NanochipConversionMap.encapsulate(stack);
            if (payload.isEmpty()) {
                continue;
            }
            long accepted = net.insert(color, comp, payload, true);
            if (accepted > 0L) {
                getInventory().storage.extractItem(i, (int) accepted, false);
                changed = true;
            }
        }
        return changed;
    }

    private boolean roomMaterialize(NanochipVacuumNetwork net, NanochipColor color, int comp) {
        boolean changed = false;
        for (int pass = 0; pass < 4; pass++) {
            ItemStack raw = net.extract(color, comp, TRANSFER_BATCH, Boolean.TRUE);
            if (raw.isEmpty()) {
                break;
            }
            ItemStack got = NanochipConversionMap.materialize(raw);
            ItemStack remainder = insertIntoInventory(got);
            if (!remainder.isEmpty()) {
                net.insert(color, comp, remainder, true);
                break;
            }
            changed = true;
        }
        return changed;
    }

    private boolean modulePull(
        NanochipVacuumNetwork net,
        NanochipColor color,
        int comp,
        NanochipModuleMachine module
    ) {
        Boolean filter = module != null && module.getModuleKind() == NanochipModuleKind.ASSEMBLY_MATRIX ?
            Boolean.FALSE : null;
        boolean changed = false;
        for (int pass = 0; pass < 4; pass++) {
            ItemStack got = net.extract(color, comp, TRANSFER_BATCH, filter);
            if (got.isEmpty()) {
                break;
            }
            ItemStack remainder = insertIntoInventory(got);
            if (!remainder.isEmpty()) {
                net.insert(
                    color,
                    comp,
                    remainder,
                    filter == Boolean.FALSE ? Boolean.FALSE : Boolean.TRUE
                );
                break;
            }
            changed = true;
        }
        return changed;
    }

    private boolean modulePush(
        NanochipVacuumNetwork net,
        NanochipColor color,
        int comp,
        NanochipModuleMachine module
    ) {
        boolean legacyMaterializable = module != null && module.getModuleKind() == NanochipModuleKind.ASSEMBLY_MATRIX;
        boolean changed = false;
        int slots = slotCount();
        for (int i = 0; i < slots; i++) {
            ItemStack stack = getInventory().storage.getStackInSlot(i);
            if (stack.isEmpty()) {
                continue;
            }
            Boolean own = NanochipConversionMap.materializableFlag(stack);
            boolean materializable = own != null ? own : legacyMaterializable;
            long accepted = net.insert(color, comp, stack, materializable);
            if (accepted > 0L) {
                getInventory().storage.extractItem(i, (int) accepted, false);
                changed = true;
            }
        }
        return changed;
    }

    private ItemStack insertIntoInventory(ItemStack stack) {
        ItemStack remainder = stack;
        int slots = slotCount();
        for (int i = 0; i < slots && !remainder.isEmpty(); i++) {
            remainder = getInventory().storage.insertItem(i, remainder, false);
        }
        return remainder;
    }

    public String channelSummary(NanochipVacuumNetwork net) {
        return NanochipVacuumIo.channelSummary(this, net);
    }

    public int routeComponent() {
        return NanochipVacuumIo.routeComponent(this, hostComplex());
    }

    public String routingModeText() {
        return NanochipVacuumIo.routingModeText(this, hostComplex());
    }

    public void clearChannel() {
        NanochipColor c = color();
        NanochipAssemblyComplexMachine nac = hostComplex();
        if (c != null && nac != null && !getLevel().isClientSide) {
            nac.vacuumNetwork().clearChannel(c);
            nac.markVacuumDirty();
        }
    }

    @Override
    public void attachConfigurators(ConfiguratorPanel panel) {
        super.attachConfigurators(panel);
        NanochipVacuumIo.attachConfigurators(this, panel, currentController());
    }

    static final class BoardProcessorConfigurator implements IFancyConfigurator {

        private final NanochipModuleMachine module;

        BoardProcessorConfigurator(NanochipModuleMachine module) {
            this.module = module;
        }

        @Override
        public Component getTitle() {
            return Component.translatable("gtlmodular.nanochip.board.title");
        }

        @Override
        public IGuiTexture getIcon() {
            return new ResourceTexture("gtceu:textures/item/portable_debug_scanner.png");
        }

        @Override
        public List<Component> getTooltips() {
            return List.of(Component.translatable("gtlmodular.nanochip.board.title"));
        }

        @Override
        public Widget createConfigurator() {
            WidgetGroup group = new WidgetGroup(0, 0, 124, 66);
            group.addWidget(
                new LabelWidget(
                    4,
                    2,
                    Component.translatable("gtlmodular.nanochip.board.title").getString()
                )
            );
            group.addWidget(
                new LabelWidget(
                    4,
                    16,
                    () -> String.format(
                        Locale.ROOT,
                        "杂质: %.2f％（EU ×%.3f）",
                        module.impurity(),
                        module.impurityEuMultiplier()
                    )
                )
            );
            group.addWidget(
                new LabelWidget(
                    4,
                    32,
                    Component.translatable("gtlmodular.nanochip.board.flush").getString()
                )
            );
            group.addWidget(
                new IntInputWidget(
                    4,
                    44,
                    52,
                    16,
                    module::autoFlushThreshold,
                    module::setAutoFlushThreshold
                )
                    .setMin(1)
                    .setMax(100)
                    .setHoverTooltips(
                        Component.translatable("gtlmodular.nanochip.board.flush.tip")
                    )
            );
            group.addWidget(new LabelWidget(62, 48, "％"));
            return group;
        }
    }

    private NanochipAssemblyComplexMachine hostComplex() {
        IMultiController controller = currentController();
        if (controller instanceof NanochipAssemblyComplexMachine nac) {
            return nac;
        }
        if (controller instanceof NanochipModuleMachine module) {
            return module.getHost();
        }
        return null;
    }

    static final class CalibrationConfigurator implements IFancyConfigurator {

        private final NanochipVacuumHatchMachine machine;

        CalibrationConfigurator(NanochipVacuumHatchMachine machine) {
            this.machine = machine;
        }

        @Override
        public Component getTitle() {
            return Component.translatable("gtlmodular.nanochip.calibration.title");
        }

        @Override
        public IGuiTexture getIcon() {
            return new ResourceTexture("gtceu:textures/item/portable_debug_scanner.png");
        }

        @Override
        public List<Component> getTooltips() {
            return List.of(Component.translatable("gtlmodular.nanochip.calibration.title"));
        }

        @Override
        public Widget createConfigurator() {
            return calibrationSection(machine);
        }

        static WidgetGroup calibrationSection(NanochipVacuumHatchMachine machine) {
            return NanochipCalibrationPanel.section(
                machine::historyProgress,
                machine::historyCount,
                machine::familyShare,
                machine::usesFullWindowDenominator,
                machine::activeFamilyOrdinal,
                machine::calibrationDenominator,
                machine::familyCount,
                machine::familyTier,
                null
            );
        }
    }

    public boolean usesFullWindowDenominator() {
        NanochipAssemblyComplexMachine nac = hostComplex();
        return nac == null ? NanochipCalibration.useFullWindowDenominator() : nac.syncedUsesFullWindowDenominator();
    }

    public double historyProgress() {
        NanochipAssemblyComplexMachine nac = hostComplex();
        return nac == null ? 0.0D : nac.syncedHistoryProgress();
    }

    public long historyCount() {
        NanochipAssemblyComplexMachine nac = hostComplex();
        return nac == null ? 0L : nac.syncedHistoryTotal();
    }

    public double familyShare(int ordinal) {
        NanochipAssemblyComplexMachine nac = hostComplex();
        return nac == null ? 0.0D : nac.syncedShareOf(ordinal);
    }

    public int activeFamilyOrdinal() {
        NanochipAssemblyComplexMachine nac = hostComplex();
        return nac == null ? -1 : nac.syncedActiveFamilyOrdinal();
    }

    public double calibrationDenominator() {
        NanochipAssemblyComplexMachine nac = hostComplex();
        return nac == null ? 0.0D : nac.syncedCalibrationDenominator();
    }

    public long familyCount(int ordinal) {
        NanochipAssemblyComplexMachine nac = hostComplex();
        return nac == null ? -1L : nac.syncedFamilyCount(ordinal);
    }

    public int familyTier(int ordinal) {
        NanochipAssemblyComplexMachine nac = hostComplex();
        return nac == null ? -1 : nac.syncedTierOf(ordinal);
    }
}
