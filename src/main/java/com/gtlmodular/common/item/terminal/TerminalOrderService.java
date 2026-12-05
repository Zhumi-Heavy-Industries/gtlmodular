package com.gtlmodular.common.item.terminal;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import appeng.api.crafting.IPatternDetails;
import appeng.api.crafting.PatternDetailsHelper;
import appeng.api.networking.crafting.CalculationStrategy;
import appeng.api.networking.crafting.ICraftingCPU;
import appeng.api.networking.crafting.ICraftingLink;
import appeng.api.networking.crafting.ICraftingPlan;
import appeng.api.networking.crafting.ICraftingService;
import appeng.api.networking.crafting.ICraftingSubmitResult;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.GenericStack;
import com.gtlmodular.GTLModular;
import com.gtlmodular.common.item.ShanhaiUltimateTerminalConfig;

import java.lang.reflect.Method;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Future;

@Mod.EventBusSubscriber(modid = GTLModular.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class TerminalOrderService {

    private static final ShanhaiTerminalMaterialService MATERIALS = new ShanhaiTerminalMaterialService();
    private static final Map<UUID, Session> SESSIONS = new ConcurrentHashMap<>();

    /** 计算/作业期间占用一张 AE 网络，避免两个终端同时抢同一个 CraftingService 的临时样板字段。 */
    private static final Map<ICraftingService, UUID> GRID_OWNERS = Collections
        .synchronizedMap(new WeakHashMap<ICraftingService, UUID>());

    private static final Map<UUID, HeldPattern> HELD = new ConcurrentHashMap<>();
    private static final long MAX_HOLD_TICKS = 12000L;

    private static final class Session {

        final ServerPlayer player;
        final ItemStack terminal;
        final ShanhaiStructurePlan plan;
        final ShanhaiTerminalAeBinding.Context ae;
        final ICraftingService service;
        final ICraftingCPU cpu;
        final TerminalTempPatternHolder holder;
        final Future<ICraftingPlan> future;
        final IPatternDetails pattern;
        final boolean graphToken;
        final long timeoutTicks;
        int ticks;

        Session(
            ServerPlayer player,
            ItemStack terminal,
            ShanhaiStructurePlan plan,
            ShanhaiTerminalAeBinding.Context ae,
            ICraftingService service,
            ICraftingCPU cpu,
            TerminalTempPatternHolder holder,
            Future<ICraftingPlan> future,
            IPatternDetails pattern,
            boolean graphToken,
            long timeoutTicks
        ) {
            this.player = player;
            this.terminal = terminal.copy();
            this.plan = plan;
            this.ae = ae;
            this.service = service;
            this.cpu = cpu;
            this.holder = holder;
            this.future = future;
            this.pattern = pattern;
            this.graphToken = graphToken;
            this.timeoutTicks = timeoutTicks;
        }
    }

    private static final class HeldPattern {

        final ICraftingService service;
        final TerminalTempPatternHolder holder;
        final IPatternDetails pattern;
        final ICraftingLink link;
        final ICraftingCPU cpu;
        final String fingerprint;
        int ticks;

        HeldPattern(
            ICraftingService service,
            TerminalTempPatternHolder holder,
            IPatternDetails pattern,
            ICraftingLink link,
            ICraftingCPU cpu,
            String fingerprint
        ) {
            this.service = service;
            this.holder = holder;
            this.pattern = pattern;
            this.link = link;
            this.cpu = cpu;
            this.fingerprint = fingerprint;
        }
    }

    private TerminalOrderService() {}

    public static boolean start(
        ServerPlayer player,
        ItemStack terminal,
        ShanhaiStructurePlan plan,
        ShanhaiTerminalAeBinding.Context ae
    ) {
        if (player == null || terminal == null || terminal.isEmpty() || plan == null || ae == null)
            return false;
        UUID terminalId = ShanhaiUltimateTerminalConfig.getTerminalUuid(terminal);
        Session existing = SESSIONS.get(terminalId);
        if (existing != null && existing.plan.fingerprint().equals(plan.fingerprint())) {
            player.sendSystemMessage(Component.literal("§e[哦鲸鲸终端] 同一结构订单已在计算/提交中，不重复创建"));
            return true;
        }
        // 同一终端的新订单：先撤掉上一张已提交但还没释放的临时样板，避免叠在同一个
        // CraftingService 上；旧会话留到真正要创建新样板时再清，避免新订单提前失败时
        HeldPattern held = HELD.get(terminalId);
        if (held != null && held.fingerprint.equals(plan.fingerprint())) {
            player.sendSystemMessage(Component.literal("§e[哦鲸鲸终端] 该结构订单已提交，等待 AE 合成完成"));
            return true;
        }
        releaseHeld(terminalId);
        TerminalMaterialRequest request = TerminalMaterialRequest.create(player, plan, ae);
        if (request.isEmpty()) return false;
        if (request.kindCount() > 128) {
            player.sendSystemMessage(
                Component.literal(
                    "§e[哦鲸鲸终端] 缺口种类过多（" + request.kindCount() + " 种），订单已跳过；请分批施工"
                )
            );
            return false;
        }
        ICraftingService service = ae.grid().getCraftingService();
        UUID gridOwner = GRID_OWNERS.get(service);
        if (gridOwner != null && !gridOwner.equals(terminalId)) {
            player.sendSystemMessage(Component.literal("§e[哦鲸鲸终端] 该 AE 网络已有临时结构订单，已回退逐材料下单"));
            return false;
        }
        ICraftingCPU orderCpu = selectOrderCpu(service);
        if (orderCpu == null) {
            player.sendSystemMessage(Component.literal("§e[哦鲸鲸终端] 没有可用的合成 CPU，已回退普通下单"));
            return false;
        }
        if (!isDirectlySubmittable(orderCpu)) {
            orderCpu = null;
        }
        List<GenericStack> inputs = request.inputs();
        long totalAmount = request.totalAmount();

        try {
            var storage = ae.grid().getStorageService().getInventory().getAvailableStacks();
            for (GenericStack input : inputs) {
                long available = storage.get(input.what());
            }
        } catch (Throwable t) {

        }

        boolean graphToken = GraphCompat.useGraph();
        ItemStack marker = TerminalOrderMarker.create(plan.target(), plan.fingerprint(), graphToken);
        ItemStack encoded = PatternDetailsHelper.encodeProcessingPattern(
            inputs.toArray(GenericStack[]::new),
            new GenericStack[] { GenericStack.fromItemStack(marker) }
        );
        IPatternDetails details = PatternDetailsHelper.decodePattern(encoded, player.level());
        if (details == null) {
            player.sendSystemMessage(Component.literal("§c[哦鲸鲸终端] 订单样板无法解码，已回退逐材料下单"));
            return false;
        }

        if (!(service instanceof TerminalTempPatternHolder holder)) return false;
        AEItemKey markerKey = AEItemKey.of(marker);
        if (markerKey == null) return false;

        Session previous = SESSIONS.remove(terminalId);
        if (previous != null) {
            cancelFuture(previous.future);
            clearPattern(previous.holder, previous.pattern);
            if (previous.service != service) releaseGrid(previous.service, terminalId);
        }
        clearPattern(holder, holder.gtlmodular$getTempPattern());
        holder.gtlmodular$setTempPattern(details);
        GRID_OWNERS.put(service, terminalId);
        try {
            Future<ICraftingPlan> future = service.beginCraftingCalculation(
                player.level(),
                ae::source,
                markerKey,
                1,
                CalculationStrategy.REPORT_MISSING_ITEMS
            );
            Session session = new Session(
                player,
                terminal,
                plan,
                ae,
                service,
                orderCpu,
                holder,
                future,
                details,
                graphToken,
                calcTimeout(request.kindCount())
            );
            SESSIONS.put(terminalId, session);
            player.sendSystemMessage(
                Component.literal(
                    "§b[哦鲸鲸终端] 已创建单个 AE 订单（" + request.kindCount() + " 种材料，共 " + totalAmount + " 份），正在计算..."
                )
            );
            return true;
        } catch (Throwable t) {
            clearPattern(holder, details);
            releaseGrid(service, terminalId);
            player.sendSystemMessage(Component.literal("§c[哦鲸鲸终端] 订单创建失败: " + t.getMessage()));
            return false;
        }
    }

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        if (!SESSIONS.isEmpty()) {
            for (Map.Entry<UUID, Session> entry : SESSIONS.entrySet()) {
                Session session = entry.getValue();
                UUID id = entry.getKey();
                if (session.player.isRemoved()) {
                    cleanup(id, session);
                    continue;
                }
                session.ticks++;
                if (session.ticks > session.timeoutTicks) {
                    session.player.sendSystemMessage(Component.literal("§c[哦鲸鲸终端] 订单计算超时"));
                    cleanup(id, session);
                    fallback(session, "订单计算超时");
                    continue;
                }
                if (!session.future.isDone()) continue;
                ICraftingPlan plan;
                try {
                    plan = session.future.get();
                } catch (Exception e) {
                    plan = null;
                }
                if (plan == null) {
                    cleanup(id, session);
                    fallback(session, "订单样板未被 AE 识别");
                    continue;
                }
                if (GraphCompat.isGraphPlan(plan) && !session.graphToken) {
                    // 不会收尾它。不要提交，回退逐材料。
                    cleanup(id, session);
                    fallback(session, "合成引擎与临时样板不匹配");
                    continue;
                }
                if (plan.simulation() || !plan.missingItems().isEmpty()) {
                    Component missing = describeMissing(plan);

                    session.player.sendSystemMessage(
                        Component.literal("§c[哦鲸鲸终端] 订单材料无法通过 AE 合成：§f").append(missing)
                    );
                    cleanup(id, session);
                    fallback(session, "单订单材料不完整");
                    continue;
                }

                ICraftingSubmitResult result;
                try {
                    result = session.service.submitJob(
                        plan, null, session.cpu, true, session.ae.source()
                    );
                } catch (Throwable t) {
                    cleanup(id, session);
                    fallback(session, "单订单提交异常: " + t.getMessage());
                    continue;
                }
                if (result.successful()) {
                    SESSIONS.remove(id, session);
                    HELD.put(
                        id,
                        new HeldPattern(
                            session.service,
                            session.holder,
                            session.pattern,
                            result.link(),
                            session.cpu,
                            session.plan.fingerprint()
                        )
                    );
                    session.player.sendSystemMessage(
                        Component.literal("§a[哦鲸鲸终端] 单个 AE 订单已提交；完成后自动施工")
                    );
                } else {
                    cleanup(id, session);
                    fallback(session, "单订单提交失败: " + result.errorCode());
                }
            }
        }
        tickHeld();
    }

    private static void tickHeld() {
        if (HELD.isEmpty()) return;
        for (Map.Entry<UUID, HeldPattern> entry : HELD.entrySet()) {
            HeldPattern held = entry.getValue();
            held.ticks++;
            boolean finished = held.link != null ? (held.link.isDone() || held.link.isCanceled()) :
                (held.cpu != null && !held.cpu.isBusy());
            // 作业结束，避免临时样板长期占着这张网络。
            if (!finished && held.ticks > 200 && held.cpu != null && !held.cpu.isBusy()) {
                finished = true;
            }
            if (!finished && held.ticks <= MAX_HOLD_TICKS) continue;
            HELD.remove(entry.getKey(), held);
            clearPattern(held.holder, held.pattern);
            releaseGrid(held.service, entry.getKey());
        }
    }

    private static void releaseHeld(UUID terminalId) {
        HeldPattern held = HELD.remove(terminalId);
        if (held == null) return;
        clearPattern(held.holder, held.pattern);
        releaseGrid(held.service, terminalId);
    }

    private static void cleanup(UUID id, Session session) {
        SESSIONS.remove(id, session);
        cancelFuture(session.future);
        clearPattern(session.holder, session.pattern);
        releaseGrid(session.service, id);
    }

    private static void clearPattern(TerminalTempPatternHolder holder, IPatternDetails pattern) {
        if (holder == null || pattern == null) return;
        if (holder.gtlmodular$getTempPattern() == pattern) {
            holder.gtlmodular$setTempPattern(null);
        }
    }

    private static void releaseGrid(ICraftingService service, UUID terminalId) {
        if (service == null) return;
        UUID owner = GRID_OWNERS.get(service);
        if (terminalId.equals(owner)) GRID_OWNERS.remove(service);
    }

    private static void cancelFuture(Future<?> future) {
        if (future == null) return;
        try {
            future.cancel(true);
        } catch (Throwable ignored) {
            // AE 计算线程取消失败不影响订单回退
        }
    }

    private static long calcTimeout(int kindCount) {
        return Math.min(6000L, 600L + 20L * Math.max(1, kindCount));
    }

    private static void fallback(Session session, String reason) {
        boolean started = ShanhaiTerminalCraftingManager.begin(
            session.player, session.terminal, session.plan, session.ae, MATERIALS
        );
        if (started) {
            TerminalAutoBuildService.allowPolling(session.terminal);
        }
        session.player.sendSystemMessage(
            Component.literal(
                started ? "§e[哦鲸鲸终端] " + reason + "，已回退到逐材料下单" : "§c[哦鲸鲸终端] " + reason + "，且逐材料下单也未启动"
            )
        );
    }

    private static ICraftingCPU selectOrderCpu(ICraftingService service) {
        ICraftingCPU ae = null;
        ICraftingCPU eco = null;
        for (ICraftingCPU cpu : service.getCpus()) {
            String name = cpu.getClass().getName();
            if (name.startsWith("appeng.me.cluster.implementations.CraftingCPUCluster")) {
                if (ae == null || (ae.isBusy() && !cpu.isBusy())) ae = cpu;
            } else if (isEcoCpuClass(name)) {
                if (!isDirectlySubmittable(cpu)) continue;
                if (eco == null || (eco.isBusy() && !cpu.isBusy())) eco = cpu;
            }
        }
        return ae != null ? ae : eco;
    }

    // NeoECOAE 包结构重构（对齐 1.21.1）后 CPU 迁至 grid.crafting.execution.cpu，旧路径保留以兼容旧版。
    private static boolean isEcoCpuClass(String name) {
        return name.startsWith("cn.dancingsnow.neoecoae.grid.crafting.execution.cpu.ECOCraftingCPU") ||
            name.startsWith("cn.dancingsnow.neoecoae.crafting.execution.ECOCraftingCPU");
    }

    private static boolean isDirectlySubmittable(ICraftingCPU cpu) {
        if (cpu == null) return false;
        String name = cpu.getClass().getName();
        if (name.startsWith("appeng.me.cluster.implementations.CraftingCPUCluster")) return true;
        if (!isEcoCpuClass(name)) return false;
        try {
            Object cluster = cpu.getClass().getMethod("getCluster").invoke(cpu);
            if (cluster == null) return false;
            Object fake = cluster.getClass().getMethod("getFakeCPU").invoke(cluster);
            if (fake == cpu) return false;
            Object active = cluster.getClass().getMethod("getActiveCPUs").invoke(cluster);
            return active instanceof Collection<?> list && list.contains(cpu);
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            return false;
        }
    }

    private static Component describeMissing(ICraftingPlan plan) {
        var missing = plan.missingItems();
        if (missing.isEmpty()) {
            return Component.literal("AE 没有给出具体缺失项（可能是样板未注册或计算被中断）");
        }
        MutableComponent text = Component.empty();
        int shown = 0;
        for (AEKey key : missing.keySet()) {
            if (shown >= 8) {
                text.append(Component.literal(" 等"));
                break;
            }
            if (shown > 0) text.append(Component.literal("、"));
            String name = key.getDisplayName().getString();
            MutableComponent item = Component.literal(name)
                .withStyle(
                    style -> style.withColor(ChatFormatting.AQUA)
                        .withUnderlined(true)
                        .withClickEvent(
                            new ClickEvent(
                                ClickEvent.Action.COPY_TO_CLIPBOARD,
                                name
                            )
                        )
                        .withHoverEvent(
                            new HoverEvent(
                                HoverEvent.Action.SHOW_TEXT,
                                Component.literal(
                                    "点击复制物品名称"
                                )
                            )
                        )
                );
            text.append(item)
                .append(
                    Component.literal(" ×" + missing.get(key))
                        .withStyle(ChatFormatting.GRAY)
                );
            shown++;
        }
        return text;
    }

    public static void cancel(ItemStack terminal) {
        if (terminal == null || terminal.isEmpty()) return;
        UUID id = ShanhaiUltimateTerminalConfig.getTerminalUuid(terminal);
        Session session = SESSIONS.remove(id);
        if (session != null) {
            cancelFuture(session.future);
            clearPattern(session.holder, session.pattern);
            releaseGrid(session.service, id);
        }
        releaseHeld(id);
    }

    private static final class GraphCompat {

        private static final Method USE_GRAPH = find(
            "org.gtlcore.gtlcore.integration.ae2.graph.CraftingEngineRouter", "useGraph"
        );
        private static final Method IS_GRAPH_PLAN = find(
            "org.gtlcore.gtlcore.integration.ae2.graph.GraphCpuController",
            "isGraphPlan",
            ICraftingPlan.class
        );

        private GraphCompat() {}

        private static Method find(String owner, String name, Class<?>... args) {
            try {
                Class<?> type = Class.forName(owner, false, TerminalOrderService.class.getClassLoader());
                return type.getMethod(name, args);
            } catch (Throwable ignored) {
                return null;
            }
        }

        static boolean useGraph() {
            if (USE_GRAPH == null) return false;
            try {
                return Boolean.TRUE.equals(USE_GRAPH.invoke(null));
            } catch (Throwable ignored) {
                return false;
            }
        }

        static boolean isGraphPlan(ICraftingPlan plan) {
            if (IS_GRAPH_PLAN == null || plan == null) return false;
            try {
                return Boolean.TRUE.equals(IS_GRAPH_PLAN.invoke(null, plan));
            } catch (Throwable ignored) {
                return false;
            }
        }
    }
}
