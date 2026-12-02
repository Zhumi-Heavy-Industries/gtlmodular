package com.gtlmodular.common.machine.requester;

import com.gregtechceu.gtceu.api.machine.TickableSubscription;

import appeng.api.networking.IGrid;
import appeng.api.networking.crafting.CalculationStrategy;
import appeng.api.networking.crafting.CraftingSubmitErrorCode;
import appeng.api.networking.crafting.ICraftingPlan;
import appeng.api.networking.crafting.ICraftingService;
import appeng.api.networking.crafting.ICraftingSubmitResult;
import appeng.api.networking.crafting.UnsuitableCpus;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.KeyCounter;
import com.gtlmodular.GTLModular;

import java.util.Arrays;
import java.util.concurrent.Future;

public final class RequesterOrderEngine {

    public static final int POLL_INTERVAL = 20;
    public static final long GRACE_TICKS = 300L;
    public static final long FAILURE_COOLDOWN = 100L;
    public static final long CALC_TIMEOUT = 400L;

    private final RequesterMachine machine;

    private Future<ICraftingPlan> pending;
    private int pendingSlot = -1;
    private AEKey pendingKey;
    private long pendingStartedAt;

    private final long[] lastInFlightSeen = new long[RequesterMachine.SLOT_COUNT];
    private final long[] retryAfter = new long[RequesterMachine.SLOT_COUNT];
    private final String[] slotReason = new String[RequesterMachine.SLOT_COUNT];

    private final long[] amountCap = new long[RequesterMachine.SLOT_COUNT];

    private static final long MIN_AUTO_SHRINK = 1L;

    private long nextPoll;
    private boolean lastOnline;
    private TickableSubscription subscription;

    public RequesterOrderEngine(RequesterMachine machine) {
        this.machine = machine;
        Arrays.fill(this.lastInFlightSeen, -1L);
        Arrays.fill(this.slotReason, "");
    }

    public void subscribe() {
        if (subscription == null || !subscription.isStillSubscribed()) {
            subscription = machine.subscribeTick(machine::engineTick);
        }
    }

    public void unsubscribe() {
        if (subscription != null) {
            subscription.unsubscribe();
            subscription = null;
        }
        cancelPending();
    }

    private void cancelPending() {
        if (pending != null && !pending.isDone()) {
            pending.cancel(true);
        }
        pending = null;
        pendingSlot = -1;
        pendingKey = null;
    }

    public void onNetworkStateChanged(boolean online) {
        lastOnline = online;
        if (!online) {
            for (int i = 0; i < RequesterMachine.SLOT_COUNT; i++) {
                if (machine.slot(i).key() != null) {
                    machine.setSlotStatus(i, RequesterMachine.STATUS_OFFLINE);
                }
            }
            machine.setBlockedText("AE 网络离线");
        }
    }

    public void tick(long gameTime) {
        if (!machine.isOnline()) {
            // 这里每次 tick 都幂等补一次（setSlotStatus / setBlockedText 自身会去重）。
            onNetworkStateChanged(false);
            return;
        }
        if (!lastOnline) {
            lastOnline = true;
            for (int i = 0; i < slotReason.length; i++) {
                if (RequesterMachine.STATUS_OFFLINE == machine.slotStatusAt(i)) {
                    slotReason[i] = "";
                }
            }
            machine.setBlockedText("");
        }

        if (pending != null) {
            if (!pending.isDone()) {
                if (gameTime - pendingStartedAt > CALC_TIMEOUT) {

                    fail(pendingSlot, gameTime, "计算超时");
                    if (pendingSlot >= 0)
                        slotReason[pendingSlot] = "合成计算超时（" + describe(pendingKey) + "）";
                    cancelPending();
                    machine.setBlockedText(composeBlockedText());
                }
                return;
            }
            completePending(gameTime);
        }

        if (gameTime < nextPoll) {
            return;
        }
        nextPoll = gameTime + POLL_INTERVAL;

        IGrid grid = machine.getMainNode().getGrid();
        if (grid == null) return;
        ICraftingService crafting = grid.getCraftingService();
        KeyCounter stored = grid.getStorageService().getCachedInventory();

        for (int slot = 0; slot < RequesterMachine.SLOT_COUNT; slot++) {
            RequesterSlot config = machine.slot(slot);
            AEKey key = config.key();
            if (key == null) {
                machine.setSlotStatus(slot, RequesterMachine.STATUS_IDLE);
                slotReason[slot] = "";
                continue;
            }
            long target = config.target();
            long have = stored.get(key);
            long inFlight = Math.max(0L, crafting.getRequestedAmount(key));
            if (inFlight > 0) lastInFlightSeen[slot] = gameTime;

            machine.setSlotStock(slot, have);

            if (target <= 0 || have >= target) {
                machine.setSlotStatus(slot, RequesterMachine.STATUS_IDLE);
                slotReason[slot] = "";
                continue;
            }
            if (inFlight > 0) {
                machine.setSlotStatus(slot, RequesterMachine.STATUS_IN_FLIGHT);
                slotReason[slot] = "";
                continue;
            }
            long seen = lastInFlightSeen[slot];
            if (seen >= 0 && gameTime - seen < GRACE_TICKS) {
                machine.setSlotStatus(slot, RequesterMachine.STATUS_IN_FLIGHT);
                slotReason[slot] = "";
                continue;
            }
            if (gameTime < retryAfter[slot]) {
                machine.setSlotStatus(slot, RequesterMachine.STATUS_BLOCKED);
                if (slotReason[slot].isEmpty()) slotReason[slot] = describe(key) + "（冷却中）";
                continue;
            }
            if (pending != null) {
                continue;
            }

            long gap = target - have - inFlight;
            if (gap <= 0) {
                machine.setSlotStatus(slot, RequesterMachine.STATUS_IDLE);
                continue;
            }
            long batch = machine.batchAt(slot);
            long request = Math.max(1L, Math.min(gap, batch));
            if (amountCap[slot] > 0L) {
                request = Math.max(MIN_AUTO_SHRINK, Math.min(request, amountCap[slot]));
            }

            if (!crafting.isCraftable(key)) {
                machine.setSlotStatus(slot, RequesterMachine.STATUS_IMPOSSIBLE);
                slotReason[slot] = describe(key) + "（无合成方式）";
                continue;
            }

            startCalculation(grid, slot, key, request, gameTime);
        }

        machine.setBlockedText(composeBlockedText());
    }

    private String composeBlockedText() {
        int count = 0;
        StringBuilder shown = new StringBuilder();
        int shownCount = 0;
        for (String reason : slotReason) {
            if (reason == null || reason.isEmpty()) continue;
            count++;
            if (shownCount < 2) {
                if (shownCount > 0) shown.append("；");
                shown.append(reason);
                shownCount++;
            }
        }
        if (count == 0) return "";
        if (count <= 2) return "需干预：" + shown;
        return "需干预（" + count + " 处）：" + shown + " 等";
    }

    private void startCalculation(IGrid grid, int slot, AEKey key, long amount, long gameTime) {
        var level = machine.getLevel();
        if (level == null) return;
        try {
            Future<ICraftingPlan> future = EcoPlanningBridge.begin(
                level,
                grid,
                machine.getActionSource(),
                key,
                amount,
                CalculationStrategy.REPORT_MISSING_ITEMS
            );
            if (future == null) {
                future = grid.getCraftingService()
                    .beginCraftingCalculation(
                        level,
                        () -> machine.getActionSource(),
                        key,
                        amount,
                        CalculationStrategy.REPORT_MISSING_ITEMS
                    );
            }
            pending = future;
            pendingSlot = slot;
            pendingKey = key;
            pendingStartedAt = gameTime;
            machine.setSlotStatus(slot, RequesterMachine.STATUS_ORDERING);
            slotReason[slot] = "";
        } catch (Throwable t) {
            GTLModular.LOGGER.warn("[ME库存补充仓] 启动合成计算失败：{}", describe(key), t);
            fail(slot, gameTime, "计算启动失败");
            cancelPending();
        }
    }

    private void completePending(long gameTime) {
        int slot = pendingSlot;
        AEKey key = pendingKey;
        Future<ICraftingPlan> future = pending;
        pending = null;
        pendingSlot = -1;
        pendingKey = null;

        ICraftingPlan plan;
        try {
            plan = future.get();
        } catch (Exception e) {
            fail(slot, gameTime, "计算异常");
            if (slot >= 0) slotReason[slot] = "合成计算异常（" + describe(key) + "）";
            machine.setBlockedText(composeBlockedText());
            return;
        }
        if (plan == null || plan.simulation() || !plan.missingItems().isEmpty()) {
            String missing = describeMissing(plan);
            fail(slot, gameTime, "方案不完整");
            machine.setSlotStatus(slot, RequesterMachine.STATUS_IMPOSSIBLE);
            if (slot >= 0) slotReason[slot] = "无法合成（缺 " + missing + "）";
            machine.setBlockedText(composeBlockedText());
            return;
        }

        IGrid grid = machine.getMainNode().getGrid();
        if (grid == null) {
            fail(slot, gameTime, "网络断开");
            if (slot >= 0) slotReason[slot] = describe(key) + "：下单时网络断开";
            machine.setBlockedText(composeBlockedText());
            return;
        }
        long biggestCpu = largestAvailableCpuStorage(grid);
        if (biggestCpu > 0L && plan.bytes() > biggestCpu) {
            long requested = plan.finalOutput().amount();
            long shrunk = Math.max(MIN_AUTO_SHRINK, requested * biggestCpu / plan.bytes());
            if (shrunk < requested) {
                amountCap[slot] = shrunk;

                startCalculation(grid, slot, key, shrunk, gameTime);
                return;
            }
        }

        ICraftingSubmitResult result = grid.getCraftingService()
            .submitJob(plan, null, null, true, machine.getActionSource());
        if (result.successful()) {
            machine.setSlotStatus(slot, RequesterMachine.STATUS_IN_FLIGHT);
            lastInFlightSeen[slot] = gameTime;
            if (slot >= 0) amountCap[slot] = 0L;

        } else {
            String reason = describeSubmitError(result);
            // 如果确实是“装不下”，再缩一档下轮重试（防止 biggestCpu 采样不准）。
            if (result.errorCode() == CraftingSubmitErrorCode.NO_SUITABLE_CPU_FOUND && slot >= 0) {
                long requested = plan.finalOutput().amount();
                long shrunk = Math.max(MIN_AUTO_SHRINK, requested / 2L);
                if (shrunk < requested) {
                    amountCap[slot] = shrunk;
                }
            }
            fail(slot, gameTime, "提交失败：" + reason);
            if (slot >= 0) {
                slotReason[slot] = describe(key) + " " + reason;
            }
            machine.setBlockedText(composeBlockedText());
        }
    }

    private static long largestAvailableCpuStorage(IGrid grid) {
        long best = 0L;
        for (var cpu : grid.getCraftingService().getCpus()) {
            if (cpu.isBusy()) continue;
            best = Math.max(best, cpu.getAvailableStorage());
        }
        return best;
    }

    private static String describeSubmitError(ICraftingSubmitResult result) {
        var code = result.errorCode();
        if (code == null) return "下单失败";
        return switch (code) {
            case INCOMPLETE_PLAN -> "无法合成（配方方案不完整）";
            case NO_CPU_FOUND -> "网络里没有合成 CPU";
            case NO_SUITABLE_CPU_FOUND -> "没有可接单的 CPU" + describeUnsuitable(result);
            case CPU_BUSY -> "合成 CPU 全部忙碌";
            case CPU_OFFLINE -> "合成 CPU 离线（未供电/未成型）";
            case CPU_TOO_SMALL -> "合成 CPU 容量不足（本单需要的字节超了）";
            case MISSING_INGREDIENT -> "缺少原料";
        };
    }

    private static String describeUnsuitable(ICraftingSubmitResult result) {
        Object detail = result.errorDetail();
        if (!(detail instanceof UnsuitableCpus cpus)) {
            return "（检查 CPU 是否供电、空闲、容量够，且自动选择模式不是“仅玩家”）";
        }
        StringBuilder sb = new StringBuilder("：");
        boolean any = false;
        if (cpus.offline() > 0) {
            sb.append(cpus.offline()).append(" 台离线");
            any = true;
        }
        if (cpus.busy() > 0) {
            if (any) sb.append("、");
            sb.append(cpus.busy()).append(" 台忙碌");
            any = true;
        }
        if (cpus.tooSmall() > 0) {
            if (any) sb.append("、");
            sb.append(cpus.tooSmall()).append(" 台容量不足");
            any = true;
        }
        if (cpus.excluded() > 0) {
            if (any) sb.append("、");
            sb.append(cpus.excluded()).append(" 台因选择模式被排除（改成“任意”或“仅机器”）");
            any = true;
        }
        return any ? sb.toString() : "（检查 CPU 供电与容量）";
    }

    private void fail(int slot, long gameTime, String reason) {
        if (slot >= 0 && slot < retryAfter.length) {
            retryAfter[slot] = gameTime + FAILURE_COOLDOWN;
            if (machine.slot(slot).key() != null) {
                machine.setSlotStatus(slot, RequesterMachine.STATUS_BLOCKED);
            }
        }
    }

    private static String describe(AEKey key) {
        return key == null ? "?" : key.getDisplayName().getString();
    }

    private static String describeMissing(ICraftingPlan plan) {
        if (plan == null) return "计算未返回方案";
        var missing = plan.missingItems();
        if (missing.isEmpty()) return "方案被判定为模拟（材料不足）";
        StringBuilder sb = new StringBuilder();
        int shown = 0;
        for (var entry : missing) {
            if (shown >= 3) {
                sb.append(" 等 ").append(missing.size()).append(" 项");
                break;
            }
            if (shown > 0) sb.append("、");
            sb.append(entry.getKey().getDisplayName().getString())
                .append(" ×")
                .append(entry.getLongValue());
            shown++;
        }
        return sb.toString();
    }
}
