package com.gtlmodular.common.machine.thread;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.machine.IMachineBlockEntity;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.machine.TickableSubscription;
import com.gregtechceu.gtceu.api.machine.feature.IInteractedMachine;
import com.gregtechceu.gtceu.api.machine.feature.IMachineLife;
import com.gregtechceu.gtceu.api.machine.feature.multiblock.IMultiController;
import com.gtlmodular.common.machine.fuel.AdaptiveNetStats;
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
 * 自适配线程仓 —— 线程数/线程档位由自适配电网终端统一下发的部件。
 *
 * <p>行为与 {@code AdaptiveParallelHatchPartMachine} 同构：数据棒绑定终端的频率/UUID，
 * {@link AdaptiveSlave} 从主端拉取 {@code threadTier} / {@code threadCount}，值变化时让主机
 * 重新成形重算。区别只是下发的字段从并行数换成线程数。
 *
 * <p>继承 {@link ThreadHatchPartMachine} 是关键：它已经实现
 * {@link IThreadHatchPart}（{@code getThreads()} / {@code getThreadCount()}），
 * GTL-Enhancedcore 的 {@code ThreadHatchSupport} 按接口名反射读取 {@code getThreads()}，
 * 本模组自己的引擎也走 {@code instanceof IThreadHatchPart} ⇒ 网络下发值自动生效，
 * 不需要改任何现有线程读取路径。未绑定网络时回退父类构造档位（UV，4 线程）。
 */
public class AdaptiveThreadHatchPartMachine extends ThreadHatchPartMachine
        implements INetEndpoint, IInteractedMachine, IMachineLife {

    public static final ManagedFieldHolder MANAGED_FIELD_HOLDER = new ManagedFieldHolder(
            AdaptiveThreadHatchPartMachine.class, ThreadHatchPartMachine.MANAGED_FIELD_HOLDER);

    /** 自适配网络统计口径：与并行/加速/超频仓区分开。 */
    private static final String SPECIAL = "thread_hatch";

    private static final String THREAD_PREFIX = "thread_hatch_";

    @Persisted
    protected UUID netUuid = MachinesConstants.UUID_ZERO;
    @Persisted
    protected String name;
    @Persisted
    protected long frequency = 0L;
    @Persisted
    protected boolean isConnect;

    /** 网络下发的线程数；0 = 未连接/未设样品，回退父类本地设定。 */
    @Persisted
    @DescSynced
    protected int netThreads = 0;
    /** 网络下发的线程档位（UV..MAX）；0 = 未连接，仅用于显示。 */
    @Persisted
    @DescSynced
    protected int netTier = 0;

    private final AdaptiveSlave adaptiveSlave = new AdaptiveSlave(this, "energy");
    private TickableSubscription updNet;

    public AdaptiveThreadHatchPartMachine(IMachineBlockEntity holder, int tier) {
        super(holder, tier);
    }

    @Override
    public ManagedFieldHolder getFieldHolder() {
        return MANAGED_FIELD_HOLDER;
    }

    // ------------------------------------------------------------------
    // IThreadHatchPart：网络值覆盖父类读数
    // ------------------------------------------------------------------

    @Override
    public int getThreads() {
        return isConnect && netThreads > 0 ? netThreads : super.getThreads();
    }

    @Override
    public int getMaxThreads() {
        return isConnect && netThreads > 0 ? netThreads : super.getMaxThreads();
    }

    /** 当前生效的线程档位：已连接且已设样品时用网络值，否则用本机档位。 */
    public int getDisplayTier() {
        return isConnect && netThreads > 0 ? netTier : getTier();
    }

    // ------------------------------------------------------------------
    // 样品解析（终端槽用）
    // ------------------------------------------------------------------

    /**
     * 解析线程仓样品（{@code thread_hatch_<tier>}，如 {@code gtlmodular:thread_hatch_uv}）。
     *
     * @return -1 = 不是线程仓样品；0 = 认不出档位；UV..MAX = 档位
     */
    public static int tierOfThreadSample(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return -1;
        }
        ResourceLocation key = ForgeRegistries.ITEMS.getKey(stack.getItem());
        if (key == null) {
            return -1;
        }
        String path = key.getPath();
        if (!path.startsWith(THREAD_PREFIX)) {
            return -1;
        }
        String tierStr = path.substring(THREAD_PREFIX.length()).toLowerCase(java.util.Locale.ROOT);
        if (tierStr.isEmpty()) {
            return -1;
        }
        for (int i = 0; i < GTValues.VN.length; i++) {
            if (GTValues.VN[i].equalsIgnoreCase(tierStr)) {
                return i;
            }
        }
        return 0;
    }

    /** 样品对应的线程数（GTO 口径 {@code 1 << (tier - LuV)}）。 */
    public static int threadsForSample(ItemStack stack) {
        int tier = tierOfThreadSample(stack);
        return tier <= 0 ? 0 : threadsForTier(tier);
    }

    // ------------------------------------------------------------------
    // GUI / tooltip
    // ------------------------------------------------------------------

    @Override
    public Widget createUIWidget() {
        if (!isConnect) {
            return super.createUIWidget();
        }
        WidgetGroup group = new WidgetGroup(0, 0, 160, 40);
        group.addWidget(new LabelWidget(6, 4,
                Component.translatable("gtlmodular.adaptive_hatch.ui.title").getString()));
        group.addWidget(new LabelWidget(6, 20,
                Component.translatable("gtlmodular.adaptive_hatch.ui.status.thread",
                        isConnect ? Component.translatable("gtlmodular.adaptive_hatch.ui.linked").getString()
                                : Component.translatable("gtlmodular.adaptive_hatch.ui.unlinked").getString(),
                        GTValues.VNF[Math.min(getDisplayTier(), GTValues.VNF.length - 1)],
                        getThreads()).getString()));
        return group;
    }

    @Override
    public void addMultiText(List<Component> textList) {
        textList.add(Component.translatable("gtlmodular.adaptive_hatch.tooltip.thread",
                Component.translatable("gtlmodular.adaptive_hatch.tooltip.thread.type"),
                GTValues.VNF[Math.min(getDisplayTier(), GTValues.VNF.length - 1)],
                getThreads()).withStyle(ChatFormatting.AQUA));
    }

    // ------------------------------------------------------------------
    // 网络绑定（与自适配并行仓同构）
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
            netThreads = 0;
            netTier = 0;
        }
        if (was != isConnect) {
            refreshController();
        }
        markDirty();
        updateSubscription();
    }

    /** 参数变化后让主机重新成形，确保线程读数即时生效。 */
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
        int newTier = Math.max(0, Math.min(GTValues.MAX, tag.getInt("threadTier")));
        int newThreads = Math.max(0, tag.getInt("threadCount"));
        if (newThreads > 0) {
            newThreads = Math.max(1, Math.min(newThreads, Integer.MAX_VALUE));
        }
        if (netTier != newTier || netThreads != newThreads) {
            netTier = newTier;
            netThreads = newThreads;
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
