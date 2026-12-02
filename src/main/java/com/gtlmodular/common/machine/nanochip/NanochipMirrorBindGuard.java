package com.gtlmodular.common.machine.nanochip;

import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.machine.feature.multiblock.IMultiPart;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;

import org.gtlcore.gtlcore.common.machine.multiblock.part.ae.MEPatternBufferPartMachineBase;
import org.gtlcore.gtlcore.common.machine.multiblock.part.ae.MEPatternBufferProxyPartMachine;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;

public final class NanochipMirrorBindGuard {

    public static final boolean ENABLED = true;

    public static final int RETRY_INTERVAL_TICKS = 100;

    public static final int MAX_ATTEMPTS = 8;

    public static final int MAX_CONSECUTIVE_FAILURES = 3;

    /** 一条诊断行里最多列几个结构里的样板总成（避免大机器刷长行）。 */
    private static final int DIAG_MAX_BUFFERS = 4;

    private int attempts;

    private int consecutiveFailures;

    private boolean halted;

    private int cooldown;

    private long lastAttemptTick = -1L;

    private String lastOutcome;

    private NanochipMirrorBindGuard() {}

    public static NanochipMirrorBindGuard create() {
        return new NanochipMirrorBindGuard();
    }

    public void tick(NanochipAssemblyComplexMachine host) {
        if (!ENABLED) {
            return;
        }
        if (cooldown > 0) {
            cooldown--;
        }
        try {
            State now = readState(host);
            if (now == null) {
                return;
            }
            if (now.lostCount() <= 0) {
                consecutiveFailures = 0;
                return;
            }
            if (halted || attempts >= MAX_ATTEMPTS || cooldown > 0 || now.level == null) {
                return;
            }
            cooldown = RETRY_INTERVAL_TICKS;
            attempts++;
            lastAttemptTick = now.level.getGameTime();
            int sent = 0;
            for (LostRecord lost : now.lostRecords()) {
                for (BlockPos pos : lost.positions()) {
                    sent += rebind(lost.buffer(), now.level, pos);
                }
            }
            State after = readState(host);
            boolean ok = after != null && after.lostCount() <= 0 && after.proxiesTotal > 0;
            int proxiesNow = after == null ? now.proxiesTotal : after.proxiesTotal;
            lastOutcome = "请求重建 " + sent + " 处 → 已入链 " + proxiesNow + " 条";
            if (ok) {
                consecutiveFailures = 0;

            } else {
                consecutiveFailures++;

                if (consecutiveFailures >= MAX_CONSECUTIVE_FAILURES) {
                    halted = true;
                }
            }
        } catch (RuntimeException | LinkageError e) {

        }
    }

    public static State readState(NanochipAssemblyComplexMachine host) {
        if (!host.isFormed()) {
            return null;
        }
        Level level = host.getLevel();
        if (level == null) {
            return null;
        }
        List<MEPatternBufferPartMachineBase> buffers = new ArrayList<>(2);
        List<IMultiPart> parts = host.getParts();
        if (parts != null) {
            for (IMultiPart part : parts) {
                if (part instanceof MEPatternBufferPartMachineBase buffer && !buffers.contains(buffer)) {
                    buffers.add(buffer);
                }
            }
        }
        // 主机自己不可能同时是样板仓部件 ⇒ 该分支本就不可能成立，删除（行为不变）。
        if (buffers.isEmpty()) {
            return null;
        }
        State st = new State(level, buffers.size());
        for (MEPatternBufferPartMachineBase buffer : buffers) {
            int recorded;
            int proxies;
            List<BlockPos> positions = null;
            try {
                positions = buffer.getBoundProxyPositions();
                recorded = positions == null ? 0 : positions.size();
            } catch (RuntimeException e) {
                recorded = -1;
            }
            try {
                Set<MEPatternBufferProxyPartMachine> connected = buffer.getProxies();
                proxies = connected == null ? -1 : connected.size();
            } catch (RuntimeException e) {
                proxies = -1;
            }
            st.recordedTotal += Math.max(0, recorded);
            st.proxiesTotal += Math.max(0, proxies);
            st.readFailure |= recorded < 0 || proxies < 0;
            if (st.bufferNotes.size() < DIAG_MAX_BUFFERS) {
                st.bufferNotes.add(
                    buffer.getPos().toShortString() + "[记录=" + (recorded < 0 ? "未读到" : recorded) + ",已入链=" +
                        (proxies < 0 ? "未读到" : proxies) + ']'
                );
            }
            if (recorded > 0 && proxies == 0 && positions != null) {
                st.lostRecords.add(new LostRecord(buffer, positions));
                st.lostCount++;
            }
        }
        return st;
    }

    private static int rebind(MEPatternBufferPartMachineBase buffer, Level level, BlockPos pos) {
        if (pos == null || buffer == null) {
            return 0;
        }
        try {
            MetaMachine machine = MetaMachine.getMachine(level, pos);
            if (machine instanceof MEPatternBufferProxyPartMachine proxy) {
                proxy.setBuffer(buffer.getPos());
                return 1;
            }
        } catch (RuntimeException | LinkageError e) {

        }
        return 0;
    }

    public String describe(NanochipAssemblyComplexMachine host, State st) {
        if (st == null) {
            return "镜像绑定=未读取（未成形 / 零件表为空） @" + host.getPos();
        }
        StringBuilder sb = new StringBuilder(180);
        sb.append("样板总成=")
            .append(st.bufferCount)
            .append(" 台")
            .append("，上游镜像表：记录=")
            .append(st.recordedTotal)
            .append(" / 已入链=")
            .append(st.proxiesTotal)
            .append(st.readFailure ? "（有格未读到）" : "")
            .append("，断链台数=")
            .append(st.lostCount)
            .append("，明细=")
            .append(st.bufferNotes)
            .append("，上次尝试=")
            .append(lastAttemptTick < 0 ? "无" : String.valueOf(lastAttemptTick))
            .append("（")
            .append(lastOutcome == null ? "尚未尝试" : lastOutcome)
            .append("）")
            .append("，尝试=")
            .append(attempts)
            .append('/')
            .append(MAX_ATTEMPTS)
            .append(halted ? "（已停机）" : "")
            .append("，gameTime=")
            .append(st.levelForDiag() == null ? -1L : st.levelForDiag().getGameTime());
        return sb.toString();
    }

    public int attemptsForDiag() {
        return attempts;
    }

    public boolean haltedForDiag() {
        return halted;
    }

    public static final class State {

        private final Level level;

        private int bufferCount;

        private int recordedTotal;

        private int proxiesTotal;

        /** 有没有哪一格没读到（true ⇒ 这一份快照里的 0 不可信、显示层要照实说）。 */
        private boolean readFailure;

        private int lostCount;

        private final List<LostRecord> lostRecords = new ArrayList<>(2);

        private final List<String> bufferNotes = new ArrayList<>(DIAG_MAX_BUFFERS);

        private State(Level level, int bufferCount) {
            this.level = level;
            this.bufferCount = bufferCount;
        }

        public boolean lost() {
            return lostCount > 0;
        }

        public int lostCount() {
            return lostCount;
        }

        public List<LostRecord> lostRecords() {
            return Collections.unmodifiableList(lostRecords);
        }

        public int bufferCount() {
            return bufferCount;
        }

        public int recordedTotal() {
            return recordedTotal;
        }

        public int proxiesTotal() {
            return proxiesTotal;
        }

        public boolean readFailure() {
            return readFailure;
        }

        public List<String> bufferNotes() {
            return Collections.unmodifiableList(bufferNotes);
        }

        private Level levelForDiag() {
            return level;
        }
    }

    public record LostRecord(MEPatternBufferPartMachineBase buffer, List<BlockPos> positions) {

        /** 防御性拷贝 ⇒ 快照发布后不可能被上游集合的后续变动改到。 */
        public LostRecord {
            positions = positions == null ? List.of() : List.copyOf(positions);
        }
    }
}
