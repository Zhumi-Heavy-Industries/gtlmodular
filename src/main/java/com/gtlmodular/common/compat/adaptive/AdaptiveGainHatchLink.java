package com.gtlmodular.common.compat.adaptive;

import com.gregtechceu.gtceu.api.machine.TickableSubscription;
import com.gregtechceu.gtceu.api.machine.trait.MachineTrait;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import com.gtlmodular.common.machine.fuel.GainHatchPartMachine;
import com.lowdragmc.lowdraglib.syncdata.annotation.DescSynced;
import com.lowdragmc.lowdraglib.syncdata.annotation.Persisted;
import com.lowdragmc.lowdraglib.syncdata.field.ManagedFieldHolder;
import com.xingmot.gtmadvancedhatch.api.NetDataStickHelper;
import com.xingmot.gtmadvancedhatch.api.adaptivenet.AdaptiveConstants;
import com.xingmot.gtmadvancedhatch.api.adaptivenet.AdaptiveSlave;
import com.xingmot.gtmadvancedhatch.api.adaptivenet.INetEndpoint;
import com.xingmot.gtmadvancedhatch.common.data.AHItems;

import java.util.UUID;
import java.util.function.Supplier;

public final class AdaptiveGainHatchLink extends MachineTrait
    implements GainHatchPartMachine.AdaptiveLink, INetEndpoint {

    private static final ManagedFieldHolder FIELDS = new ManagedFieldHolder(AdaptiveGainHatchLink.class);
    private static final UUID PUBLIC_OWNER = new UUID(0, 0);
    private static final String OWNER = "adaptive_net_uuid";
    private static final String FREQUENCY = "adaptive_net_frequency";

    private final AdaptiveGainHatchKind kind;
    private final AdaptiveSlave slave;
    private TickableSubscription tick;
    @Persisted
    private UUID gainNetworkOwner = PUBLIC_OWNER;
    @Persisted
    private long gainNetworkFrequency;
    @DescSynced
    private volatile int gainNetworkTier = -1;

    AdaptiveGainHatchLink(GainHatchPartMachine machine, AdaptiveGainHatchKind kind) {
        super(machine);
        this.kind = kind;
        this.slave = new AdaptiveSlave(this, AdaptiveConstants.NET_TYPE_ENERGY);
        // MachineTrait 只注册生命周期回调，持久化和同步字段走方块实体的存储。
        var rootStorage = machine.getHolder().getRootStorage();
        if (rootStorage != null) {
            rootStorage.attach(getSyncStorage());
        }
    }

    @Override
    public ManagedFieldHolder getFieldHolder() {
        return FIELDS;
    }

    @Override
    public int tier() {
        return gainNetworkTier;
    }

    @Override
    public boolean isBindingStick(ItemStack stack) {
        return AHItems.TOOL_NET_DATA_STICK.isIn(stack);
    }

    @Override
    public void bindFromPlayer(Player player) {
        bind(player, NetDataStickHelper.findBound(player));
    }

    @Override
    public void bind(Player player, ItemStack stack) {
        if (!NetDataStickHelper.isBound(stack)) {
            return;
        }
        CompoundTag tag = stack.getTag();
        if (tag == null || !tag.hasUUID(OWNER)) {
            return;
        }
        setNetwork(tag.getUUID(OWNER), tag.getLong(FREQUENCY));
        updateSubscription();
        player.displayClientMessage(
            Component.translatable("gtmadvancedhatch.machine.adaptive.export_data", tag.getString("adaptive_net_name")),
            true
        );
    }

    @Override
    public void clear(Player player) {
        setNetwork(PUBLIC_OWNER, 0);
        updateSubscription();
        player.displayClientMessage(Component.translatable("gtmadvancedhatch.machine.adaptive.clear_data"), true);
    }

    private boolean setNetwork(UUID owner, long frequency) {
        if (gainNetworkOwner.equals(owner) && gainNetworkFrequency == frequency) {
            return false;
        }
        gainNetworkOwner = owner;
        gainNetworkFrequency = frequency;
        machine.markDirty();
        return true;
    }

    @Override
    public void onMachineLoad() {
        if (getServerLevel() != null) {
            updateSubscription();
        }
    }

    @Override
    public void onMachineUnLoad() {
        stop();
    }

    private void updateSubscription() {
        if (gainNetworkFrequency == 0) {
            stop();
            return;
        }
        refresh();
        if (tick == null) {
            tick = machine.subscribeServerTick(() -> {
                if (machine.getOffsetTimer() % 20 == 0) {
                    refresh();
                }
            });
        }
    }

    private void stop() {
        if (tick != null) {
            tick.unsubscribe();
            tick = null;
        }
        slave.setUUIDAndFrequency(PUBLIC_OWNER, 0);
        gainNetworkTier = -1;
    }

    private void refresh() {
        if (!slave.setUUIDAndFrequency(gainNetworkOwner, gainNetworkFrequency)) {
            gainNetworkTier = -1;
        }
    }

    @Override
    public ServerLevel getServerLevel() {
        return machine.getLevel() instanceof ServerLevel level ? level : null;
    }

    @Override
    public BlockPos getBlockPos() {
        return machine.getPos();
    }

    @Override
    public Supplier<CompoundTag> getData() {
        return CompoundTag::new;
    }

    @Override
    public boolean encodeData(CompoundTag data) {
        CompoundTag key = data.getCompound("net_key");
        long frequency = key.getLong(FREQUENCY);
        boolean rebound = key.hasUUID(OWNER) && frequency != 0 && setNetwork(key.getUUID(OWNER), frequency);
        String tierKey = kind.dataKey();
        int tier = data.contains(tierKey, Tag.TAG_INT) ? data.getInt(tierKey) : -1;
        gainNetworkTier = kind.supportsTier(tier) ? tier : -1;
        // AdaptiveSlave 仅在重绑时保留旧连接；其他情况要重新确认频道仍由终端提供。
        return rebound;
    }

    @Override
    public boolean isEndpointRemoved() {
        return machine.getHolder().getSelf().isRemoved() || getServerLevel() == null;
    }
}
