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
 * 哦鲸鲸终端「结构升级」面板 —— 扫描机器后在<b>左下角</b>弹出入口，点开选一级 / 二级结构。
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
 */
final class TerminalUpgradePanel {

    /** 等级只有 1 / 2 两档，命中表按固定两行预分配。 */
    static final int MIN_TIER = 1;
    static final int MAX_TIER = 2;

    /** 左下角入口卡：与结构层数浮窗同宽，叠在它上方。 */
    static final float ENTRY_X = 24f;
    static final float ENTRY_Y = 574f;
    static final float ENTRY_W = 311f;
    static final float ENTRY_H = 88f;

    static final float PANEL_W = 735f;
    static final float PANEL_X = 561.5f;
    static final float PANEL_Y = 174f;

    /** 一级 / 二级按钮的宽度（命中表预分配用，与绘制同一常量）。 */
    static final float ACTION_W = 118f;

    private static final float HEAD_H = 40f;
    private static final float ROW_H = 34f;
    private static final float COST_ROW_H = 30f;
    /** 面板正文起点（标题条之下）。 */
    private static final float BODY_Y = HEAD_H + 14f;
    /** 机器名 + 状态行占的高度。 */
    private static final float TITLE_H = 34f;
    /** 升级方式说明区高度（直接升级 / 提交材料标题）。 */
    private static final float MODE_H = 46f;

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

    /** 某一档那一行的 y（面板局部坐标）——命中表与绘制共用，保证两者不漂。 */
    static float tierRowY(int tier) {
        return BODY_Y + TITLE_H + (tier - MIN_TIER) * ROW_H;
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
     * 画左下角入口卡。
     *
     * @param hover 鼠标是否悬停在入口上
     */
    static void drawEntry(TerminalV3Screen.P p, State state, boolean open, boolean hover) {
        float x = ENTRY_X, y = ENTRY_Y, w = ENTRY_W, h = ENTRY_H;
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

        p.tm(Fam.SANS, 15f, state.machineName(), x + 13f, y + 44f, 0f, INK, true);
        String hint = state.maxed()
                ? "结构已满级 · 无需操作"
                : state.pendingBuild() ? "已解锁 · 请搭齐二级结构" : "点击选择一级 / 二级结构";
        p.tm(Fam.SANS, 11f, hint, x + 13f, y + 66f, 0f, state.pendingBuild() ? ORANGE_DEEP : MUTE);
    }

    // ────────────────────────────── 展开面板

    static float panelHeight(State state) {
        int costRows = state.maxed() || state.nextFree() ? 0 : state.costs().size();
        return BODY_Y + TITLE_H + (MAX_TIER - MIN_TIER + 1) * ROW_H + 12f
                + MODE_H + costRows * COST_ROW_H + 44f;
    }

    /**
     * 画展开的结构升级面板：一级 / 二级两档可选，提交材料的列出清单与已付进度。
     *
     * <p>按钮命中由 {@code TerminalV3Screen} 的预分配命中表负责，这里只画。
     */
    static void drawPanel(TerminalV3Screen.P p, State state) {
        float x = PANEL_X, y = PANEL_Y;
        float h = panelHeight(state);

        p.rect(x, y, PANEL_W, h, CARD);
        p.outline(x, y, PANEL_W, h, INK);
        // v4 风格硬阴影（右下两块矩形，不用模糊）。
        p.rect(x + PANEL_W + 1f, y + 4f, 3f, h, SH);
        p.rect(x + 4f, y + h + 1f, PANEL_W, 3f, SH);
        p.rect(x + 1f, y + 1f, PANEL_W - 2f, 30f, INK);
        p.tm(Fam.MONO, 10f, "UPGRADE // 结构升级", x + 15f, y + 15f, 1.8f, INVERSE, true);

        // 「× 收起」与命中表里的 upgradeCloseHit 同一位置。
        float closeW = TerminalFonts.mixedWidth(Fam.SANS, 12f, "× 收起", 0f, Fam.SANS) + 20f;
        float cx = x + PANEL_W - 14f - closeW;
        p.rect(cx, y + 6f, closeW, 18f, INK);
        p.outline(cx, y + 6f, closeW, 18f, INVERSE);
        p.tm(Fam.SANS, 12f, "× 收起", cx + 10f, y + 9f, 0f, INVERSE);

        p.tm(Fam.SANS, 17f, state.machineName(), x + 18f, y + BODY_Y + 4f, 0f, INK, true);
        p.tmr(Fam.MONO, 10f, "当前 T" + state.activeTier() + " · 已解锁 T" + state.unlockedTier()
                        + " / 上限 T" + state.maxTier(),
                x + PANEL_W - 18f, y + BODY_Y + 10f, 0.8f, MUTE, false);

        // ── 一级 / 二级 两档结构
        for (int tier = MIN_TIER; tier <= MAX_TIER; tier++) {
            boolean current = tier == state.activeTier();
            boolean unlocked = tier <= state.unlockedTier();
            float ry = y + tierRowY(tier);

            p.rect(x + 18f, ry, PANEL_W - 36f, ROW_H - 4f,
                    current ? LIME16 : (unlocked ? PAPER : TAB));
            p.outline(x + 18f, ry, PANEL_W - 36f, ROW_H - 4f, current ? LIME : LINE);

            p.tm(Fam.SANS, 13f, tier + " 级结构", x + 32f, ry + 8f, 0f, unlocked ? INK : MUTE, true);
            String tag = current ? "当前生效"
                    : tier < state.unlockedTier() ? "已解锁 · 可选回"
                    : tier == state.unlockedTier() + 1 ? "待升级" : "未解锁";
            p.tm(Fam.SANS, 10f, tag, x + 130f, ry + 10f, 0f, current ? INK : MUTE);

            boolean clickable = tierClickable(state, tier);
            String action = current ? "—"
                    : tier < state.unlockedTier() ? "选回这一级"
                    : tier == state.unlockedTier() + 1 ? "升级到这一级" : "需先升上一级";
            float ax = x + PANEL_W - 32f - ACTION_W;
            p.rect(ax, ry + 5f, ACTION_W, 20f, clickable ? INK : TAB);
            p.tc(Fam.SANS, 11f, action, ax + ACTION_W / 2f, ry + 9f, 0f, clickable ? INVERSE : MUTE);
        }

        float cy = y + BODY_Y + TITLE_H + (MAX_TIER - MIN_TIER + 1) * ROW_H + 12f;

        // ── 升级方式 / 提交材料清单
        if (state.maxed()) {
            p.tm(Fam.SANS, 12f, "结构已满级 · 无需操作", x + 18f, cy + 6f, 0f, MUTE);
        } else if (state.nextFree()) {
            p.tm(Fam.SANS, 12f, "直接升级 · 不需要提交材料", x + 18f, cy + 6f, 0f, INK, true);
            p.tm(Fam.SANS, 10f, "升级后把二级扩展段搭齐，机器自动升到二级",
                    x + 18f, cy + 26f, 0f, MUTE);
        } else {
            p.tm(Fam.SANS, 12f, "提交材料", x + 18f, cy + 6f, 0f, INK, true);
            p.tm(Fam.SANS, 10f, "付不清会记下已付部分，补齐后再点一次升级",
                    x + 18f, cy + 26f, 0f, MUTE);
            float ry0 = cy + MODE_H;
            for (int i = 0; i < state.costs().size(); i++) {
                TierCost cost = state.costs().get(i);
                float ry = ry0 + i * COST_ROW_H;
                ItemStack icon = cost.displayStack();
                if (!icon.isEmpty()) {
                    p.g.renderItem(icon, Math.round(x + 22f), Math.round(ry + 4f));
                }
                String name = icon.isEmpty() ? cost.getItemId() : icon.getHoverName().getString();
                p.tm(Fam.SANS, 12f, TerminalFonts.clip(Fam.SANS, 12f, name, 420f),
                        x + 46f, ry + 8f, 0f, cost.isResolvable() ? INK : CRIMSON);

                long need = cost.getAmount();
                long paid = i < state.paid().length ? state.paid()[i] : 0L;
                String amount = paid > 0 ? paid + " / " + need : "× " + need;
                p.tmr(Fam.MONO, 12f, amount, x + PANEL_W - 22f, ry + 9f, 0f,
                        paid >= need ? INK : (paid > 0 ? ORANGE_DEEP : MUTE), false);
                if (!cost.isResolvable()) {
                    p.tm(Fam.SANS, 10f, "物品未注册", x + PANEL_W - 190f, ry + 10f, 0f, CRIMSON);
                }
                p.hline(x + 18f, x + PANEL_W - 18f, ry + COST_ROW_H - 1f, LINE2);
            }
        }

        // ── 底部状态条
        float by = y + h - 30f;
        if (state.pendingBuild()) {
            p.tm(Fam.SANS, 11f, "已解锁 T" + state.unlockedTier()
                    + " · 二级扩展段还没搭齐，机器会失形等待施工", x + 18f, by, 0f, ORANGE_DEEP);
        } else {
            p.tm(Fam.SANS, 11f, "等级存在每台机器自己的存档里，不会串到别的机器",
                    x + 18f, by, 0f, MUTE);
        }
    }
}
