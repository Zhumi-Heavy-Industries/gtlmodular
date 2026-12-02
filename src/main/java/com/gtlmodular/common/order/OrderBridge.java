package com.gtlmodular.common.order;

import appeng.api.stacks.AEKey;
import appeng.api.stacks.GenericStack;

import java.lang.reflect.Method;

public final class OrderBridge {

    private static final String SERVICE = "com.gtlmodular.common.item.terminal.TerminalAutoBuildService";
    private static final String MARKER = "com.gtlmodular.common.item.terminal.TerminalOrderMarker";

    /** 反射查找结果缓存（null 表示尚未查找；查找失败后不再重试，避免每 tick 抛异常）。 */
    private static Method completeOrder;

    private static Method isMarkerKey;
    private static Method isMarkerStack;
    private static boolean lookupFailed;

    private OrderBridge() {}

    public static void completeOrder(GenericStack output) {
        if (output == null) {
            return;
        }
        try {
            Method method = method();
            if (method == null) {
                return;
            }
            method.invoke(null, output);
        } catch (Throwable ignored) {}
    }

    public static boolean isMarker(AEKey key) {
        if (key == null) {
            return false;
        }
        try {
            Method method = markerMethod(true);
            if (method == null) {
                return false;
            }
            Object result = method.invoke(null, key);
            return result instanceof Boolean && (Boolean) result;
        } catch (Throwable ignored) {
            return false;
        }
    }

    public static boolean isMarker(GenericStack stack) {
        if (stack == null) {
            return false;
        }
        try {
            Method method = markerMethod(false);
            if (method == null) {
                return false;
            }
            Object result = method.invoke(null, stack);
            return result instanceof Boolean && (Boolean) result;
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static synchronized Method markerMethod(boolean forKey) {
        if (lookupFailed) {
            return forKey ? isMarkerKey : isMarkerStack;
        }
        try {
            Class<?> marker = Class.forName(MARKER);
            if (forKey) {
                if (isMarkerKey == null) {
                    isMarkerKey = marker.getDeclaredMethod("isMarker", AEKey.class);
                    isMarkerKey.setAccessible(true);
                }
                return isMarkerKey;
            }
            if (isMarkerStack == null) {
                isMarkerStack = marker.getDeclaredMethod("isMarker", GenericStack.class);
                isMarkerStack.setAccessible(true);
            }
            return isMarkerStack;
        } catch (Throwable t) {
            lookupFailed = true;
            return null;
        }
    }

    private static synchronized Method method() {
        if (completeOrder != null || lookupFailed) {
            return completeOrder;
        }
        try {
            Class<?> service = Class.forName(SERVICE);
            Method found = service.getDeclaredMethod("completeOrder", GenericStack.class);
            found.setAccessible(true);
            completeOrder = found;
        } catch (Throwable t) {
            lookupFailed = true;
        }
        return completeOrder;
    }
}
