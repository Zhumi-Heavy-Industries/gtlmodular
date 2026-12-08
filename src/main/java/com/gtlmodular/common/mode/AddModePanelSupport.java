package com.gtlmodular.common.mode;

import com.gregtechceu.gtceu.api.gui.fancy.ConfiguratorPanel;
import com.gregtechceu.gtceu.api.gui.fancy.FancyMachineUIWidget;
import com.gregtechceu.gtceu.api.gui.fancy.IFancyConfigurator;
import com.gtladd.gtladditions.api.machine.IGTLAddMachine;
import com.gtladd.gtladditions.api.machine.gui.GTLAddMultiRecipeMachineConfigurator;
import com.gtlmodular.common.machine.thread.ThreadHatchQuota;
import com.gtlmodular.mixin.ConfiguratorPanelTabAccessor;
import com.lowdragmc.lowdraglib.gui.widget.Widget;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * 「GTLADD 机器配置」页的<b>挂载点</b>（不再每帧改页签）。
 *
 * <h2>为什么必须改成“挂载这一刻决定”</h2>
 * <p>旧实现（0.3.640~0.3.642 的 {@code AddModePanelGate} + {@code ConfiguratorPanelGateMixin}）
 * 在<b>客户端每帧绘制前</b>往面板里加/删页签。后果是三条同时发生：
 * <ul>
 *   <li>控件树只在客户端多出/少了几个 widget ⇒ 服务端与客户端的控件下标错位，
 *       点击回包（{@code writeClientAction} / {@code readUpdateInfo} 都按“第几个控件”寻址）
 *       落到别的控件上 ⇒ <b>配方最短耗时、模式按钮、批处理开关全都点不动</b>；</li>
 *   <li>面板高度变了却没人重算 {@code setSelfPosition}（只有 {@code FancyMachineUIWidget.setupFancyUI}
 *       会算一次）⇒ 后来挂上的页签<b>凸出到面板外</b>；</li>
 *   <li>增强版机器本来由 ADD 自己的 {@code attachConfigurators} 挂好了这一页，
 *       却因为“没线程仓 ⇒ 不需要”被<b>客户端删掉</b> ⇒ 页签位置<b>整个消失</b>。</li>
 * </ul>
 *
 * <p>现在改在 {@code ConfiguratorPanel.attachConfigurators} 这一个入口上做<b>一次性</b>处理：
 * 服务端与客户端都会走同一条路（{@code FancyMachineUIWidget} 的控件树是双端各自创建的），
 * 因此控件下标永远一致，面板高度也在这之后再读，位置自然正确。
 *
 * <h2>口径（用户规格）</h2>
 * <ul>
 *   <li><b>本身已有 ADD 模式的机器</b>（ADD 原生）：页签归它自己，一个字节都不动；
 *       线程仓只额外提供线程数，最终线程取 {@code max(机器自身, 仓)}。</li>
 *   <li><b>本身没有 ADD 模式的机器</b>（本模组机器、增强版复合机器）：
 *       装了线程仓且结构成形 ⇒ 提供这一页（含模式与时长）；
 *       没装 ⇒ 不挂这一页（也不留空白占位）。</li>
 * </ul>
 */
public final class AddModePanelSupport {

    private static final String CONFIGURATOR = GTLAddMultiRecipeMachineConfigurator.class.getName();

    /** 面板 → 控制器。面板生命周期短，用弱键避免残留。 */
    private static final Map<ConfiguratorPanel, Object> OWNERS =
            Collections.synchronizedMap(new WeakHashMap<>());

    /** 防重入：本类自己调 {@code attachConfigurators} 时不再套一层。 */
    private static final ThreadLocal<Boolean> ATTACHING = ThreadLocal.withInitial(() -> Boolean.FALSE);

    private static final Field FANCY_MAIN_PAGE = findMainPageField();

    private AddModePanelSupport() {
    }

    /**
     * 挂载前过滤：本身没有 ADD 模式且没有线程仓 ⇒ 把 ADD 配置页摘掉。
     *
     * @return 过滤后的数组（可能原样返回，绝不返回 {@code null}）
     */
    public static IFancyConfigurator[] filter(ConfiguratorPanel panel, IFancyConfigurator[] configurators) {
        if (configurators == null || configurators.length == 0 || isAttaching()) {
            return configurators;
        }
        Object machine = resolveMachine(panel);
        if (machine == null || !AddModeOwnership.gated(machine) || hasThreadHatch(machine)) {
            return configurators;
        }
        List<IFancyConfigurator> kept = null;
        for (int i = 0; i < configurators.length; i++) {
            if (isAddModeConfigurator(configurators[i])) {
                if (kept == null) {
                    kept = new ArrayList<>(configurators.length);
                    for (int j = 0; j < i; j++) {
                        kept.add(configurators[j]);
                    }
                }
            } else if (kept != null) {
                kept.add(configurators[i]);
            }
        }
        return kept == null ? configurators : kept.toArray(new IFancyConfigurator[0]);
    }

    /**
     * 挂载后补齐：本身没有 ADD 模式但装了线程仓 ⇒ 补上这一页（只在缺的时候补）。
     */
    public static void ensure(ConfiguratorPanel panel) {
        if (isAttaching()) {
            return;
        }
        Object machine = resolveMachine(panel);
        if (machine == null || !AddModeOwnership.gated(machine) || !hasThreadHatch(machine)) {
            return;
        }
        if (machine instanceof IGTLAddMachine addMachine && indexOf(panel) < 0) {
            ATTACHING.set(Boolean.TRUE);
            try {
                panel.attachConfigurators(new GTLAddMultiRecipeMachineConfigurator(addMachine));
            } catch (RuntimeException | LinkageError ignored) {
                // 页面建不出来不能影响机器界面本身
            } finally {
                ATTACHING.set(Boolean.FALSE);
            }
        }
    }

    /** 该页签是否是 ADD 机器配置页。 */
    public static boolean isAddModeConfigurator(IFancyConfigurator configurator) {
        return configurator != null && CONFIGURATOR.equals(configurator.getClass().getName());
    }

    private static boolean isAttaching() {
        return Boolean.TRUE.equals(ATTACHING.get());
    }

    /** 结构成形且真的装了线程仓。 */
    private static boolean hasThreadHatch(Object machine) {
        return ThreadHatchQuota.total(machine) > 0;
    }

    private static int indexOf(ConfiguratorPanel panel) {
        List<ConfiguratorPanel.Tab> tabs = panel.getTabs();
        for (int i = 0; i < tabs.size(); i++) {
            IFancyConfigurator configurator =
                    ((ConfiguratorPanelTabAccessor) (Object) tabs.get(i)).gtlmodular$configurator();
            if (isAddModeConfigurator(configurator)) {
                return i;
            }
        }
        return -1;
    }

    /** 面板没有直接持有机器：从 FancyMachineUIWidget 的 mainPage 反查（就是多方块控制器本身）。 */
    private static Object resolveMachine(ConfiguratorPanel panel) {
        Object cached = OWNERS.get(panel);
        if (cached != null) {
            return cached;
        }
        Widget widget = panel.getParent();
        while (widget != null) {
            if (widget instanceof FancyMachineUIWidget && FANCY_MAIN_PAGE != null) {
                try {
                    Object page = FANCY_MAIN_PAGE.get(widget);
                    if (page != null) {
                        OWNERS.put(panel, page);
                        return page;
                    }
                } catch (IllegalAccessException ignored) {
                    // 读不到就当作没有机器
                }
            }
            widget = widget.getParent();
        }
        return null;
    }

    private static Field findMainPageField() {
        try {
            Field field = FancyMachineUIWidget.class.getDeclaredField("mainPage");
            field.setAccessible(true);
            return field;
        } catch (Throwable ignored) {
            return null;
        }
    }
}
