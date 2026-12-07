package com.gtlmodular.common.mode;

import com.gregtechceu.gtceu.api.gui.fancy.ConfiguratorPanel;
import com.gregtechceu.gtceu.api.gui.fancy.FancyMachineUIWidget;
import com.gregtechceu.gtceu.api.gui.fancy.IFancyConfigurator;
import com.gregtechceu.gtceu.api.machine.feature.multiblock.IMultiController;
import com.gtladd.gtladditions.api.machine.IGTLAddMachine;
import com.gtladd.gtladditions.api.machine.gui.GTLAddMultiRecipeMachineConfigurator;
import com.gtlmodular.common.machine.thread.ThreadHatchQuota;
import com.gtlmodular.mixin.ConfiguratorPanelAccessor;
import com.gtlmodular.mixin.ConfiguratorPanelTabAccessor;
import com.lowdragmc.lowdraglib.gui.widget.Widget;

import java.lang.reflect.Field;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * 「GTLADD 机器配置」页的显隐闸门。
 *
 * <p>按「本机本身是否已有 ADD 模式」分两类：
 * <ul>
 *   <li><b>本身已有 ADD 模式</b>：不碰页签，始终显示；线程仓只提供线程数；</li>
 *   <li><b>本身没有 ADD 模式</b>（本模组机器、增强版复合机器等）：
 *       只有<b>装了线程仓且结构成形</b>才挂上这一页（标签页从 3 个变成 4 个），
 *       线程数以仓为准；没装仓时页签不存在，也不留占位或空白。</li>
 * </ul>
 *
 * <p>挂载判定不能只在打开界面时做一次：面板每帧绘制前都会再同步，
 * 所以界面开着时拆/装线程仓、结构失效都会立即生效。
 */
public final class AddModePanelGate {

    private static final String CONFIGURATOR = GTLAddMultiRecipeMachineConfigurator.class.getName();

    /** 面板 → 控制器。面板生命周期短，用弱键避免残留。 */
    private static final Map<ConfiguratorPanel, Object> OWNERS =
            Collections.synchronizedMap(new WeakHashMap<>());

    private static final Field FANCY_MAIN_PAGE = findMainPageField();

    private AddModePanelGate() {
    }

    /** 按当前部件表实时同步页签显隐；只在客户端界面绘制时调用。 */
    public static void sync(ConfiguratorPanel panel) {
        Object machine = resolveMachine(panel);
        if (machine == null || !AddModeOwnership.gated(machine)) {
            // 本身已有 ADD 模式的机器：页签归它自己管，一个字节都不动。
            return;
        }
        boolean formed = machine instanceof IMultiController controller && controller.isFormed();
        boolean required = formed && ThreadHatchQuota.total(machine) > 0;

        List<ConfiguratorPanel.Tab> tabs = ((ConfiguratorPanelAccessor) (Object) panel).gtlmodular$tabs();
        int index = indexOf(tabs);
        if (required && index < 0) {
            if (machine instanceof IGTLAddMachine addMachine) {
                try {
                    panel.attachConfigurators(new GTLAddMultiRecipeMachineConfigurator(addMachine));
                } catch (RuntimeException | LinkageError ignored) {
                    // 页面建不出来不能影响机器界面本身
                }
            }
        } else if (!required && index >= 0) {
            ConfiguratorPanel.Tab tab = tabs.get(index);
            ConfiguratorPanelAccessor accessor = (ConfiguratorPanelAccessor) (Object) panel;
            if (accessor.gtlmodular$expanded() == tab) {
                panel.collapseTab();
            }
            tabs.remove(index);
            panel.removeWidget(tab);
        }
    }

    /** 页面所属的机器（多方块控制器本身）；读不到 ⇒ {@code null}。 */
    public static Object machine(ConfiguratorPanel panel) {
        return resolveMachine(panel);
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

    /** 该页签是否是 ADD 机器配置页。 */
    public static boolean isAddModeConfigurator(IFancyConfigurator configurator) {
        return configurator != null && CONFIGURATOR.equals(configurator.getClass().getName());
    }

    private static int indexOf(List<ConfiguratorPanel.Tab> tabs) {
        for (int i = 0; i < tabs.size(); i++) {
            IFancyConfigurator configurator =
                    ((ConfiguratorPanelTabAccessor) (Object) tabs.get(i)).gtlmodular$configurator();
            if (isAddModeConfigurator(configurator)) {
                return i;
            }
        }
        return -1;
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
