package com.gtlmodular.common.data.thread;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.data.RotationState;
import com.gregtechceu.gtceu.api.machine.MachineDefinition;
import com.gregtechceu.gtceu.api.machine.multiblock.PartAbility;
import com.gregtechceu.gtceu.client.renderer.machine.WorkableTieredHullMachineRenderer;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

import com.gtlmodular.GTLModular;
import com.gtlmodular.common.data.GTLModularMachines;
import com.gtlmodular.common.machine.thread.ThreadHatchPartMachine;

import java.util.LinkedHashMap;
import java.util.Map;

public final class ThreadHatchMachines {

    private ThreadHatchMachines() {}

    public static final PartAbility THREAD_HATCH = new PartAbility("thread_hatch");

    public static final int[] TIERS = {
        GTValues.UV,
        GTValues.UHV,
        GTValues.UEV,
        GTValues.UIV,
        GTValues.UXV,
        GTValues.OpV,
        GTValues.MAX
    };

    private static final String[] SUFFIXES = { "uv", "uhv", "uev", "uiv", "uxv", "opv", "max" };

    private static final String[] DISPLAY_ZH = {
        "UV线程仓", "UHV线程仓", "UEV线程仓", "UIV线程仓", "UXV线程仓", "OpV线程仓", "MAX线程仓"
    };

    public static final Map<Integer, MachineDefinition> THREAD_HATCHES = new LinkedHashMap<>();

    /** 注册 7 台线程仓 —— <b>必须在奈亚拉托提普之触之前调用</b>（原因见类注释）。 */
    public static void register() {
        for (int i = 0; i < TIERS.length; i++) {
            registerOne(TIERS[i], SUFFIXES[i], i + 1, DISPLAY_ZH[i]);
        }
    }

    private static void registerOne(int tier, String suffix, int mk, String displayZh) {
        String id = "thread_hatch_" + suffix;
        ResourceLocation overlay = new ResourceLocation(
            GTLModular.MOD_ID, "block/machines/thread_hatch/thread_hatch_mk" + mk
        );
        int threads = ThreadHatchPartMachine.threadsForTier(tier);

        MachineDefinition definition = GTLModularMachines.REGISTRATE
            .machine(id, holder -> new ThreadHatchPartMachine(holder, tier))
            .rotationState(RotationState.ALL)
            .abilities(THREAD_HATCH)
            .tier(tier)
            .renderer(() -> new WorkableTieredHullMachineRenderer(tier, overlay))
            .langValue(displayZh)
            .tooltips(
                Component.translatable("gtlmodular.thread_hatch.tooltip", threads)
            )
            .tooltips(Component.translatable("gtlmodular.thread_hatch.scope"))
            .register();

        THREAD_HATCHES.put(tier, definition);
    }
}
