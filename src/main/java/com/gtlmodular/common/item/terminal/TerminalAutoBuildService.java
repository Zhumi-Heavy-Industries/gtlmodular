package com.gtlmodular.common.item.terminal;

import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.server.ServerLifecycleHooks;

import appeng.api.stacks.GenericStack;
import com.gtlmodular.GTLModular;
import com.gtlmodular.common.data.GTLModularItems;
import com.gtlmodular.common.item.ShanhaiUltimateTerminalBehavior;
import com.gtlmodular.common.item.ShanhaiUltimateTerminalConfig;

import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;

@Mod.EventBusSubscriber(modid = GTLModular.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class TerminalAutoBuildService {

    private static final int CHECK_INTERVAL_TICKS = 20;
    private static final Map<UUID, Request> REQUESTS = new ConcurrentHashMap<>();
    private static int tickCounter;

    private static final class Request {

        final UUID playerId;
        final UUID terminalId;
        final GlobalPos target;
        final String fingerprint;
        final ShanhaiStructurePlan plan;
        volatile boolean waitForOrder;
        volatile boolean completed;
        private final AtomicBoolean building = new AtomicBoolean();
        final long registeredAt = System.currentTimeMillis();

        UUID playerId() {
            return playerId;
        }

        UUID terminalId() {
            return terminalId;
        }

        GlobalPos target() {
            return target;
        }

        String fingerprint() {
            return fingerprint;
        }

        ShanhaiStructurePlan plan() {
            return plan;
        }

        boolean isBuilding() {
            return building.get();
        }

        boolean markBuilding() {
            return building.compareAndSet(false, true);
        }

        void releaseBuilding() {
            building.set(false);
        }

        Request(
            UUID playerId,
            UUID terminalId,
            GlobalPos target,
            String fingerprint,
            ShanhaiStructurePlan plan,
            boolean waitForOrder
        ) {
            this.playerId = playerId;
            this.terminalId = terminalId;
            this.target = target;
            this.fingerprint = fingerprint;
            this.plan = plan;
            this.waitForOrder = waitForOrder;
        }
    }

    private static final ShanhaiTerminalMaterialService MATERIALS = new ShanhaiTerminalMaterialService();
    private static final ShanhaiStructureExecutor EXECUTOR = new ShanhaiStructureExecutor(MATERIALS);

    private TerminalAutoBuildService() {}

    public static void register(
        ServerPlayer player, ItemStack terminal, ShanhaiStructurePlan plan
    ) {
        register(player, terminal, plan, false);
    }

    public static void register(
        ServerPlayer player,
        ItemStack terminal,
        ShanhaiStructurePlan plan,
        boolean waitForOrder
    ) {
        UUID terminalId = ShanhaiUltimateTerminalConfig.getTerminalUuid(terminal);
        REQUESTS.put(
            terminalId,
            new Request(
                player.getUUID(),
                terminalId,
                plan.target(),
                plan.fingerprint(),
                plan,
                waitForOrder
            )
        );
    }

    public static void allowPolling(ItemStack terminal) {
        if (terminal == null || terminal.isEmpty()) return;
        Request request = REQUESTS.get(ShanhaiUltimateTerminalConfig.getTerminalUuid(terminal));
        if (request != null) request.waitForOrder = false;
    }

    public static void completeOrder(GenericStack output) {
        if (!TerminalOrderMarker.isMarker(output)) return;
        long target = TerminalOrderMarker.targetPos(output);
        String fingerprint = TerminalOrderMarker.fingerprint(output);
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server == null) return;
        // 否则订单迟迟未收尾时轮询已经接管，迟到完成信号就再也找不到这个请求。
        for (Map.Entry<UUID, Request> entry : REQUESTS.entrySet()) {
            Request request = entry.getValue();
            if (request.target().pos().asLong() != target || !request.fingerprint().equals(fingerprint)) continue;
            if (request.isBuilding()) continue;
            if (request.markBuilding()) completeRequest(server, entry.getKey(), request);
            return;
        }
    }

    private static void completeRequest(MinecraftServer server, UUID key, Request request) {
        ServerPlayer player = server.getPlayerList().getPlayer(request.playerId());
        if (player == null) {
            request.releaseBuilding();
            return;
        }
        ItemStack terminal = findTerminal(player, request.terminalId());
        if (terminal.isEmpty()) {
            REQUESTS.remove(key, request);
            return;
        }
        if (!ShanhaiUltimateTerminalConfig.isAeMode(terminal) || !ShanhaiUltimateTerminalConfig.isOrderMode(terminal)) {
            REQUESTS.remove(key, request);
            return;
        }
        var ae = ShanhaiTerminalAeBinding.resolve(player, terminal);
        if (ae == null) {
            request.releaseBuilding();
            return;
        }
        ServerLevel level = server.getLevel(request.target().dimension());
        if (level == null) {
            request.releaseBuilding();
            return;
        }
        BlockPos pos = request.target().pos();
        int cx = pos.getX() >> 4;
        int cz = pos.getZ() >> 4;
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) level.getChunk(cx + dx, cz + dz);
        }
        REQUESTS.remove(key, request);
        ShanhaiStructurePlan plan = request.plan();
        ShanhaiStructureExecutor.Result result = player.isCreative() ? EXECUTOR.executeCreative(player, plan, ae) :
            EXECUTOR.execute(player, plan, ae);
        player.sendSystemMessage(
            Component.literal(
                (result.success() ? "§a" : "§c") + "[哦鲸鲸终端·订单完成] " + result.message() + "，变更 " + result.changed() + " 处"
            )
        );
        ShanhaiUltimateTerminalBehavior.sendBuildReport(player, plan, result);
    }

    public static void cancel(ItemStack terminal) {
        if (terminal == null || terminal.isEmpty()) return;
        REQUESTS.remove(ShanhaiUltimateTerminalConfig.getTerminalUuid(terminal));
    }

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || REQUESTS.isEmpty()) return;
        if (++tickCounter < CHECK_INTERVAL_TICKS) return;
        tickCounter = 0;
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server == null) return;
        Iterator<Map.Entry<UUID, Request>> iterator = REQUESTS.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<UUID, Request> entry = iterator.next();
            Request request = entry.getValue();
            if (request.isBuilding()) continue;
            if (request.waitForOrder && !request.completed) {
                if (System.currentTimeMillis() - request.registeredAt < 20_000L) continue;
            }
            ServerPlayer player = server.getPlayerList().getPlayer(request.playerId());
            if (player == null) continue;
            ItemStack terminal = findTerminal(player, request.terminalId());
            if (terminal.isEmpty()) {
                iterator.remove();
                continue;
            }
            if (
                !ShanhaiUltimateTerminalConfig.isAeMode(terminal) ||
                    !ShanhaiUltimateTerminalConfig.isOrderMode(terminal)
            ) {
                iterator.remove();
                continue;
            }
            var ae = ShanhaiTerminalAeBinding.resolve(player, terminal);
            if (ae == null) continue;
            ServerLevel level = server.getLevel(request.target().dimension());
            if (level == null) continue;
            ShanhaiStructurePlan plan = request.plan();
            var preflight = MATERIALS.preflight(plan, player, ae);
            if (!preflight.success()) continue;
            // 与订单完成信号抢锁：已开工就跳过，避免同一结构被建两次。
            if (!request.markBuilding()) continue;
            iterator.remove();
            completeRequest(server, entry.getKey(), request);
        }
    }

    private static ItemStack findTerminal(ServerPlayer player, UUID terminalId) {
        for (ItemStack stack : player.getInventory().items) {
            if (
                stack.is(GTLModularItems.WHALE_TERMINAL.get()) &&
                    ShanhaiUltimateTerminalConfig.getTerminalUuid(stack).equals(terminalId)
            ) {
                return stack;
            }
        }
        ItemStack offhand = player.getOffhandItem();
        if (
            offhand.is(GTLModularItems.WHALE_TERMINAL.get()) &&
                ShanhaiUltimateTerminalConfig.getTerminalUuid(offhand).equals(terminalId)
        ) {
            return offhand;
        }
        return ItemStack.EMPTY;
    }
}
