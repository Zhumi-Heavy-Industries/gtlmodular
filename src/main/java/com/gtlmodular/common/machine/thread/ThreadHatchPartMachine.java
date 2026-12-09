package com.gtlmodular.common.machine.thread;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.gui.widget.IntInputWidget;
import com.gregtechceu.gtceu.api.machine.IMachineBlockEntity;
import com.gregtechceu.gtceu.api.machine.feature.multiblock.IMultiPart;
import com.gregtechceu.gtceu.api.machine.multiblock.part.MultiblockPartMachine;

import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;

import com.gtlmodular.common.machine.fuel.GainHatchPartMachine;
import com.lowdragmc.lowdraglib.gui.widget.LabelWidget;
import com.lowdragmc.lowdraglib.gui.widget.Widget;
import com.lowdragmc.lowdraglib.gui.widget.WidgetGroup;
import com.lowdragmc.lowdraglib.syncdata.annotation.DescSynced;
import com.lowdragmc.lowdraglib.syncdata.field.ManagedFieldHolder;

import java.util.List;

/**
 * <b>线程仓</b>（{@code gtlmodular:thread_hatch_<tier>}）—— 给多方块控制器提供可配置线程数的部件仓。
 *
 * <h2>它是什么</h2>
 * <p>一台 GTCEu 的<b>部件仓（PartMachine）</b>：贴着多方块外壳放，给控制器提供<b>线程数</b>。
 * 注册 UV / UHV / UEV / UIV / UXV / OpV / MAX 共 7 档。
 *
 * <h2>界面</h2>
 * <p>部件自带的 main UI 主页 = 数量配置面板（1 ~ 本档上限），没有别的配置页。
 * 曾经在左列挂过「并行重复配方 / 独立线程」两个 Toggle，0.3.649 撤除：
 * 线程调度已整体交给 ADD 的机器模式（并发 / 均分 / 极限），这两个开关不再参与任何判定。
 *
 * <h2>数值存哪</h2>
 * <ul>
 *   <li>线程数带 LDLib 的 {@code @DescSynced}（服务端权威 → 客户端显示；控件回调在服务端执行）；</li>
 *   <li>落盘走 {@link #saveCustomPersistedData}/{@link #loadCustomPersistedData} 的追加键
 *       {@code GTLModularThreadCount}，老存档没有该键 ⇒ 回落成本档上限；</li>
 *   <li>读档夹区间 {@code 1..上限}（上限由电压档位决定，见 {@link #threadsForTier(int)}）。</li>
 * </ul>
 *
 * <h2>线程数口径</h2>
 * <p>上限公式：{@code 1 << (tier - LuV)}
 * ⇒ <b>UV=4 / UHV=8 / UEV=16 / UIV=32 / UXV=64 / OpV=128 / MAX=256</b>；
 * {@link #getThreads()} 返回的是<b>当前设定值</b>（不是满档），控制器按它求和。
 *
 * <p>「增强版核心」（GTL-Enhancedcore）接管机器线程时按方法名/鸭子类型读 {@link #getThreadCount()}，
 * 与 {@link #getThreads()} 同值，不会产生两套口径。
 */
public class ThreadHatchPartMachine extends GainHatchPartMachine implements IMultiPart, IThreadHatchPart {

    /**
     * LDLib 托管字段表：本类新挂的 {@code @DescSynced} 字段要靠它登记，
     * 父级 holder 取 {@link MultiblockPartMachine} 那一层（{@code TieredPartMachine} 自己没有）。
     */
    public static final ManagedFieldHolder MANAGED_FIELD_HOLDER =
            new ManagedFieldHolder(ThreadHatchPartMachine.class, MultiblockPartMachine.MANAGED_FIELD_HOLDER);

    @Override
    public ManagedFieldHolder getFieldHolder() {
        return MANAGED_FIELD_HOLDER;
    }

    // ---------------- 存档键（追加键，老存档没有就回落默认值） ----------------

    private static final String TAG_THREADS = "GTLModularThreadCount";

    /** 当前设定的线程数（1 ~ {@link #getMaxThreads()}）。服务端权威，客户端只读。 */
    @DescSynced
    private int threadCount;

    /**
     * @param holder 机器方块实体（GTCEu 标准）
     * @param tier   电压档位（{@code GTValues.UV..MAX}），决定线程数上限
     */
    public ThreadHatchPartMachine(IMachineBlockEntity holder, int tier) {
        super(holder, tier);
        // 默认 = 本档上限（与首版的固定值逐字一致，老存档不掉线程）
        this.threadCount = threadsForTier(tier);
    }

    // ---------------- IThreadHatchPart ----------------

    /** 当前设定值（不是满档）；未激活（自适配终端未绑定/未满额）⇒ 0。 */
    @Override
    public int getThreads() {
        return isGainActive() ? configuredThreads() : 0;
    }

    private int configuredThreads() {
        return Math.max(1, Math.min(getMaxThreads(), threadCount));
    }

    /**
     * 线程仓的原始线程数（当前设定值）。
     *
     * <p>3.6 里这个方法是 gtladditions {@code IThreadModifierPart} 的口子；3.3-fix15 没有该接口，
     * 保留同名方法供「增强版核心」那套体系按方法名/鸭子类型读取，口径仍是 {@link #getThreads()}。
     */
    public int getThreadCount() {
        return getThreads();
    }

    @Override
    public int getMaxThreads() {
        return threadsForTier(getTier());
    }

    // ---------------- 设值（只在服务端真正改） ----------------

    /** 设置线程数；越界自动夹到 {@code 1..本档上限}。 */
    public void setThreadCount(int value) {
        int clamped = Math.max(1, Math.min(getMaxThreads(), value));
        if (clamped == threadCount) {
            return;
        }
        this.threadCount = clamped;
        if (!isRemote()) {
            markDirty();
        }
    }

    // ---------------- 存读档 ----------------

    @Override
    public void saveCustomPersistedData(CompoundTag tag, boolean forDrop) {
        super.saveCustomPersistedData(tag, forDrop);
        tag.putInt(TAG_THREADS, threadCount);
    }

    @Override
    public void loadCustomPersistedData(CompoundTag tag) {
        super.loadCustomPersistedData(tag);
        int max = threadsForTier(settingTier());
        // 缺键 ⇒ 保持构造器给的「本档上限」；有键 ⇒ 夹回 1..上限（档位变了也不会越界）
        this.threadCount = tag.contains(TAG_THREADS)
                ? Math.max(1, Math.min(max, tag.getInt(TAG_THREADS)))
                : max;
    }

    // ---------------- 控制器界面里的补行（IThreadHatchPart 的信息口径） ----------------

    /**
     * 控制器界面里显示：「可为机器提供 %s 线程的并行」+ 当前设定值。
     *
     * <p>用 {@code IMultiPart#addMultiText}（部件给控制器的补行），
     * <b>不写</b> {@code IMultiPart.super.addMultiText(...)}（历史坑：编译失败）。
     */
    @Override
    public void addMultiText(List<Component> textList) {
        if (appendInactiveStatus(textList)) {
            return;
        }
        textList.add(Component.translatable("gtlmodular.thread_hatch.tooltip", getThreads())
                .withStyle(ChatFormatting.GRAY));
        textList.add(Component.translatable("gtlmodular.thread_hatch.setting",
                        getThreads(), getMaxThreads())
                .withStyle(ChatFormatting.DARK_GRAY));
    }

    // ---------------- 界面 ----------------

    /**
     * 部件自带的 fancy UI 主页（右手空手右键本仓打开）：
     * 一页「标题 + 数量输入框（1 ~ 本档上限）」，没有别的说明行。
     */
    @Override
    public Widget createUIWidget() {
        WidgetGroup group = new WidgetGroup(0, 0, 130, 40);
        // 本 LDLib 版本的 LabelWidget 只收 String / Component / Supplier&lt;String&gt;（javap 现读）。
        group.addWidget(new LabelWidget(6, 4,
                Component.translatable("gtlmodular.thread_hatch.config.title").getString()));
        // 1 ~ 本档上限 的数量输入框（+/− 按钮 + Ctrl/Shift 加速由控件自带）。
        group.addWidget(new IntInputWidget(6, 18, 118, 18,
                this::configuredThreads, this::setThreadCount)
                .setMin(1).setMax(getMaxThreads()));
        return group;
    }

    /**
     * 线程数公式：{@code 1 << (tier - LuV)}，恒 &ge; 1。
     *
     * <p>档位低于 LuV（正常注册不会出现）时按 1 条处理，避免负数移位；
     * {@code steps >= 30} 时夹到 int 上限，免得以后接进 {@code MAX} 之后的新档位时移位炸掉。
     */
    public static int threadsForTier(int tier) {
        int steps = Math.max(0, tier - GTValues.LuV);
        if (steps >= 30) {
            return Integer.MAX_VALUE;
        }
        return 1 << steps;
    }
}
