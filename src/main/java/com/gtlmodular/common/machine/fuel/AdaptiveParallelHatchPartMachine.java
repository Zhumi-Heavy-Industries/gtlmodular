package com.gtlmodular.common.machine.fuel;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.capability.IParallelHatch;
import com.gregtechceu.gtceu.api.machine.IMachineBlockEntity;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.machine.TickableSubscription;
import com.gregtechceu.gtceu.api.machine.feature.IFancyUIMachine;
import com.gregtechceu.gtceu.api.machine.feature.IInteractedMachine;
import com.gregtechceu.gtceu.api.machine.feature.IMachineLife;
import com.gregtechceu.gtceu.api.machine.feature.multiblock.IMultiController;
import com.gregtechceu.gtceu.api.machine.multiblock.part.MultiblockPartMachine;
import com.hepdd.gtmthings.utils.TeamUtil;
import com.lowdragmc.lowdraglib.LDLib;
import com.lowdragmc.lowdraglib.gui.widget.LabelWidget;
import com.lowdragmc.lowdraglib.gui.widget.Widget;
import com.lowdragmc.lowdraglib.gui.widget.WidgetGroup;
import com.lowdragmc.lowdraglib.syncdata.annotation.DescSynced;
import com.lowdragmc.lowdraglib.syncdata.annotation.Persisted;
import com.lowdragmc.lowdraglib.syncdata.field.ManagedFieldHolder;
import com.xingmot.gtmadvancedhatch.api.adaptivenet.AdaptiveSlave;
import com.xingmot.gtmadvancedhatch.api.adaptivenet.INetEndpoint;
import com.xingmot.gtmadvancedhatch.common.data.AHItems;
import com.xingmot.gtmadvancedhatch.common.data.MachinesConstants;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.TickTask;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraftforge.registries.ForgeRegistries;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * 自适配并行控制仓 —— 并行上限由自适配电网终端统一下发的部件。
 *
 * <p>行为语义对齐 GTMAdvancedHatch 的 {@code AdaptiveNetParallelHatchPartMachine}：
 * 数据棒绑定终端的频率/UUID，{@link AdaptiveSlave} 从主端拉取 {@code parallel} /
 * {@code parallelTier}，值变化时让主机重新成形重算。结构侧直接注册在
 * {@link com.gregtechceu.gtceu.api.machine.multiblock.PartAbility#PARALLEL_HATCH} 下，
 * GTCEu 的 {@code GTRecipeModifiers.PARALLEL_HATCH} 通过 {@link IParallelHatch}
 * 自动识别，不需要改任何配方逻辑。
 *
 * <p>数值来源与自适配加速/超频仓同一套：终端把「样品仓」解析成档位后
 * 统一下发（见 {@code AdaptiveGainHatches} / {@code AdaptiveHatchSlotsConfigurator}）。
 */
public class AdaptiveParallelHatchPartMachine extends MultiblockPartMachine
        implements IParallelHatch, IFancyUIMachine, IInteractedMachine, IMachineLife, INetEndpoint {

    public static final ManagedFieldHolder MANAGED_FIELD_HOLDER = new ManagedFieldHolder(
            AdaptiveParallelHatchPartMachine.class, MultiblockPartMachine.MANAGED_FIELD_HOLDER);

    /** Jade/统计口径：与加速仓/超频仓区分开。 */
    private static final String SPECIAL = "parallel_hatch";

    private static final String SUPER_PARALLEL = "super_parallel_hatch";
    private static final String PARALLEL_SUFFIX = "_parallel_hatch";

    @Persisted
    protected UUID netUuid = MachinesConstants.UUID_ZERO;
    @Persisted
    protected String name;
    @Persisted
    protected long frequency = 0L;
    @Persisted
    protected boolean isConnect;

    /** 网络下发的并行数；0 = 未连接。 */
    @Persisted
    @DescSynced
    protected int parallel = 0;
    /** 网络下发的档位（1..14）；0 = 未连接，仅用于显示。 */
    @Persisted
    @DescSynced
    protected int setTier = 0;

    private final AdaptiveSlave adaptiveSlave = new AdaptiveSlave(this, "energy");
    private TickableSubscription updNet;

    public AdaptiveParallelHatchPartMachine(IMachineBlockEntity holder) {
        super(holder);
    }

    @Override
    public ManagedFieldHolder getFieldHolder() {
        return MANAGED_FIELD_HOLDER;
    }

    @Override
    public int getCurrentParallel() {
        return parallel;
    }

    /** 仅用于显示（AH 同款口径）。 */
    public int getTier() {
        return setTier;
    }

    // ------------------------------------------------------------------
    // 数值
    // ------------------------------------------------------------------

    /** 与 AH 同口径：64 起步，档位每高 1 级并行 ×4（最低 64）。 */
    public static int parallelForTier(int tier) {
        if (tier <= 0) {
            return 0;
        }
        return Math.max(64, 64 << (2 * Math.max(0, tier - 5)));
    }

    /**
     * 解析终端槽里的「并行仓样品」，口径对齐 AH：
     * {@code super_parallel_hatch} → 14（并行 MAX），
     * 其余 {@code *_parallel_hatch} 取前缀档位（opv=13 / luv=6 特例）。
     *
     * @return -1 = 不是并行仓样品；0 = 认不出档位；1..14 = 档位
     */
    public static int tierOfParallelSample(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return -1;
        }
        ResourceLocation key = ForgeRegistries.ITEMS.getKey(stack.getItem());
        if (key == null) {
            return -1;
        }
        String path = key.getPath();
        if (path.contains(SUPER_PARALLEL)) {
            return GTValues.MAX;
        }
        if (!path.endsWith(PARALLEL_SUFFIX)) {
            return -1;
        }
        String tierStr = path.substring(0, path.length() - PARALLEL_SUFFIX.length())
                .toLowerCase(java.util.Locale.ROOT);
        if ("opv".equals(tierStr)) {
            return GTValues.OpV;
        }
        if ("luv".equals(tierStr)) {
            return GTValues.LuV;
        }
        for (int i = 0; i < GTValues.VN.length; i++) {
            if (GTValues.VN[i].equalsIgnoreCase(tierStr)) {
                return i;
            }
        }
        return 0;
    }

    /** 样品对应的并行数；{@code super_parallel_hatch} 直接拉满。 */
    public static int parallelForSample(ItemStack stack) {
        int tier = tierOfParallelSample(stack);
        if (tier < 0) {
            return 0;
        }
        if (tier == GTValues.MAX) {
            return Integer.MAX_VALUE;
        }
        return parallelForTier(tier);
    }

    // ------------------------------------------------------------------
    // GUI / tooltip
    // ------------------------------------------------------------------

    @Override
    public Widget createUIWidget() {
        WidgetGroup group = new WidgetGroup(0, 0, 160, 40);
        group.addWidget(new LabelWidget(6, 4,
                Component.translatable("gtlmodular.adaptive_hatch.ui.title").getString()));
        group.addWidget(new LabelWidget(6, 20,
                Component.translatable("gtlmodular.adaptive_hatch.ui.status.parallel",
                        isConnect ? Component.translatable("gtlmodular.adaptive_hatch.ui.linked").getString()
                                : Component.translatable("gtlmodular.adaptive_hatch.ui.unlinked").getString(),
                        GTValues.VNF[Math.min(setTier, GTValues.VNF.length - 1)],
                        parallel).getString()));
        return group;
    }

    @Override
    public void addMultiText(List<Component> textList) {
        textList.add(Component.translatable("gtlmodular.adaptive_hatch.tooltip.parallel",
                Component.translatable("gtlmodular.adaptive_hatch.tooltip.parallel.type"),
                GTValues.VNF[Math.min(setTier, GTValues.VNF.length - 1)],
                parallel).withStyle(ChatFormatting.AQUA));
    }

    // ------------------------------------------------------------------
    // 网络绑定（与自适配加速/超频仓同构）
    // ------------------------------------------------------------------

    @Override
    public InteractionResult onUse(BlockState state, Level world, BlockPos pos, Player player,
                                   InteractionHand hand, BlockHitResult hit) {
        ItemStack held = player.getItemInHand(hand);
        if (!held.isEmpty() && held.is(AHItems.TOOL_NET_DATA_STICK.asStack().getItem())) {
            bindFromStick(held, player);
            return InteractionResult.SUCCESS;
        }
        return InteractionResult.PASS;
    }

    @Override
    public boolean onLeftClick(Player player, Level world, InteractionHand hand, BlockPos pos, Direction direction) {
        ItemStack held = player.getItemInHand(hand);
        if (held.isEmpty()) {
            return false;
        }
        if (held.is(AHItems.TOOL_NET_DATA_STICK.asStack().getItem())) {
            setNetUuid(MachinesConstants.UUID_ZERO);
            setFrequency(0L);
            if (LDLib.isClient()) {
                player.sendSystemMessage(Component.translatable("gtmadvancedhatch.machine.adaptive.clear_data"));
            }
            return true;
        }
        return false;
    }

    private boolean isBoundStick(ItemStack stack) {
        return !stack.isEmpty() && stack.is(AHItems.TOOL_NET_DATA_STICK.asStack().getItem()) && stack.hasTag();
    }

    private void bindFromStick(ItemStack stack, LivingEntity player) {
        if (isRemote()) {
            return;
        }
        AdaptiveNetStats.decrement("energy", frequency, netUuid, SPECIAL, this);
        if (isBoundStick(stack)) {
            netUuid = Objects.requireNonNull(stack.getTag()).getUUID("adaptive_net_uuid");
            name = stack.getTag().getString("adaptive_net_name");
            frequency = stack.getTag().getLong("adaptive_net_frequency");
        }
        setConnect(adaptiveSlave.setUUIDAndFrequency(netUuid, frequency));
        if (LDLib.isClient() && player instanceof Player p) {
            p.sendSystemMessage(Component.translatable("gtmadvancedhatch.machine.adaptive.export_data", name));
        }
    }

    @Override
    public void onMachinePlaced(@Nullable LivingEntity placer, ItemStack stack) {
        if (placer instanceof Player player) {
            netUuid = TeamUtil.getTeamUUID(player.getUUID());
            ItemStack stick = player.getOffhandItem();
            if (!isBoundStick(stick)) {
                stick = player.getMainHandItem();
            }
            if (isBoundStick(stick)) {
                bindFromStick(stick, player);
            } else {
                player.sendSystemMessage(Component.translatable("gtmadvancedhatch.machine.adaptive.no_bound_stick"));
            }
            updateSubscription();
        }
    }

    @Override
    public void onLoad() {
        super.onLoad();
        updateSubscription();
        Level level = getLevel();
        if (level instanceof ServerLevel serverLevel) {
            serverLevel.getServer().tell(new TickTask(0,
                    () -> setConnect(adaptiveSlave.setUUIDAndFrequency(netUuid, frequency))));
        }
    }

    @Override
    public void onUnload() {
        if (updNet != null) {
            updNet.unsubscribe();
            updNet = null;
        }
        super.onUnload();
        AdaptiveNetStats.decrement("energy", frequency, netUuid, SPECIAL, this);
    }

    private void updateSubscription() {
        if (isRemote()) {
            return;
        }
        if (frequency != 0L) {
            updNet = subscribeServerTick(updNet, this::updateNet);
        } else if (updNet != null) {
            updNet.unsubscribe();
            updNet = null;
        }
    }

    private void updateNet() {
        if (frequency != 0L && netUuid != null && !LDLib.isRemote()
                && getServerLevel() != null && getServerLevel().getGameTime() % 10 == 0) {
            setConnect(adaptiveSlave.setUUIDAndFrequency(netUuid, frequency));
        }
    }

    public void setNetUuid(UUID uuid) {
        AdaptiveNetStats.decrement("energy", frequency, netUuid, SPECIAL, this);
        netUuid = uuid;
        markDirty();
        setConnect(adaptiveSlave.setUUIDAndFrequency(netUuid, frequency));
    }

    public void setFrequency(long frequency) {
        AdaptiveNetStats.decrement("energy", this.frequency, netUuid, SPECIAL, this);
        this.frequency = frequency;
        markDirty();
        setConnect(adaptiveSlave.setUUIDAndFrequency(netUuid, frequency));
    }

    public void setConnect(boolean connect) {
        if (isRemote()) {
            return;
        }
        boolean was = isConnect;
        isConnect = connect && adaptiveSlave.isConnected();
        if (isConnect) {
            AdaptiveNetStats.increment("energy", frequency, netUuid, SPECIAL, this);
        } else {
            AdaptiveNetStats.decrement("energy", frequency, netUuid, SPECIAL, this);
            parallel = 0;
            setTier = 0;
        }
        if (was != isConnect) {
            refreshController();
        }
        markDirty();
        updateSubscription();
    }

    /** 参数变化后让主机重新成形，确保并行读数即时生效。 */
    private void refreshController() {
        try {
            Level level = getLevel();
            if (!(level instanceof ServerLevel)) {
                return;
            }
            for (BlockPos pos : controllerPositions) {
                MetaMachine machine = MetaMachine.getMachine(level, pos);
                if (machine instanceof IMultiController controller && level.isLoaded(pos)) {
                    controller.onPartUnload();
                    controller.onStructureFormed();
                }
            }
        } catch (Exception ignored) {
            // 与上游同口径：控制器尚未加载时忽略，下个 tick 订阅会再试
        }
    }

    @Nullable
    @Override
    public ServerLevel getServerLevel() {
        Level level = holder.getSelf().getLevel();
        return level instanceof ServerLevel serverLevel ? serverLevel : null;
    }

    @Override
    public BlockPos getBlockPos() {
        return holder.getSelf().getBlockPos();
    }

    @Override
    public Supplier<? extends CompoundTag> getData() {
        return null;
    }

    @Override
    public boolean encodeData(CompoundTag tag) {
        CompoundTag key = tag.getCompound("net_key");
        if (!key.isEmpty()
                && (frequency != key.getLong("adaptive_net_frequency")
                || !Objects.equals(netUuid, key.getUUID("adaptive_net_uuid")))) {
            AdaptiveNetStats.decrement("energy", frequency, netUuid, SPECIAL, this);
            frequency = key.getLong("adaptive_net_frequency");
            netUuid = key.getUUID("adaptive_net_uuid");
        }
        int newParallel = Math.max(0, tag.getInt("parallel"));
        int newTier = Math.max(0, Math.min(14, tag.getInt("parallelTier")));
        if (parallel != newParallel || setTier != newTier) {
            parallel = newParallel;
            setTier = newTier;
            markDirty();
            refreshController();
        }
        if (isConnect) {
            AdaptiveNetStats.increment("energy", frequency, netUuid, SPECIAL, this);
        }
        return !key.isEmpty();
    }

    @Override
    public boolean isEndpointRemoved() {
        return holder.getSelf().isRemoved();
    }
}
