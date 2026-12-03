package com.gtlmodular.common.machine.fuel;

import com.gregtechceu.gtceu.api.machine.trait.NotifiableItemStackHandler;
import com.lowdragmc.lowdraglib.gui.widget.ComponentPanelWidget;
import com.xingmot.gtmadvancedhatch.common.machines.adaptivehatch.AdaptiveNetEnergyTerminal;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.List;
import java.util.UUID;

/**
 * 终端状态面板的字段访问桥。
 *
 * <p>不用 Mixin interface accessor：实测 0.1.10 运行包里 interface accessor 只织入接口声明、
 * 不生成 {@code @Accessor} 方法实现，打开终端 GUI 会抛 AbstractMethodError。
 * 这里统一走反射，字段找不到时优雅降级，不影响终端核心功能。
 */
public final class AdaptiveTerminalReflect {

    private AdaptiveTerminalReflect() {
    }

    private static Field field(Class<?> type, String name) {
        Class<?> c = type;
        while (c != null) {
            try {
                Field f = c.getDeclaredField(name);
                f.setAccessible(true);
                return f;
            } catch (NoSuchFieldException ignored) {
                c = c.getSuperclass();
            }
        }
        return null;
    }

    private static Object get(Field f, Object target) {
        if (f == null) {
            return null;
        }
        try {
            return f.get(target);
        } catch (IllegalAccessException ignored) {
            return null;
        }
    }

    private static void setInt(Field f, Object target, int value) {
        if (f == null) {
            return;
        }
        try {
            f.setInt(target, value);
        } catch (IllegalAccessException ignored) {
            // 降级：统计显示 0
        }
    }

    private static final Field F_FREQUENCY = field(AdaptiveNetEnergyTerminal.class, "frequency");
    private static final Field F_UUID = field(AdaptiveNetEnergyTerminal.class, "uuid");
    private static final Field F_ACC_SLOT = field(AdaptiveNetEnergyTerminal.class, "gtlmodularAccelerateSlot");
    private static final Field F_OC_SLOT = field(AdaptiveNetEnergyTerminal.class, "gtlmodularOverclockSlot");
    private static final Field F_ACC_STAT = field(AdaptiveNetEnergyTerminal.class, "gtlmodularAccelerateStat");
    private static final Field F_OC_STAT = field(AdaptiveNetEnergyTerminal.class, "gtlmodularOverclockStat");
    private static final Field F_LAST_TEXT = field(ComponentPanelWidget.class, "lastText");

    public static long frequency(AdaptiveNetEnergyTerminal terminal) {
        Object v = get(F_FREQUENCY, terminal);
        return v instanceof Long l ? l : 0L;
    }

    public static UUID uuid(AdaptiveNetEnergyTerminal terminal) {
        Object v = get(F_UUID, terminal);
        return v instanceof UUID id ? id : null;
    }

    public static ItemStack accelerateSample(AdaptiveNetEnergyTerminal terminal) {
        return sample(F_ACC_SLOT, terminal);
    }

    public static ItemStack overclockSample(AdaptiveNetEnergyTerminal terminal) {
        return sample(F_OC_SLOT, terminal);
    }

    private static ItemStack sample(Field f, Object target) {
        Object v = get(f, target);
        if (v instanceof NotifiableItemStackHandler handler) {
            return handler.storage.getStackInSlot(0);
        }
        return ItemStack.EMPTY;
    }

    public static int accelerateStat(AdaptiveNetEnergyTerminal terminal) {
        Object v = get(F_ACC_STAT, terminal);
        return v instanceof Integer i ? i : 0;
    }

    public static int overclockStat(AdaptiveNetEnergyTerminal terminal) {
        Object v = get(F_OC_STAT, terminal);
        return v instanceof Integer i ? i : 0;
    }

    public static void setAccelerateStat(AdaptiveNetEnergyTerminal terminal, int value) {
        setInt(F_ACC_STAT, terminal, value);
    }

    public static void setOverclockStat(AdaptiveNetEnergyTerminal terminal, int value) {
        setInt(F_OC_STAT, terminal, value);
    }

    @SuppressWarnings("unchecked")
    public static List<Component> lastText(ComponentPanelWidget panel) {
        Object v = get(F_LAST_TEXT, panel);
        return v instanceof List<?> list ? (List<Component>) list : null;
    }

    public static void refresh(ComponentPanelWidget panel) {
        try {
            Method format = ComponentPanelWidget.class.getMethod("formatDisplayText");
            Method size = ComponentPanelWidget.class.getMethod("updateComponentTextSize");
            format.invoke(panel);
            size.invoke(panel);
        } catch (ReflectiveOperationException ignored) {
            // 降级：状态行仍会写入，只是排版可能不重排
        }
    }
}
