package com.gtlmodular.common.mode;

import com.gregtechceu.gtceu.api.gui.fancy.ConfiguratorPanel;
import com.gregtechceu.gtceu.api.gui.fancy.IFancyConfigurator;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.machine.feature.multiblock.IMultiController;
import com.gtlmodular.GTLModular;
import com.gtlmodular.mixin.ConfiguratorPanelAccessor;
import com.gtlmodular.mixin.ConfiguratorPanelTabAccessor;
import com.gtlmodular.common.machine.thread.ThreadHatchQuota;
import com.gtladd.gtladditions.api.machine.IGTLAddMachine;
import com.gtladd.gtladditions.api.machine.gui.GTLAddMultiRecipeMachineConfigurator;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 「GTLADD 机器配置」页的显隐闸门。
 *
 * <p>ADD 原版对每台机器无条件挂上这一页；本模组改为:
 * <ul>
 *   <li>结构里有线程仓：显示，线程数 = {@code max(机器自身, 线程仓)}；</li>
 *   <li>没有线程仓：不显示，机器按原生逻辑运行（没有本模组的线程机制）。</li>
 * </ul>
 *
 * <p>挂载发生在 {@code attachConfigurators} 之后，但只在打开界面时判定一次是不够的：
 * 面板每帧绘制前都会再同步一次，所以界面打开时拆/装线程仓也会立即生效。
 */
public final class AddModePanelGate {

    private static final String CONFIGURATOR = GTLAddMultiRecipeMachineConfigurator.class.getName();

    /** 面板 → 控制器。面板生命周期短，用弱键避免残留。 */
    private static final Map<ConfiguratorPanel, Object> OWNERS =
            Collections.synchronizedMap(new WeakHashMap<>());

    /** 每台机器只记录一次显隐变化，便于实机核对 total() 读到的值。 */
    private static final Map<String, Boolean> LOGGED_STATE = new ConcurrentHashMap<>();

    private AddModePanelGate() {
    }

    /** 在 {@code MultipleRecipesMachine#attachConfigurators} 之后登记并同步一次。 */
    public static void attach(ConfiguratorPanel panel, Object machine) {
        if (panel == null || machine == null) {
            return;
        }
        OWNERS.put(panel, machine);
        sync(panel);
    }

    /** 按当前部件表实时同步页签显隐；只在客户端界面绘制时调用。 */
    public static void sync(ConfiguratorPanel panel) {
        Object machine = OWNERS.get(panel);
        if (machine == null) {
            return;
        }
        int threads = ThreadHatchQuota.total(machine);
        boolean required = threads > 0;
        logState(machine, threads, required);
        List<ConfiguratorPanel.Tab> tabs = ((ConfiguratorPanelAccessor) panel).gtlmodular$tabs();
        int index = indexOf(tabs);
        if (required && index < 0) {
            try {
                panel.attachConfigurators(new GTLAddMultiRecipeMachineConfigurator((IGTLAddMachine) machine));
            } catch (RuntimeException | LinkageError ignored) {
                // 页面建不出来不能影响机器界面本身
            }
        } else if (!required && index >= 0) {
            ConfiguratorPanel.Tab tab = tabs.get(index);
            ConfiguratorPanelAccessor accessor = (ConfiguratorPanelAccessor) panel;
            if (accessor.gtlmodular$expanded() == tab) {
                panel.collapseTab();
            }
            tabs.remove(index);
            panel.removeWidget(tab);
        }
    }

    private static void logState(Object machine, int threads, boolean required) {
        if (!(machine instanceof MetaMachine meta)) {
            return;
        }
        String id = meta.getDefinition().getId().toString();
        Boolean previous = LOGGED_STATE.put(id, required);
        if (previous != null && previous == required) {
            return;
        }
        int parts = machine instanceof IMultiController controller ? controller.getParts().size() : -1;
        boolean formed = machine instanceof IMultiController controller && controller.isFormed();
        GTLModular.LOGGER.info("[gtlmodular] ADD 模式页{} | {} | formed={} parts={} total={}",
                required ? "显示" : "隐藏", id, formed, parts, threads);
    }

    private static int indexOf(List<ConfiguratorPanel.Tab> tabs) {
        for (int i = 0; i < tabs.size(); i++) {
            IFancyConfigurator configurator = ((ConfiguratorPanelTabAccessor) tabs.get(i)).gtlmodular$configurator();
            if (configurator != null && CONFIGURATOR.equals(configurator.getClass().getName())) {
                return i;
            }
        }
        return -1;
    }
}
