package com.gtlmodular.client.gui.terminal.print;

import java.util.List;

import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gtlmodular.client.gui.terminal.print.TerminalTheme.Fam;
import com.gtlmodular.common.compat.structuretier.IStructureTierMachine;
import com.gtlmodular.common.compat.structuretier.StructureTierTrait;
import com.gtlmodular.common.compat.structuretier.TierCost;
import com.gtlmodular.network.GTLModularNetwork;
import com.gtlmodular.network.StructureUpgradeActionPacket;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;

import static com.gtlmodular.client.gui.terminal.print.TerminalV3Theme.*;

/**
 * 哦鲸鲸终端「结构升级」面板 —— 扫描机器后在左下角弹出入口，点开选一级 / 二级结构。
 *
 * <p>两种升级方式由机器自己决定（{@code tierRequirement}）：
 * <ul>
 *   <li><b>直接升级</b>：成本为空，点「升级」立即解锁，不扣任何材料；</li>
 *   <li><b>提交材料</b>：列出材料清单与已付进度，付不清则部分付款、等级不动。</li>
 * </ul>
 *
 * <p><b>结构即状态</b>：升级只是解锁，机器改用完整图案判定；玩家把二级扩展段搭齐才真正升到二级。
 * 所以面板上「已解锁 · 待施工」是正常状态，不是失败。
 *
 * <p>状态全部从服务端机器的 {@link StructureTierTrait} 现读（等级字段 {@code @DescSynced}），
 * 面板不缓存等级；操作经 {@link StructureUpgradeActionPacket} 交服务端校验后执行。
 *
 * <p>★ 2026-12-05：二级面板整体放大 1/3（{@link #SCALE}），标题条 / 字号 / 行高 / 内边距同比放大；
 * 面板宽度按放大后的字体实测内容宽度，并夹在舞台可用区内，长文本一律裁到可用列宽，避免溢出压字。
 */
final class TerminalUpgradePanel {

    /** 等级只有 1 / 2 两档，命中表按固定两行预分配。 */
    static final int MIN_TIER = 1;
    static final int MAX_TIER = 2;

    /** 二级面板整体放大倍率（用户要求 +1/3）。 */
    static final float SCALE = 4f / 3f;

    /** 左下角入口卡：与结构层数浮窗同宽，紧贴它下方。 */
    static final float ENTRY_X = 24f;
    static final float ENTRY_W = 311f;
    static final float ENTRY_H = 88f;
    /** 入口卡与结构层数浮窗之间的间隙。 */
    static final float ENTRY_GAP = 14f;

    /** 舞台可用区（与 TerminalV3Screen 的 STAGE_X / RIGHT_X 同一口径）。 */
    static final float AREA_LEFT = 355f + 8f;
    static final float AREA_RIGHT = 1523f - 8f;
    static final float AVAIL_W = AREA_RIGHT - AREA_LEFT;

    /** 放大后的基准宽度（原 735 × 4/3）。 */
    static final float MIN_W = 735f * SCALE;
    static final float MAX_W = AVAIL_W;

    /** 面板纵向位置固定，放大后仍从同一顶部基线往下排。 */
    static final float PANEL_Y = 174f;

    static final float PAD_X = 18f * SCALE;
    static final float HEAD_H = 40f * SCALE;
    static final float ROW_H = 34f * SCALE;
    static final float COST_ROW_H = 30f * SCALE;
    /** 面板正文起点（标题条之下）。 */
    static final float BODY_Y = HEAD_H + 14f * SCALE;
    /** 机器名 + 状态行占的高度。 */
    static final float TITLE_H = 34f * SCALE;
    /** 升级方式说明区高度（直接升级 / 提交材料标题）。 */
    static final float MODE_H = 46f * SCALE;
    /** 一级 / 二级按钮尺寸（随面板同比放大）。 */
    static final float ACTION_W = 118f * SCALE;
    static final float ACTION_H = 20f * SCALE;
    /** 底部状态条预留高度。 */
    static final float FOOT_H = 44f * SCALE;

    private TerminalUpgradePanel() {}

    /** 面板当前绑定的机器状态；没有可升级机器时 {@code machine} 为 null。 */
    record State(BlockPos pos, String machineName, int activeTier, int unlockedTier,
                 int minTier, int maxTier, boolean nextFree, List<TierCost> costs, long[] paid) {

        boolean maxed() {
            return unlockedTier >= maxTier;
        }

        /** 升级段已解锁但结构还没搭齐。 */
        boolean pendingBuild() {
            return unlockedTier > activeTier;
        }
    }

    /** 读当前绑定的控制器；不是结构分级机器就返回 null（不显示入口）。 */
    static State read(BlockPos boundPos, String machineName) {
        Minecraft mc = Minecraft.getInstance();
        if (boundPos == null || mc.level == null) return null;
        if (!(MetaMachine.getMachine(mc.level, boundPos) instanceof IStructureTierMachine machine)) return null;
        StructureTierTrait trait = machine.getStructureTierTrait();
        if (trait == null) return null;

        List<TierCost> costs = trait.nextCosts();
        long[] paid = new long[costs.size()];
        for (int i = 0; i < costs.size(); i++) {
            paid[i] = trait.paid(i);
        }
        return new State(boundPos, machineName, trait.getStructureTier(), trait.getUnlockedTier(),
                trait.getMinTier(), trait.getMaxTier(), trait.isNextFree(), costs, paid);
    }

    // ────────────────────────────── 尺寸 / 几何（绘制与命中共用）

    private static String statusText(State state) {
        return "当前 T" + state.activeTier() + " · 已解锁 T" + state.unlockedTier()
                + " / 上限 T" + state.maxTier();
    }

    /**
     * 按放大后的字体实测内容宽度，夹在舞台可用区内。
     *
     * <p>基准宽度 = 原面板 735 × 4/3；内容真正更宽时才继续加宽，最多到可用区宽度。
     * 面板内部所有文本列都按返回值再裁切，因此不会出现文字压到边框外。
     */
    static float panelWidth(State state) {
        if (state == null) return MIN_W;
        float content = 0f;
        content = Math.max(content, TerminalFonts.mixedWidth(
                Fam.SANS, 17f * SCALE, state.machineName(), 0f));
        content = Math.max(content, TerminalFonts.mixedWidth(
                Fam.MONO, 10f * SCALE, statusText(state), 0.8f));
        // 两档结构行：标签 + 状态 + 右侧按钮
        float rowForTag = 130f * SCALE
                + TerminalFonts.mixedWidth(Fam.SANS, 10f * SCALE, "已解锁 · 可选回", 0f)
                + 16f * SCALE + 32f * SCALE + ACTION_W;
        content = Math.max(content, rowForTag);
        if (!state.maxed() && !state.nextFree()) {
            for (TierCost cost : state.costs()) {
                String name = costName(cost);
                content = Math.max(content, 22f * SCALE + 16f + 12f * SCALE + 20f
                        + TerminalFonts.mixedWidth(Fam.SANS, 12f * SCALE, name, 0f) + 90f * SCALE);
            }
        }
        content = Math.max(content, TerminalFonts.mixedWidth(
                Fam.SANS, 12f * SCALE, "直接升级 · 不需要提交材料", 0f));
        return Math.min(MAX_W, Math.max(MIN_W, content + 2f * PAD_X + 2f));
    }

    /** 面板水平位置：在舞台可用区内居中（夹住，绝不压右侧常驻栏）。 */
    static float panelX(State state) {
        float w = panelWidth(state);
        return AREA_LEFT + Math.max(0f, (AVAIL_W - w) * 0.5f);
    }

    static float closeW() {
        return TerminalFonts.mixedWidth(Fam.SANS, 12f * SCALE, "× 收起", 0f) + 20f * SCALE;
    }

    static float closeX(float panelW) {
        return panelW - 14f * SCALE - closeW();
    }

    static float closeY() {
        return 6f * SCALE;
    }

    static float closeH() {
        return 18f * SCALE;
    }

    static float actionX(float panelW) {
        return panelW - 32f * SCALE - ACTION_W;
    }

    /** 某一档那一行的 y（面板局部坐标）——命中表与绘制共用，保证两者不漂。 */
    static float tierRowY(int tier) {
        return BODY_Y + TITLE_H + (tier - MIN_TIER) * ROW_H;
    }

    static float actionY(int tier) {
        return tierRowY(tier) + 5f * SCALE;
    }

    /** 某一档按钮是否可点：当前生效档不可点；已解锁的可点回；下一档可升级。 */
    static boolean tierClickable(State state, int tier) {
        return state != null && tier != state.activeTier() && tier <= state.unlockedTier() + 1
                && tier >= state.minTier() && tier <= state.maxTier();
    }

    /** 发升级 / 降级包：目标档高于已解锁 ⇒ 升级，否则是选回低档。 */
    static void act(State state, int targetTier) {
        if (!tierClickable(state, targetTier)) return;
        StructureUpgradeActionPacket.Action action = targetTier > state.unlockedTier()
                ? StructureUpgradeActionPacket.Action.UPGRADE
                : StructureUpgradeActionPacket.Action.DOWNGRADE;
        GTLModularNetwork.CHANNEL.sendToServer(new StructureUpgradeActionPacket(state.pos(), action));
    }

    // ────────────────────────────── 左下角入口

    /**
     * 画左下角入口卡（位置由调用方给出：默认贴在结构层数浮窗下方）。
     *
     * @param hover 鼠标是否悬停在入口上
     */
    static void drawEntry(TerminalV3Screen.P p, State state, boolean open, boolean hover, float y) {
        float x = ENTRY_X, w = ENTRY_W, h = ENTRY_H;
        p.rect(x, y, w, h, CARD);
        p.outline(x, y, w, h, open || hover ? COBALT : INK);
        // v4 风格硬阴影（右下两块矩形，不用模糊）。
        p.rect(x + w + 1f, y + 4f, 3f, h, SH);
        p.rect(x + 4f, y + h + 1f, w, 3f, SH);
        p.rect(x + 1f, y + 1f, w - 2f, 30f, INK);
        p.tm(Fam.MONO, 10f, "UPGRADE // 结构升级", x + 13f, y + 15f, 1.8f, INVERSE, true);

        String badge = state.maxed() ? "MAX" : "T" + state.unlockedTier() + "/" + state.maxTier();
        float bw = TerminalFonts.mixedWidth(Fam.MONO, 9f, badge, 1.08f, Fam.SANS) + 14f;
        float bx = x + w - 12f - bw;
        p.rect(bx, y + 9f, bw, 14f, state.maxed() ? LIME : INVERSE);
        p.t(Fam.MONO, 9f, badge, bx + 7f, y + 12f, 1.08f, INK);

        p.tm(Fam.SANS, 15f, TerminalFonts.clip(Fam.SANS, 15f, state.machineName(), w - 26f),
                x + 13f, y + 44f, 0f, INK, true);
        String hint = state.maxed()
                ? "结构已满级 · 无需操作"
                : state.pendingBuild() ? "已解锁 · 请搭齐二级结构" : "点击选择一级 / 二级结构";
        p.tm(Fam.SANS, 11f, hint, x + 13f, y + 66f, 0f, state.pendingBuild() ? ORANGE_DEEP : MUTE);
    }

    // ────────────────────────────── 展开面板

    static float panelHeight(State state) {
        int costRows = state.maxed() || state.nextFree() ? 0 : state.costs().size();
        return BODY_Y + TITLE_H + (MAX_TIER - MIN_TIER + 1) * ROW_H + 12f * SCALE
                + MODE_H + costRows * COST_ROW_H + FOOT_H;
    }

    /**
     * 画展开的结构升级面板：一级 / 二级两档可选，提交材料的列出清单与已付进度。
     *
     * <p>按钮命中由 {@code TerminalV3Screen} 的预分配命中表负责，这里只画。
     */
    static void drawPanel(TerminalV3Screen.P p, State state) {
        final float s = SCALE;
        float w = panelWidth(state);
        float x = panelX(state);
        float y = PANEL_Y;
        float h = panelHeight(state);
        float innerW = w - 2f * PAD_X;

        p.rect(x, y, w, h, CARD);
        p.outline(x, y, w, h, INK);
        // v4 风格硬阴影（右下两块矩形，不用模糊）。
        p.rect(x + w + 1f, y + 4f, 3f, h, SH);
        p.rect(x + 4f, y + h + 1f, w, 3f, SH);
        p.rect(x + 1f, y + 1f, w - 2f, HEAD_H, INK);
        p.tm(Fam.MONO, 10f * s, "UPGRADE // 结构升级", x + 15f * s, y + 15f * s, 1.8f, INVERSE, true);

        // 「× 收起」与命中表同一位置（local closeX/closeY/closeW/closeH）。
        float cx = x + closeX(w);
        float cy = y + closeY();
        float cw = closeW();
        float ch = closeH();
        p.rect(cx, cy, cw, ch, INK);
        p.outline(cx, cy, cw, ch, INVERSE);
        p.tm(Fam.SANS, 12f * s, "× 收起", cx + 10f * s, cy + 4f * s, 0f, INVERSE);

        float statusW = TerminalFonts.mixedWidth(Fam.MONO, 10f * s, statusText(state), 0.8f);
        float nameMaxW = Math.max(40f, innerW - statusW - 16f * s);
        p.tm(Fam.SANS, 17f * s,
                TerminalFonts.clip(Fam.SANS, 17f * s, state.machineName(), nameMaxW),
                x + PAD_X, y + BODY_Y + 4f * s, 0f, INK, true);
        p.tmr(Fam.MONO, 10f * s, statusText(state),
                x + w - PAD_X, y + BODY_Y + 10f * s, 0.8f, MUTE, false);

        // ── 一级 / 二级 两档结构
        for (int tier = MIN_TIER; tier <= MAX_TIER; tier++) {
            boolean current = tier == state.activeTier();
            boolean unlocked = tier <= state.unlockedTier();
            float ry = y + tierRowY(tier);

            p.rect(x + PAD_X, ry, innerW, ROW_H - 4f * s,
                    current ? LIME16 : (unlocked ? PAPER : TAB));
            p.outline(x + PAD_X, ry, innerW, ROW_H - 4f * s, current ? LIME : LINE);

            p.tm(Fam.SANS, 13f * s, tier + " 级结构",
                    x + 32f * s, ry + 8f * s, 0f, unlocked ? INK : MUTE, true);
            String tag = current ? "当前生效"
                    : tier < state.unlockedTier() ? "已解锁 · 可选回"
                    : tier == state.unlockedTier() + 1 ? "待升级" : "未解锁";
            p.tm(Fam.SANS, 10f * s,
                    TerminalFonts.clip(Fam.SANS, 10f * s, tag, actionX(w) - 146f * s - 10f * s),
                    x + 130f * s, ry + 10f * s, 0f, current ? INK : MUTE);

            boolean clickable = tierClickable(state, tier);
            String action = current ? "—"
                    : tier < state.unlockedTier() ? "选回这一级"
                    : tier == state.unlockedTier() + 1 ? "升级到这一级" : "需先升上一级";
            float ax = x + actionX(w);
            float ay = y + actionY(tier);
            p.rect(ax, ay, ACTION_W, ACTION_H, clickable ? INK : TAB);
            p.tc(Fam.SANS, 11f * s,
                    TerminalFonts.clip(Fam.SANS, 11f * s, action, ACTION_W - 8f * s),
                    ax + ACTION_W / 2f, ay + 4f * s, 0f, clickable ? INVERSE : MUTE);
        }

        float cyBody = y + BODY_Y + TITLE_H + (MAX_TIER - MIN_TIER + 1) * ROW_H + 12f * s;

        // ── 升级方式 / 提交材料清单
        if (state.maxed()) {
            p.tm(Fam.SANS, 12f * s, "结构已满级 · 无需操作", x + PAD_X, cyBody + 6f * s, 0f, MUTE);
        } else if (state.nextFree()) {
            p.tm(Fam.SANS, 12f * s, "直接升级 · 不需要提交材料",
                    x + PAD_X, cyBody + 6f * s, 0f, INK, true);
            p.tm(Fam.SANS, 10f * s, "升级后把二级扩展段搭齐，机器自动升到二级",
                    x + PAD_X, cyBody + 26f * s, 0f, MUTE);
        } else {
            p.tm(Fam.SANS, 12f * s, "提交材料", x + PAD_X, cyBody + 6f * s, 0f, INK, true);
            p.tm(Fam.SANS, 10f * s, "付不清会记下已付部分，补齐后再点一次升级",
                    x + PAD_X, cyBody + 26f * s, 0f, MUTE);
            float ry0 = cyBody + MODE_H;
            float amountW = 90f * s;
            float nameColW = innerW - 22f * s - 16f - 12f * s - 20f - amountW;
            for (int i = 0; i < state.costs().size(); i++) {
                TierCost cost = state.costs().get(i);
                float ry = ry0 + i * COST_ROW_H;
                ItemStack icon = cost.displayStack();
                if (!icon.isEmpty()) {
                    p.g.renderItem(icon, Math.round(x + 22f * s), Math.round(ry + 4f * s));
                }
                String name = costName(cost);
                p.tm(Fam.SANS, 12f * s,
                        TerminalFonts.clip(Fam.SANS, 12f * s, name, Math.max(40f, nameColW)),
                        x + 46f * s, ry + 8f * s, 0f, cost.isResolvable() ? INK : CRIMSON);

                long need = cost.getAmount();
                long paid = i < state.paid().length ? state.paid()[i] : 0L;
                String amount = paid > 0 ? paid + " / " + need : "× " + need;
                p.tmr(Fam.MONO, 12f * s, amount, x + w - 22f * s, ry + 9f * s, 0f,
                        paid >= need ? INK : (paid > 0 ? ORANGE_DEEP : MUTE), false);
                if (!cost.isResolvable()) {
                    p.tm(Fam.SANS, 10f * s, "物品未注册",
                            x + w - 22f * s - amountW - 100f * s, ry + 10f * s, 0f, CRIMSON);
                }
                p.hline(x + PAD_X, x + w - PAD_X, ry + COST_ROW_H - 1f, LINE2);
            }
        }

        // ── 底部状态条
        float by = y + h - 30f * s;
        if (state.pendingBuild()) {
            p.tm(Fam.SANS, 11f * s,
                    TerminalFonts.clip(Fam.SANS, 11f * s,
                            "已解锁 T" + state.unlockedTier() + " · 二级扩展段还没搭齐，机器会失形等待施工",
                            innerW),
                    x + PAD_X, by, 0f, ORANGE_DEEP);
        } else {
            p.tm(Fam.SANS, 11f * s,
                    TerminalFonts.clip(Fam.SANS, 11f * s,
                            "等级存在每台机器自己的存档里，不会串到别的机器", innerW),
                    x + PAD_X, by, 0f, MUTE);
        }
    }

    private static String costName(TierCost cost) {
        ItemStack icon = cost.displayStack();
        return icon.isEmpty() ? cost.getItemId() : icon.getHoverName().getString();
    }
}
