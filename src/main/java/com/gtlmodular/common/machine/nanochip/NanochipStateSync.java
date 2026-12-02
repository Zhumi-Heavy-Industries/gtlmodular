package com.gtlmodular.common.machine.nanochip;

import com.gregtechceu.gtceu.api.machine.trait.RecipeLogic;
import com.gregtechceu.gtceu.utils.FormattingUtil;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentContents;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.contents.TranslatableContents;

import com.gtladd.gtladditions.utils.CommonUtils;
import com.gtlmodular.common.config.GTLModularConfig;
import com.gtlmodular.common.machine.engine.ThreadedRecipeLogic;
import com.hepdd.gtmthings.api.misc.WirelessEnergyManager;

import java.math.BigInteger;
import java.util.Iterator;
import java.util.List;
import java.util.UUID;

final class NanochipStateSync {

    private NanochipStateSync() {}

    private static final String LANG_UPSTREAM_PARALLEL = "gtceu.multiblock.parallel";
    private static final String LANG_UPSTREAM_THREADS = "gtladditions.multiblock.threads";
    private static final String LANG_MAX_ENERGY_PER_TICK = "gtceu.multiblock.max_energy_per_tick";

    static void replaceMaxPowerWithGridTotal(
        NanochipAssemblyComplexMachine machine, List<Component> textList
    ) {
        BigInteger total;
        if (textList == null || !machine.isFormed()) {
            return;
        }
        UUID user = machine.gridPowerUser();
        if (user == null || !GTLModularConfig.isNanochipGridPowerEnabled()) {
            return;
        }
        try {
            total = WirelessEnergyManager.getUserEU((UUID) user);
        } catch (RuntimeException e) {
            return;
        }
        if (total == null) {
            return;
        }
        Object tierArg = null;
        int seenAt = -1;
        for (int i = 0; i < textList.size(); ++i) {
            TranslatableContents tc;
            Component line = textList.get(i);
            ComponentContents componentContents = line.getContents();
            if (
                !(componentContents instanceof TranslatableContents) || !LANG_MAX_ENERGY_PER_TICK.equals(
                    (tc = (TranslatableContents) componentContents).getKey()
                )
            ) continue;
            Object[] args = tc.getArgs();
            if (args != null && args.length >= 2) {
                tierArg = args[1];
            }
            seenAt = i;
            break;
        }
        if (seenAt < 0) {
            return;
        }
        textList.remove(seenAt);
        MutableComponent value = Component.literal((String) CommonUtils.formatBigIntegerFixed((BigInteger) total));
        MutableComponent row = tierArg == null ? Component.translatable(
            (String) LANG_MAX_ENERGY_PER_TICK, (Object[]) new Object[] { value }
        ) : Component.translatable(
            (String) LANG_MAX_ENERGY_PER_TICK,
            (Object[]) new Object[] { value, tierArg }
        );
        textList.add(seenAt, (Component) row);
    }

    static void filterUpstreamParallelLines(
        NanochipAssemblyComplexMachine machine, List<Component> textList
    ) {
        if (textList == null || !machine.isFormed()) {
            return;
        }
        Iterator<Component> it = textList.iterator();
        while (it.hasNext()) {
            TranslatableContents tc;
            Component line = it.next();
            ComponentContents componentContents = line.getContents();
            if (
                !(componentContents instanceof TranslatableContents) || !LANG_UPSTREAM_PARALLEL.equals(
                    (tc = (TranslatableContents) componentContents).getKey()
                ) && !LANG_UPSTREAM_THREADS.equals(tc.getKey())
            ) continue;
            it.remove();
        }
        long threads = Math.max(1L, (long) machine.getMultipleThreads());
        long threadsInUse = safeRunningThreadsForDisplay(machine);
        long totalRuns = safeTotalRunsForDisplay(machine);
        long perRecipe = Math.max(1L, totalRuns / threadsInUse);
        long total = NanochipAssemblyComplexMachine.saturatingMul(threadsInUse, perRecipe);
        textList.add(parallelTotalLine(threadsInUse, perRecipe, total));
        textList.add(threadsLine(threads));
    }

    static void addParallelDisplay(
        NanochipAssemblyComplexMachine machine, List<Component> textList
    ) {
        int insertAt;
        if (textList == null) {
            return;
        }
        if (!machine.isFormed()) {
            return;
        }
        long threads = Math.max(1L, (long) machine.getMultipleThreads());
        long threadsInUse = safeRunningThreadsForDisplay(machine);
        long totalRuns = safeTotalRunsForDisplay(machine);
        long perRecipe = Math.max(1L, totalRuns / threadsInUse);
        long total = NanochipAssemblyComplexMachine.saturatingMul(threadsInUse, perRecipe);
        long gtoKinds = threads;
        long parallelShown = totalRuns > 0L ? perRecipe : Integer.MAX_VALUE;
        int parallelAt = -1;
        int threadsAt = -1;
        for (int i = 0; i < textList.size(); ++i) {
            Component line = textList.get(i);
            ComponentContents componentContents = line.getContents();
            if (!(componentContents instanceof TranslatableContents)) continue;
            TranslatableContents contents = (TranslatableContents) componentContents;
            if (LANG_UPSTREAM_PARALLEL.equals(contents.getKey())) {
                parallelAt = i;
                continue;
            }
            if (!LANG_UPSTREAM_THREADS.equals(contents.getKey())) continue;
            threadsAt = i;
        }
        if (parallelAt >= 0 && threadsAt >= 0) {
            insertAt = Math.min(parallelAt, threadsAt);
            textList.remove(Math.max(parallelAt, threadsAt));
            textList.remove(Math.min(parallelAt, threadsAt));
        } else if (parallelAt >= 0 || threadsAt >= 0) {
            insertAt = parallelAt >= 0 ? parallelAt : threadsAt;
            textList.remove(insertAt);
        } else {
            insertAt = textList.size();
        }
        textList.add(insertAt, gtoThreadsLine(gtoKinds));
        textList.add(insertAt + 1, gtoPerRecipeLine(parallelShown));
        textList.add(insertAt + 2, gtoIndependentThreadLine(machine));
    }

    static long safeRunningThreadsForDisplay(NanochipAssemblyComplexMachine machine) {
        try {
            RecipeLogic logic = machine.getRecipeLogic();
            if (logic instanceof ThreadedRecipeLogic generic) {
                return Math.max(1L, (long) generic.runningThreadCount());
            }
        } catch (RuntimeException e) {

        }
        return 1L;
    }

    static long safeTotalRunsForDisplay(NanochipAssemblyComplexMachine machine) {
        try {
            RecipeLogic logic = machine.getRecipeLogic();
            if (logic instanceof ThreadedRecipeLogic generic) {
                return Math.max(0L, generic.totalRunsAtOnce());
            }
        } catch (RuntimeException e) {

        }
        return 0L;
    }

    static Component parallelTotalLine(long threadsInUse, long perRecipe, long total) {
        return Component.translatable(
            (String) NanochipAssemblyComplexMachine.LANG_PARALLEL_TOTAL,
            (Object[]) new Object[] {
                FormattingUtil.formatNumbers((long) threadsInUse),
                FormattingUtil.formatNumbers((long) perRecipe),
                FormattingUtil.formatNumbers((long) total)
            }
        )
            .withStyle(ChatFormatting.GRAY);
    }

    static Component gtoThreadsLine(long kinds) {
        return Component.translatable(
            (String) "gtlmodular.nanochip.parallel.kinds",
            (Object[]) new Object[] { FormattingUtil.formatNumbers((long) kinds) }
        );
    }

    static Component gtoPerRecipeLine(long perRecipe) {
        return Component.translatable(
            (String) "gtlmodular.nanochip.parallel.per",
            (Object[]) new Object[] { FormattingUtil.formatNumbers((long) perRecipe) }
        );
    }

    static Component gtoIndependentThreadLine(NanochipAssemblyComplexMachine machine) {
        return Component.translatable(
            (String) (machine.getMultipleThreads() > 1 ? "gtlmodular.nanochip.threads.independent.on" :
                "gtlmodular.nanochip.threads.independent.off")
        )
            .withStyle(ChatFormatting.GRAY);
    }

    static Component threadsLine(long threads) {
        return Component.translatable(
            (String) LANG_UPSTREAM_THREADS,
            (Object[]) new Object[] { FormattingUtil.formatNumbers((long) threads) }
        )
            .withStyle(ChatFormatting.GRAY);
    }

    static void replaceUnreadyTierDisplay(List<Component> textList) {
        boolean tierLineSeen = false;
        Iterator<Component> it = textList.iterator();
        while (it.hasNext()) {
            Component line = it.next();
            ComponentContents componentContents = line.getContents();
            if (!(componentContents instanceof TranslatableContents)) continue;
            TranslatableContents tc = (TranslatableContents) componentContents;
            String key = tc.getKey();
            if ("gtceu.multiblock.max_recipe_tier".equals(key)) {
                tierLineSeen = true;
                it.remove();
                continue;
            }
            if (!LANG_MAX_ENERGY_PER_TICK.equals(key)) continue;
            it.remove();
        }
        if (tierLineSeen) {
            textList.add(
                (Component) Component.literal(
                    (String) "\u6700\u5927\u914d\u65b9\u7b49\u7ea7\uff1a\u5f85\u5b9a\uff08\u80fd\u6e90\u4ed3\u672a\u91cd\u8fde\uff0c\u90e8\u4ef6\u5c31\u7eea\u540e\u81ea\u52a8\u6062\u590d\uff09"
                )
                    .withStyle(ChatFormatting.GRAY)
            );
        }
    }

    static void addMirrorBindingDisplay(List<Component> textList) {}

    static String familyCountsCsv(NanochipAssemblyComplexMachine machine) {
        StringBuilder counts = new StringBuilder();
        for (NanochipCalibration.Family family : NanochipCalibration.Family.values()) {
            counts.append(machine.getCalibration().countOf(family)).append(',');
        }
        return counts.toString();
    }

    static String familyTiersCsv(NanochipAssemblyComplexMachine machine) {
        StringBuilder tiers = new StringBuilder();
        for (NanochipCalibration.Family family : NanochipCalibration.Family.values()) {
            tiers.append(machine.getCalibration().tierOf(family)).append(',');
        }
        return tiers.toString();
    }

    static String moduleText(NanochipAssemblyComplexMachine machine) {
        StringBuilder sb = new StringBuilder();
        for (NanochipModuleKind kind : NanochipModuleKind.values()) {
            int n = machine.countModules(kind);
            if (n <= 0) continue;
            if (sb.length() > 0) {
                sb.append(" \u00b7 ");
            }
            sb.append(kind.nameZh()).append(" \u00d7").append(n);
        }
        return sb.length() == 0 ? "\u672a\u5b89\u88c5\u6a21\u5757" : sb.toString();
    }

    static void appendUnreadyLines(List<Component> textList) {
        textList.add(
            (Component) Component.literal(
                (String) "  \u00b7 \u7ed3\u6784\u90e8\u4ef6\u672a\u5c31\u7eea\uff08\u80fd\u6e90\u4ed3 / \u6837\u677f\u603b\u6210\u5c1a\u672a\u91cd\u65b0\u8fde\u63a5\uff09"
            )
                .withStyle(ChatFormatting.YELLOW)
        );
        textList.add(
            (Component) Component.literal(
                (String) "    \u6700\u5927\u914d\u65b9\u7b49\u7ea7 / \u6700\u5927\u529f\u7387\u6682\u4e0d\u663e\u793a\uff08\u907f\u514d\u8bef\u8bfb\u6210\u964d\u7ea7\uff09\uff1b\u672c\u7248\u5df2\u505c\u7528\u8bfb\u6863\u81ea\u52a8\u6062\u590d\uff08B \u5f00\u5173\uff09\uff1a\u8bf7\u62c6\u653e\u4e00\u6b21\u63a7\u5236\u5668\uff0c\u6216\u70b9\u5de6\u4fa7\u300c\u7acb\u5373\u66f4\u65b0\u7ed3\u6784\u300d\u6309\u94ae"
            )
                .withStyle(ChatFormatting.DARK_GRAY)
        );
    }

    static void appendNotFormedLine(List<Component> textList) {
        textList.add(
            (Component) Component.literal(
                (String) "\u7eb3\u7c73\u82af\u7247\u7ec4\u88c5\u590d\u5408\u4f53\uff1a\u7ed3\u6784\u672a\u6210\u5f62"
            )
                .withStyle(ChatFormatting.RED)
        );
    }

    static void appendModuleLine(NanochipAssemblyComplexMachine machine, List<Component> textList) {
        textList.add(
            (Component) Component.literal(
                (String) ("\u6a21\u5757: " + machine.formedModuleCount() + " / " + machine.getMaxModuleCount())
            )
                .withStyle(ChatFormatting.WHITE)
        );
    }
}
