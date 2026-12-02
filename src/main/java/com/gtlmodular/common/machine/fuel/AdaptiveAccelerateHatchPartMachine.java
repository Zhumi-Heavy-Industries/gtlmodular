package com.gtlmodular.common.machine.fuel;

import com.gregtechceu.gtceu.api.machine.IMachineBlockEntity;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.machine.TickableSubscription;
import com.gregtechceu.gtceu.api.machine.feature.IInteractedMachine;
import com.gregtechceu.gtceu.api.machine.feature.IMachineLife;
import com.gregtechceu.gtceu.api.machine.feature.multiblock.IMultiController;
import com.hepdd.gtmthings.utils.TeamUtil;
import com.lowdragmc.lowdraglib.LDLib;
import com.lowdragmc.lowdraglib.gui.widget.LabelWidget;
import com.lowdragmc.lowdraglib.gui.widget.Widget;
import com.lowdragmc.lowdraglib.gui.widget.WidgetGroup;
import com.lowdragmc.lowdraglib.syncdata.annotation.DescSynced;
import com.lowdragmc.lowdraglib.syncdata.annotation.Persisted;
import com.lowdragmc.lowdraglib.syncdata.field.ManagedFieldHolder;
import com.xingmot.gtmadvancedhatch.api.adaptivenet.ActiveAdaptiveNetStatistics;
import com.xingmot.gtmadvancedhatch.api.adaptivenet.AdaptiveSlave;
import com.xingmot.gtmadvancedhatch.api.adaptivenet.INetEndpoint;
import com.xingmot.gtmadvancedhatch.common.data.AHItems;
import com.xingmot.gtmadvancedhatch.common.data.MachinesConstants;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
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
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * 自适配加速仓 —— 加速档位由自适配电网终端统一下发的部件。
 *
 * <p>仿 GTMAdvancedHatch 0.1.10 的 {@code AdaptiveNetParallelHatchPartMachine}：
 * 部件用数据棒绑定终端的频率/UUID，由 {@link AdaptiveSlave} 从主端拉取
 * {@code accelerateTier} / {@code acceleratePercent}，再让主机重算结构。
 *
 * <p>继承 {@link AccelerateHatchPartMachine} 是关键：引擎里的
 * {@code AccelerateHatchLogic.find()} 用 {@code instanceof} 找仓，子类自动被识别，
 * 不需要改任何配方逻辑；未绑定网络时回退到父类构造档位，行为与普通加速仓一致。
 */
public class AdaptiveAccelerateHatchPartMachine extends AccelerateHatchPartMachine
        implements INetEndpoint, IInteractedMachine, IMachineLife {

    public static final ManagedFieldHolder MANAGED_FIELD_HOLDER = new ManagedFieldHolder(
            AdaptiveAccelerateHatchPartMachine.class, AccelerateHatchPartMachine.MANAGED_FIELD_HOLDER);

    /** Jade/统计口径：与并行仓的 "parallel_hatch" 区分开。 */
    private static final String SPECIAL = "accelerate_hatch";

    @Persisted
    protected UUID netUuid = MachinesConstants.UUID_ZERO;
    @Persisted
    protected String name;
    @Persisted
    protected long frequency = 0L;
    @Persisted
    protected boolean isConnect;

    /** 网络下发的档位（1..14）；0 = 未连接，回退父类档位。 */
    @Persisted
    @DescSynced
    protected int netTier = 0;
    /** 网络下发的百分比；0 = 未设定，按档位取最快值。 */
    @Persisted
    @DescSynced
    protected int netPercent = 0;

    private final AdaptiveSlave adaptiveSlave = new AdaptiveSlave(this, "energy");
    private TickableSubscription updNet;

    public AdaptiveAccelerateHatchPartMachine(IMachineBlockEntity holder, int tier) {
        super(holder, tier);
    }

    @Override
    public ManagedFieldHolder getFieldHolder() {
        return MANAGED_FIELD_HOLDER;
    }

    // ------------------------------------------------------------------
    // 关键：用网络参数覆盖父类读数
    // ------------------------------------------------------------------

    @Override
    public int getTier() {
        return netTier > 0 ? netTier : super.getTier();
    }

    @Override
    public int getPercentage() {
        if (netPercent > 0) {
            return Math.max(minPercentage(getTier()), Math.min(100, netPercent));
        }
        int p = netTier > 0 ? minPercentage(netTier) : super.getPercentage();
        return Math.max(minPercentage(getTier()), Math.min(100, p));
    }

    /** 自适配档位由终端决定，本地输入框只读，避免"调了没用"的错觉。 */
    @Override
    public Widget createUIWidget() {
        WidgetGroup group = new WidgetGroup(0, 0, 150, 40);
        group.addWidget(new LabelWidget(6, 4,
                Component.translatable("gtlmodular.adaptive_hatch.ui.title").getString()));
        group.addWidget(new LabelWidget(6, 20,
                Component.translatable("gtlmodular.adaptive_hatch.ui.status",
                        isConnect ? Component.translatable("gtlmodular.adaptive_hatch.ui.linked").getString()
                                : Component.translatable("gtlmodular.adaptive_hatch.ui.unlinked").getString(),
                        getTier(), getPercentage()).getString()));
        return group;
    }

    @Override
    public void addMultiText(List<Component> textList) {
        textList.add(Component.translatable("gtlmodular.adaptive_hatch.tooltip",
                Component.translatable("gtlmodular.adaptive_hatch.tooltip.accelerate"),
                getTier(), getPercentage()).withStyle(ChatFormatting.AQUA));
    }

    // ------------------------------------------------------------------
    // 网络绑定（照抄自适配并行仓的从端流程）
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
        ActiveAdaptiveNetStatistics.decrement("energy", frequency, netUuid, SPECIAL, getBlockPos());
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
            // 0.1.9 编译依赖没有 NetDataStickHelper，按副手 → 主手找已绑定的数据棒。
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
        ActiveAdaptiveNetStatistics.decrement("energy", frequency, netUuid, SPECIAL, getBlockPos());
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
        ActiveAdaptiveNetStatistics.decrement("energy", frequency, netUuid, SPECIAL, getBlockPos());
        netUuid = uuid;
        markDirty();
        setConnect(adaptiveSlave.setUUIDAndFrequency(netUuid, frequency));
    }

    public void setFrequency(long frequency) {
        ActiveAdaptiveNetStatistics.decrement("energy", this.frequency, netUuid, SPECIAL, getBlockPos());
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
            ActiveAdaptiveNetStatistics.increment("energy", frequency, netUuid, SPECIAL, getBlockPos());
        } else {
            ActiveAdaptiveNetStatistics.decrement("energy", frequency, netUuid, SPECIAL, getBlockPos());
            netTier = 0;
            netPercent = 0;
        }
        if (was != isConnect) {
            refreshController();
        }
        markDirty();
        updateSubscription();
    }

    /** 参数变化后让主机重新走一遍成形，确保结构/读数即时更新。 */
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
            ActiveAdaptiveNetStatistics.decrement("energy", frequency, netUuid, SPECIAL, getBlockPos());
            frequency = key.getLong("adaptive_net_frequency");
            netUuid = key.getUUID("adaptive_net_uuid");
        }
        int newTier = Math.max(0, Math.min(14, tag.getInt("accelerateTier")));
        int newPercent = Math.max(0, Math.min(100, tag.getInt("acceleratePercent")));
        if (netTier != newTier || netPercent != newPercent) {
            netTier = newTier;
            netPercent = newPercent;
            markDirty();
            refreshController();
        }
        if (isConnect) {
            ActiveAdaptiveNetStatistics.increment("energy", frequency, netUuid, SPECIAL, getBlockPos());
        }
        return !key.isEmpty();
    }

    @Override
    public boolean isEndpointRemoved() {
        return holder.getSelf().isRemoved();
    }
}
