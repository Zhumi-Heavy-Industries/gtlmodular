package com.gtlmodular.common.machine.fuel;

import com.xingmot.gtmadvancedhatch.api.adaptivenet.ActiveAdaptiveNetStatistics;
import com.xingmot.gtmadvancedhatch.api.adaptivenet.INetEndpoint;
import net.minecraft.core.Vec3i;

import java.lang.reflect.Method;
import java.util.UUID;

/**
 * 自适应网络统计上报的签名兼容桥。
 *
 * <p>编译依赖 GTMAdvancedHatch 0.1.9 的 {@code increment/decrement} 末参是
 * {@link Vec3i}（调用方传 BlockPos），而实际运行包 0.1.10 改成了
 * {@link INetEndpoint}。直接调用会在运行时抛 {@code NoSuchMethodError}。
 *
 * <p>这里在静态初始化时探测真实签名并缓存 {@link Method}，两种版本都能跑；
 * 上报只发生在绑定/加载/断连，不在热路径，反射开销可忽略。
 */
public final class AdaptiveNetStats {

    private static final Method INCREMENT;
    private static final Method DECREMENT;
    private static final boolean ENDPOINT_STYLE;

    static {
        Method inc = null;
        Method dec = null;
        boolean endpoint = false;
        try {
            inc = ActiveAdaptiveNetStatistics.class.getMethod("increment",
                    String.class, long.class, UUID.class, String.class, INetEndpoint.class);
            dec = ActiveAdaptiveNetStatistics.class.getMethod("decrement",
                    String.class, long.class, UUID.class, String.class, INetEndpoint.class);
            endpoint = true;
        } catch (NoSuchMethodException ignored) {
            try {
                inc = ActiveAdaptiveNetStatistics.class.getMethod("increment",
                        String.class, long.class, UUID.class, String.class, Vec3i.class);
                dec = ActiveAdaptiveNetStatistics.class.getMethod("decrement",
                        String.class, long.class, UUID.class, String.class, Vec3i.class);
            } catch (NoSuchMethodException ignored2) {
                inc = null;
                dec = null;
            }
        }
        INCREMENT = inc;
        DECREMENT = dec;
        ENDPOINT_STYLE = endpoint;
    }

    private AdaptiveNetStats() {
    }

    public static void increment(String type, long frequency, UUID uuid, String special, INetEndpoint endpoint) {
        invoke(INCREMENT, type, frequency, uuid, special, endpoint);
    }

    public static void decrement(String type, long frequency, UUID uuid, String special, INetEndpoint endpoint) {
        invoke(DECREMENT, type, frequency, uuid, special, endpoint);
    }

    private static void invoke(Method method, String type, long frequency, UUID uuid,
                               String special, INetEndpoint endpoint) {
        if (method == null) {
            return;
        }
        Object last = ENDPOINT_STYLE ? endpoint : endpoint.getBlockPos();
        try {
            method.invoke(null, type, frequency, uuid, special, last);
        } catch (ReflectiveOperationException ignored) {
            // 统计上报失败不影响舱的核心功能（网络绑定与档位下发）
        }
    }
}
