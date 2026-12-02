package com.gtlmodular.common.machine;

import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.GTRecipeType;

import java.lang.reflect.Method;
import java.util.Collection;
import java.util.Map;

public final class PatternTypeGate {

    private PatternTypeGate() {}

    public static boolean allows(GTRecipeType expected, GTRecipeType actual) {
        if (expected == null || actual == null) {
            return true;
        }
        if (actual == expected) {
            return true;
        }
        try {
            Object proxies = null;
            for (Method m : expected.getClass().getMethods()) {
                if (m.getParameterCount() == 0 && "getProxyRecipes".equals(m.getName())) {
                    m.setAccessible(true);
                    proxies = m.invoke(expected);
                    break;
                }
            }
            if (proxies instanceof Map<?, ?> map) {
                if (map.isEmpty()) {
                    return false;
                }
                if (map.containsKey(actual)) {
                    return true;
                }
                for (Object value : map.values()) {
                    if (value instanceof Collection<?> col) {
                        for (Object o : col) {
                            if (o instanceof GTRecipe r && r.recipeType == actual) {
                                return true;
                            }
                        }
                    }
                }
                return false;
            }
            if (proxies instanceof Collection<?> col) {
                for (Object o : col) {
                    if (o instanceof GTRecipe r && r.recipeType == actual) {
                        return true;
                    }
                }
                return false;
            }
            if (proxies != null) {
                return true;
            }
            // proxies == null：该类型没有代理表 ⇒ 跨表必须拒绝（旧代码这里 fail-open = 闸失效）。
            return false;
        } catch (Throwable ignored) {}
        return true;
    }
}
