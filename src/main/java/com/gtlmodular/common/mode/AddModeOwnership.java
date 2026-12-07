package com.gtlmodular.common.mode;

import com.gtlmodular.common.machine.engine.IThreadedRecipeMachine;

import java.lang.reflect.Method;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 判定「这台机器本身是否已经具备 ADD 机器模式」。
 *
 * <p>本模组对两类机器分工不同：
 * <ul>
 *   <li><b>本身已有 ADD 模式</b>（原生 ADD 机器，或其它模组自己挂了 ADD 模式页/ADD 引擎）：
 *       我们不碰它的页签，线程仓只提供线程数，最终线程取 {@code max(机器自身, 仓)}；</li>
 *   <li><b>本身没有 ADD 模式</b>：由本模组补上 ADD 模式与配置页，线程数以仓为准，
 *       且必须装了线程仓、结构成形才生效。</li>
 * </ul>
 *
 * <p>判定不写死包名 / 机器 id / 模组来源：
 * <ul>
 *   <li>本模组的 {@link IThreadedRecipeMachine} 明确由本模组提供 ADD 模式 ⇒ 第二类；</li>
 *   <li>其它模组若要让自己的机器归入第二类，只需声明一个约定方法
 *       {@code public boolean threadHatchGatedAddMode()} 并返回 {@code true}
 *       （增强版核心的复合机器就是这样接入的，无需硬依赖本模组）。</li>
 *   <li>其余机器一律视为「本身已有 ADD 模式」，保持原样。</li>
 * </ul>
 */
public final class AddModeOwnership {

    /** 约定方法名：机器声明「Add 模式由线程仓门控，当前并不具备」。 */
    public static final String GATED_METHOD = "threadHatchGatedAddMode";

    private static final Map<Class<?>, Boolean> GATED_CACHE = new ConcurrentHashMap<>();

    private AddModeOwnership() {
    }

    /** 该机器是否由本模组补 ADD 模式（即：本机本身没有 ADD 模式）。 */
    public static boolean gated(Object machine) {
        if (machine == null) {
            return false;
        }
        if (machine instanceof IThreadedRecipeMachine) {
            return true;
        }
        return GATED_CACHE.computeIfAbsent(machine.getClass(), AddModeOwnership::declaresGate);
    }

    private static boolean declaresGate(Class<?> type) {
        for (Class<?> current = type; current != null && current != Object.class;
                current = current.getSuperclass()) {
            try {
                Method method = current.getDeclaredMethod(GATED_METHOD);
                Class<?> returnType = method.getReturnType();
                if (returnType == boolean.class || returnType == Boolean.class) {
                    return true;
                }
            } catch (NoSuchMethodException ignored) {
                // 继续往父类找
            }
        }
        return false;
    }
}
