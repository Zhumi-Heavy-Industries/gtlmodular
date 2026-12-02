package com.gtlmodular.common.machine.engine;

import com.gregtechceu.gtceu.api.recipe.GTRecipeType;

import com.gtlmodular.common.data.nanochip.NanochipRecipeTypes;

import java.util.List;

public final class HostTableRule {

    private HostTableRule() {}

    public static int indexIn(List<GTRecipeType> types) {
        if (types == null || types.isEmpty()) {
            return -1;
        }
        try {
            GTRecipeType host = NanochipRecipeTypes.ASSEMBLY_COMPLEX;
            if (host != null) {
                for (int i = 0; i < types.size(); i++) {
                    if (types.get(i) == host) {
                        return i;
                    }
                }
            }
            for (int i = 0; i < types.size(); i++) {
                if (types.get(i) != null) {
                    return i;
                }
            }
            return -1;
        } catch (Throwable t) {

            return types.isEmpty() ? -1 : 0;
        }
    }

    public static boolean isHost(int hostIndex, int index) {
        return hostIndex >= 0 && hostIndex == index;
    }
}
