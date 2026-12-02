package com.gtlmodular.common.ae;

import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.machine.feature.multiblock.IMultiPart;
import com.gregtechceu.gtceu.api.machine.multiblock.MultiblockControllerMachine;
import com.gregtechceu.gtceu.integration.ae2.machine.feature.IGridConnectedMachine;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;

import appeng.api.implementations.blockentities.IWirelessAccessPoint;
import appeng.api.networking.GridHelper;
import appeng.api.networking.IGrid;
import appeng.api.networking.IGridConnection;
import appeng.api.networking.IGridNode;
import appeng.api.networking.IInWorldGridNodeHost;
import appeng.api.networking.IManagedGridNode;
import appeng.api.networking.pathing.ControllerState;
import appeng.items.tools.powered.WirelessTerminalItem;
import appeng.me.helpers.IGridConnectedBlockEntity;
import com.gtlmodular.common.machine.MoltenModuleHostMachine;
import org.gtlcore.gtlcore.api.machine.multiblock.IModularMachineModule;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;

public final class AeWirelessBroadcast {

    private static final String TAG_DIM = "aeBroadcastDim";
    private static final String TAG_POS = "aeBroadcastPos";

    private static final int MAINTENANCE_INTERVAL_TICKS = 20;

    private static final int RANGE_R = 96;
    private static final int RANGE_VER = 64;
    private static final int RANGE_CHUNKS_PER_MAINTENANCE = 16;

    private final MoltenModuleHostMachine host;

    private ResourceLocation boundDim;
    private BlockPos boundPos;

    private final Map<Long, IGridConnection> connections = new LinkedHashMap<>();

    private final Map<Long, IGridConnection> rangeConnections = new LinkedHashMap<>();

    private int rangeChunkCursor;

    private IGridNode bridgeNode;

    private long lastMaintenanceTick = Long.MIN_VALUE;
    private boolean maintenanceQueued = true;

    private boolean loggedOnline;
    private boolean loggedNoBinding;

    /** 换绑确认：已绑定时，潜行右键只提示；10 秒内再点一次才真正换绑，避免静默覆盖。 */
    private GlobalPos pendingRebind;

    private long pendingRebindUntil;

    public AeWirelessBroadcast(MoltenModuleHostMachine host) {
        this.host = host;
    }

    public void onPlaced(LivingEntity entity, ItemStack stack) {
        if (!(entity instanceof Player player) || player.level().isClientSide()) {
            return;
        }
        GlobalPos link = findTerminalLink(player);
        if (link == null) {
            if (!loggedNoBinding) {
                loggedNoBinding = true;
            }
            return;
        }
        bind(link, player);
    }

    public void rebindFromPlayer(Player player) {
        GlobalPos link = findTerminalLink(player);
        if (link == null) {
            if (player instanceof ServerPlayer sp) {
                sp.displayClientMessage(Component.literal("§c没有找到已绑定的 AE 无线终端"), true);
            }
            return;
        }
        // 已绑到别的网络时必须二段确认：第一次只提示，10 秒内再点一次才换，避免误触静默串网。
        if (isBound() && !isSameBinding(link)) {
            long now = host.getLevel() == null ? 0L : host.getLevel().getGameTime();
            boolean confirming = pendingRebind != null && now <= pendingRebindUntil && isSameLink(pendingRebind, link);
            if (!confirming) {
                pendingRebind = link;
                pendingRebindUntil = now + 200L;
                if (player instanceof ServerPlayer sp) {
                    sp.displayClientMessage(
                        Component.literal(
                            "§e地心已绑定 §f" + boundDim + " " + boundPos.toShortString() + "§e；确定换成 §f" +
                                link.dimension().location() + " " + link.pos().toShortString() + "§e 请 10 秒内再潜行右键一次"
                        ),
                        true
                    );
                }
                return;
            }
        }
        pendingRebind = null;
        bind(link, player);
    }

    private boolean isSameBinding(GlobalPos link) {
        return boundDim != null && boundPos != null && boundDim.equals(link.dimension().location()) &&
            boundPos.equals(link.pos());
    }

    private static boolean isSameLink(GlobalPos a, GlobalPos b) {
        return a.dimension().equals(b.dimension()) && a.pos().equals(b.pos());
    }

    private void bind(GlobalPos link, Player player) {
        Level hostLevel = host.getLevel();
        if (hostLevel != null && !link.dimension().equals(hostLevel.dimension())) {

            if (player instanceof ServerPlayer sp) {
                sp.displayClientMessage(Component.literal("§c无线终端绑定的无线访问点与地心不在同一维度，无法绑定"), true);
            }
            return;
        }
        this.boundDim = link.dimension().location();
        this.boundPos = link.pos();
        this.maintenanceQueued = true;
        this.loggedNoBinding = false;
        host.markDirty();

        if (player instanceof ServerPlayer sp) {
            sp.displayClientMessage(
                Component.literal(
                    "§b已绑定 AE 无线网络：§f" + boundDim + " §7" + boundPos.toShortString()
                ),
                true
            );
        }
    }

    private static GlobalPos findTerminalLink(Player player) {
        GlobalPos held = linkOf(player.getMainHandItem());
        if (held == null) {
            held = linkOf(player.getOffhandItem());
        }
        if (held != null) {
            return held;
        }
        var inventory = player.getInventory();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            GlobalPos link = linkOf(inventory.getItem(slot));
            if (link != null) {
                return link;
            }
        }
        return null;
    }

    private static GlobalPos linkOf(ItemStack stack) {
        if (stack.isEmpty() || !(stack.getItem() instanceof WirelessTerminalItem terminal)) {
            return null;
        }
        return terminal.getLinkedPosition(stack);
    }

    public void tick() {
        Level level = host.getLevel();
        if (!(level instanceof ServerLevel) || level.isClientSide) {
            return;
        }
        long now = level.getGameTime();
        if (!maintenanceQueued && now - lastMaintenanceTick < MAINTENANCE_INTERVAL_TICKS) {
            return;
        }
        maintenanceQueued = false;
        lastMaintenanceTick = now;
        maintain();
    }

    public void onModuleChanged() {
        this.maintenanceQueued = true;
    }

    public void onHostFormed() {
        this.maintenanceQueued = true;
    }

    public void dropAll() {
        for (IGridConnection connection : connections.values()) {
            destroyQuietly(connection);
        }
        connections.clear();
        for (IGridConnection connection : rangeConnections.values()) {
            destroyQuietly(connection);
        }
        rangeConnections.clear();
        rangeChunkCursor = 0;
        bridgeNode = null;
        loggedOnline = false;
    }

    private void maintain() {
        if (!host.isFormed() || !(host.getLevel() instanceof ServerLevel)) {
            dropAll();
            publish("未成形");
            return;
        }
        if (boundDim == null || boundPos == null) {
            dropAll();
            publish("未绑定（放置时携带已绑定的 AE 无线终端）");
            return;
        }
        // 持久化的绑定也要再核一次维度：/setblock、NBT 复制、结构工具都可能把 BE NBT 带到别的维度，
        if (!boundDim.equals(host.getLevel().dimension().location())) {
            dropAll();
            publish("未绑定（绑定维度与主机不符）");
            return;
        }
        IGridNode bridge = resolveBridgeNode();
        if (bridge == null) {
            dropAll();
            publish("离线（绑定网络不可用）");
            return;
        }
        if (bridge != bridgeNode) {
            for (IGridConnection connection : connections.values()) {
                destroyQuietly(connection);
            }
            connections.clear();
            for (IGridConnection connection : rangeConnections.values()) {
                destroyQuietly(connection);
            }
            rangeConnections.clear();
            rangeChunkCursor = 0;
            bridgeNode = bridge;
        }
        if (host.getModules().isEmpty()) {
            for (IGridConnection connection : connections.values()) {
                destroyQuietly(connection);
            }
            connections.clear();
            for (IGridConnection connection : rangeConnections.values()) {
                destroyQuietly(connection);
            }
            rangeConnections.clear();
            publish("待机（未连接模块）");
            loggedOnline = false;
            return;
        }

        Map<Long, IGridNode> desired = collectModuleNodes();

        for (Iterator<Map.Entry<Long, IGridConnection>> it = connections.entrySet().iterator(); it.hasNext();) {
            Map.Entry<Long, IGridConnection> entry = it.next();
            if (!desired.containsKey(entry.getKey())) {
                destroyQuietly(entry.getValue());
                it.remove();
            }
        }

        int linked = 0;
        int skipped = 0;
        for (Map.Entry<Long, IGridNode> entry : desired.entrySet()) {
            if (ensureConnection(entry.getKey(), entry.getValue(), bridge)) {
                linked++;
            } else {
                skipped++;
            }
        }

        maintainRange(bridge);

        int rangeLinked = rangeConnections.size();
        int totalLinked = linked + rangeLinked;
        String text = "在线：广播 " + totalLinked + " 路 ME 节点";
        if (rangeLinked > 0) {
            text += "（其中楼内范围 " + rangeLinked + "）";
        }
        if (skipped > 0) {
            text += "（跳过已接线 " + skipped + "）";
        }
        publish(text, totalLinked);
        if (totalLinked > 0 && !loggedOnline) {
            loggedOnline = true;
        }
    }

    // 楼内范围接管（分区块游标扫描，避免一次性遍历大楼卡服）

    private void maintainRange(IGridNode bridge) {
        Level level = host.getLevel();
        if (!(level instanceof ServerLevel serverLevel)) {
            return;
        }
        BlockPos center = host.getPos();
        int x0 = center.getX() - RANGE_R, x1 = center.getX() + RANGE_R;
        int y0 = center.getY() - RANGE_VER, y1 = center.getY() + RANGE_VER;
        int z0 = center.getZ() - RANGE_R, z1 = center.getZ() + RANGE_R;
        int chx0 = x0 >> 4, chx1 = x1 >> 4;
        int chz0 = z0 >> 4, chz1 = z1 >> 4;
        int nx = chx1 - chx0 + 1;
        int nz = chz1 - chz0 + 1;
        int total = nx * nz;
        if (total <= 0) {
            return;
        }
        if (rangeChunkCursor < 0 || rangeChunkCursor >= total) {
            rangeChunkCursor = 0;
        }
        int end = Math.min(total, rangeChunkCursor + RANGE_CHUNKS_PER_MAINTENANCE);
        for (int i = rangeChunkCursor; i < end; i++) {
            int cx = chx0 + (i % nx);
            int cz = chz0 + (i / nx);
            scanChunkForWireless(serverLevel, cx, cz, x0, x1, y0, y1, z0, z1, bridge);
        }
        rangeChunkCursor = end >= total ? 0 : end;

        for (Iterator<Map.Entry<Long, IGridConnection>> it = rangeConnections.entrySet().iterator(); it.hasNext();) {
            Map.Entry<Long, IGridConnection> entry = it.next();
            BlockPos pos = BlockPos.of(entry.getKey());
            if (!serverLevel.isLoaded(pos)) {
                destroyQuietly(entry.getValue());
                it.remove();
                continue;
            }
            BlockEntity be = serverLevel.getBlockEntity(pos);
            if (!(be instanceof IInWorldGridNodeHost)) {
                destroyQuietly(entry.getValue());
                it.remove();
            }
        }
    }

    private void scanChunkForWireless(
        ServerLevel level,
        int chunkX,
        int chunkZ,
        int x0,
        int x1,
        int y0,
        int y1,
        int z0,
        int z1,
        IGridNode bridge
    ) {
        LevelChunk chunk = level.getChunkSource().getChunkNow(chunkX, chunkZ);
        if (chunk == null) {
            return;
        }
        for (BlockEntity blockEntity : new ArrayList<>(chunk.getBlockEntities().values())) {
            BlockPos pos = blockEntity.getBlockPos();
            if (
                pos.getX() < x0 || pos.getX() > x1 || pos.getY() < y0 || pos.getY() > y1 || pos.getZ() < z0 ||
                    pos.getZ() > z1
            ) {
                continue;
            }
            if (!(blockEntity instanceof IInWorldGridNodeHost) && !(blockEntity instanceof IGridConnectedBlockEntity)) {
                continue;
            }
            long key = pos.asLong();
            if (connections.containsKey(key)) {
                // 模块/主机部件由精确路径处理，避免重复连线
                continue;
            }
            if (blockEntity.getBlockPos().equals(host.getPos())) {
                continue;
            }
            try {
                scanBlockEntityForWireless(key, blockEntity, bridge);
            } catch (RuntimeException ignored) {}
        }
    }

    private void scanBlockEntityForWireless(long key, BlockEntity blockEntity, IGridNode bridge) {
        if (blockEntity instanceof IGridConnectedBlockEntity gridConnected) {
            try {
                IManagedGridNode managed = gridConnected.getMainNode();
                IGridNode node = managed == null ? null : managed.getNode();
                if (node != null && tryRangeConnect(key, node, bridge)) {
                    return;
                }
            } catch (RuntimeException ignored) {}
        }
        if (blockEntity instanceof IInWorldGridNodeHost nodeHost) {
            for (Direction side : Direction.values()) {
                try {
                    IGridNode node = nodeHost.getGridNode(side);
                    if (node != null && tryRangeConnect(key, node, bridge)) {
                        return;
                    }
                } catch (RuntimeException ignored) {}
            }
        }
    }

    private boolean tryRangeConnect(long key, IGridNode node, IGridNode bridge) {
        if (node == bridge) {
            return false;
        }
        IGridConnection existing = rangeConnections.get(key);
        if (existing != null) {
            try {
                IGridNode other = existing.getOtherSide(bridge);
                if (other != null && other.getGrid() == bridge.getGrid()) {
                    return true;
                }
            } catch (RuntimeException ignored) {}
            destroyQuietly(existing);
            rangeConnections.remove(key);
        }
        try {
            IGrid targetGrid = node.getGrid();
            IGrid bridgeGrid = bridge.getGrid();
            if (targetGrid == bridgeGrid) {
                return true;
            }
            if (targetGrid.size() > 1 && hasController(targetGrid)) {
                return false;
            }
            rangeConnections.put(key, GridHelper.createConnection(bridge, node));

            return true;
        } catch (RuntimeException ignored) {
            return false;
        }
    }

    private static boolean hasController(IGrid grid) {
        try {
            var pathing = grid.getPathingService();
            return pathing != null && pathing.getControllerState() != ControllerState.NO_CONTROLLER;
        } catch (RuntimeException ignored) {
            return true;
        }
    }

    private IGridNode resolveBridgeNode() {
        MinecraftServer server = host.getLevel() instanceof ServerLevel sl ? sl.getServer() : null;
        if (server == null || boundDim == null || boundPos == null) {
            return null;
        }
        ServerLevel level = server.getLevel(ResourceKey.create(Registries.DIMENSION, boundDim));
        if (level == null || !level.isLoaded(boundPos)) {
            return null;
        }
        BlockEntity blockEntity = level.getBlockEntity(boundPos);
        if (!(blockEntity instanceof IWirelessAccessPoint accessPoint) || !accessPoint.isActive()) {
            return null;
        }
        IGridNode node = accessPoint.getActionableNode();
        if (node == null || !node.isActive()) {
            return null;
        }
        return node;
    }

    private Map<Long, IGridNode> collectModuleNodes() {
        Map<Long, IGridNode> desired = new LinkedHashMap<>();
        collectParts(host, desired);
        for (IModularMachineModule<MoltenModuleHostMachine, ?> module : host.getModules()) {
            if (!module.isFormed() || !(module instanceof MultiblockControllerMachine controller)) {
                continue;
            }
            collectParts(controller, desired);
        }
        return desired;
    }

    private static void collectParts(
        MultiblockControllerMachine controller, Map<Long, IGridNode> desired
    ) {
        for (IMultiPart part : controller.getParts()) {
            if (!(part instanceof MetaMachine partMachine) || !(part instanceof IGridConnectedMachine gridMachine)) {
                continue;
            }
            IManagedGridNode managedNode = gridMachine.getMainNode();
            if (managedNode == null) {
                continue;
            }
            IGridNode node = managedNode.getNode();
            if (node == null) {
                continue;
            }
            desired.put(partMachine.getPos().asLong(), node);
        }
    }

    private boolean ensureConnection(long key, IGridNode target, IGridNode bridge) {
        IGridConnection existing = connections.get(key);
        if (existing != null) {
            try {
                if (existing.getOtherSide(bridge) == target && target.getGrid() == bridge.getGrid()) {
                    return true;
                }
            } catch (RuntimeException ignored) {}
            destroyQuietly(existing);
            connections.remove(key);
        }
        try {
            IGrid targetGrid = target.getGrid();
            IGrid bridgeGrid = bridge.getGrid();
            if (targetGrid == bridgeGrid) {
                return true;
            }
            if (targetGrid.size() > 1) {
                return false;
            }
            connections.put(key, GridHelper.createConnection(bridge, target));
            return true;
        } catch (RuntimeException error) {

            return false;
        }
    }

    private static boolean isConnectionAttached(IGridConnection connection) {
        try {
            IGridNode a = connection.a();
            IGridNode b = connection.b();
            return a != null && b != null && a.getConnections().contains(connection) &&
                b.getConnections().contains(connection);
        } catch (RuntimeException ignored) {
            return false;
        }
    }

    private static void destroyQuietly(IGridConnection connection) {
        if (!isConnectionAttached(connection)) {
            return;
        }
        try {
            connection.destroy();
        } catch (RuntimeException ignored) {}
    }

    private void publish(String status) {
        publish(status, connections.size());
    }

    private void publish(String status, int activeLinks) {
        String text = status;
        if (boundDim != null && boundPos != null) {
            text += " · 绑定 " + boundDim.getPath() + " " + boundPos.toShortString();
        }
        host.setAeBroadcastStatus(text, activeLinks);
    }

    public void save(CompoundTag tag) {
        if (boundDim != null && boundPos != null) {
            tag.putString(TAG_DIM, boundDim.toString());
            tag.putLong(TAG_POS, boundPos.asLong());
        }
    }

    public void load(CompoundTag tag) {
        dropAll();
        this.pendingRebind = null;
        this.boundDim = null;
        this.boundPos = null;
        if (tag.contains(TAG_DIM) && tag.contains(TAG_POS)) {
            ResourceLocation dim = ResourceLocation.tryParse(tag.getString(TAG_DIM));
            if (dim != null) {
                this.boundDim = dim;
                this.boundPos = BlockPos.of(tag.getLong(TAG_POS));
            }
        }
        this.maintenanceQueued = true;
        this.loggedOnline = false;
    }

    public boolean isBound() {
        return boundDim != null && boundPos != null;
    }

    public ResourceLocation getBoundDim() {
        return boundDim;
    }

    public BlockPos getBoundPos() {
        return boundPos;
    }
}
