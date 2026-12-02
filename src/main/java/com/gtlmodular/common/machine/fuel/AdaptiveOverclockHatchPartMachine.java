package com.gtlmodular.common.machine.fuel;

import com.gregtechceu.gtceu.api.GTValues;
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
 * 自适配超频仓 —— 超频档位由自适配电网终端统一下发的部件。
 *
 * <p>与 {@link AdaptiveAccelerateHatchPartMachine} 同构：继承 {@link OverclockHatchPartMachine}，
 * 只覆盖 {@link #getTier()}；父类的 {@code getOverclockDurationFactor()} 会据此自动算出
 * 新的耗时倍率。引擎侧 {@code OverclockHatchLogic.find()} 的 instanceof 识别无需改动。
 */
public class AdaptiveOverclockHatchPartMachine extends OverclockHatchPartMachine
        implements INetEndpoint, IInteractedMachine, IMachineLife {

    public static final ManagedFieldHolder MANAGED_FIELD_HOLDER = new ManagedFieldHolder(
            AdaptiveOverclockHatchPartMachine.class, OverclockHatchPartMachine.MANAGED_FIELD_HOLDER);

    private static final String SPECIAL = "overclock_hatch";

    @Persisted
    protected UUID netUuid = MachinesConstants.UUID_ZERO;
    @Persisted
    protected String name;
    @Persisted
    protected long frequency = 0L;
    @Persisted
    protected boolean isConnect;

    /** 网络下发的档位（UV=8 … MAX=14）；0 = 未连接，回退父类档位。 */
    @Persisted
    @DescSynced
    protected int netTier = 0;

    private final AdaptiveSlave adaptiveSlave = new AdaptiveSlave(this, "energy");
    private TickableSubscription updNet;

    public AdaptiveOverclockHatchPartMachine(IMachineBlockEntity holder, int tier) {
        super(holder, tier);
    }

    @Override
    public ManagedFieldHolder getFieldHolder() {
        return MANAGED_FIELD_HOLDER;
    }

    @Override
    public int getTier() {
        return netTier > 0 ? netTier : super.getTier();
    }

    @Override
    public double getOverclockDurationFactor() {
        return durationFactorForTier(getTier());
    }

    @Override
    public Widget createUIWidget() {
        WidgetGroup group = new WidgetGroup(0, 0, 150, 40);
        group.addWidget(new LabelWidget(6, 4,
                Component.translatable("gtlmodular.adaptive_hatch.ui.title").getString()));
        group.addWidget(new LabelWidget(6, 20,
                Component.translatable("gtlmodular.adaptive_hatch.ui.status",
                        isConnect ? Component.translatable("gtlmodular.adaptive_hatch.ui.linked").getString()
                                : Component.translatable("gtlmodular.adaptive_hatch.ui.unlinked").getString(),
                        netTier == 0 ? "-" : GTValues.VNF[Math.min(netTier, GTValues.VNF.length - 1)],
                        fmt(getOverclockDurationFactor() * 100.0)).getString()));
        return group;
    }

    @Override
    public void addMultiText(List<Component> textList) {
        textList.add(Component.translatable("gtlmodular.adaptive_hatch.tooltip",
                Component.translatable("gtlmodular.adaptive_hatch.tooltip.overclock"),
                netTier == 0 ? "-" : GTValues.VNF[Math.min(netTier, GTValues.VNF.length - 1)],
                fmt(getOverclockDurationFactor() * 100.0)).withStyle(ChatFormatting.AQUA));
    }

    private static String fmt(double v) {
        if (v == Math.floor(v) && !Double.isInfinite(v)) {
            return Long.toString((long) v);
        }
        return String.format(java.util.Locale.ROOT, "%.2f", v).replaceAll("0+$", "").replaceAll("\\.$", "");
    }

    // ------------------------------------------------------------------
    // 网络绑定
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
        }
        if (was != isConnect) {
            refreshController();
        }
        markDirty();
        updateSubscription();
    }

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
            // 与上游同口径：控制器尚未加载时忽略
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
        int newTier = Math.max(0, Math.min(14, tag.getInt("overclockTier")));
        if (netTier != newTier) {
            netTier = newTier;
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
