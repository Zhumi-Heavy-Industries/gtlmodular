package com.gtlmodular.common.machine.nanochip;

import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.pattern.MultiblockState;
import com.gregtechceu.gtceu.api.pattern.error.PatternError;
import com.gregtechceu.gtceu.api.pattern.error.SinglePredicateError;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;

import java.util.List;
import java.util.Locale;

final class NanochipDiagnostics {

    private NanochipDiagnostics() {}

    /** 该方块是不是 14 种模块控制器之一（按注册名判，避免依赖 GTCEu 的 definition API 细节）。 */
    static boolean isModuleControllerBlock(Block block) {
        ResourceLocation id = BuiltInRegistries.BLOCK.getKey(block);
        if (id == null || !"gtlmodular".equals(id.getNamespace())) {
            return false;
        }
        for (NanochipModuleKind kind : NanochipModuleKind.values()) {
            if (!kind.machineId().equals(id.getPath())) continue;
            return true;
        }
        return false;
    }

    static String describeStructureFailure(MultiblockState state) {
        if (state == null) {
            return null;
        }
        PatternError error = state.error;
        if (error == null) {
            return null;
        }
        if (error == MultiblockState.UNLOAD_ERROR) {
            return "GTCEu \u8bb0\u5f55\u7684\u539f\u56e0\u662f\u300c\u65b9\u5757/\u96f6\u4ef6\u88ab\u5378\u8f7d\u300dMultiblockState.UNLOAD_ERROR\u2014\u2014 \u4e0d\u662f\u771f\u7684\u7ed3\u6784\u9519\uff0c\u7b49\u533a\u5757/\u96f6\u4ef6\u91cd\u65b0\u52a0\u8f7d\u540e\u4f1a\u81ea\u52a8\u590d\u67e5";
        }
        if (error == MultiblockState.UNINIT_ERROR) {
            return "GTCEu \u8bb0\u5f55\u7684\u539f\u56e0\u662f\u300c\u7ed3\u6784\u72b6\u6001\u5c1a\u672a\u521d\u59cb\u5316\u300dMultiblockState.UNINIT_ERROR \u2014\u2014 \u4e0d\u662f\u771f\u7684\u7ed3\u6784\u9519";
        }
        try {
            String what;
            BlockPos bad = error.getPos();
            Component expected = error.getErrorInfo();
            int type = -1;
            if (error instanceof SinglePredicateError) {
                SinglePredicateError single = (SinglePredicateError) error;
                type = single.type;
                what = switch (single.type) {
                    case 0 -> "\u8be5\u65b9\u5757/\u4ed3\u4f4d\u7684\u3010\u5168\u5c40\u6570\u91cf\u8d85\u8fc7\u4e0a\u9650\u3011\uff1b\u4f8b\uff1a\u80fd\u6e90\u4ed3\u6700\u591a 2 \u4e2a";
                    case 1 -> "\u8be5\u65b9\u5757/\u4ed3\u4f4d\u7684\u3010\u5168\u5c40\u6570\u91cf\u4e0d\u8db3\u3011\uff1b\u4f8b\uff1a\u81f3\u5c11 1 \u4e2a\u80fd\u6e90\u4ed3";
                    case 2 -> "\u8be5\u65b9\u5757/\u4ed3\u4f4d\u7684\u3010\u6bcf\u5c42\u6570\u91cf\u8d85\u8fc7\u4e0a\u9650\u3011";
                    case 3 -> "\u8be5\u65b9\u5757/\u4ed3\u4f4d\u7684\u3010\u6bcf\u5c42\u6570\u91cf\u4e0d\u8db3\u3011";
                    default -> "\u8be5\u683c\u5224\u5b9a\u4e0d\u7b26\uff1a\u5355\u683c\u6ca1\u901a\u8fc7";
                };
            } else {
                what = "\u8be5\u683c\u5224\u5b9a\u4e0d\u7b26\uff1a\u901a\u7528\u7ed3\u6784\u9519\u8bef";
            }
            boolean countType = type >= 0 && type <= 3;
            return String.format(
                Locale.ROOT,
                "%s\uff1bGTCEu \u8bb0\u5f55\u7684\u4f4d\u7f6e %s%s\uff1b\u8be5\u683c\u5b9e\u9645=%s\uff1bGTCEu \u671f\u671b\u6587\u6848=\u300c%s\u300d\uff1b\u5141\u8bb8\u653e\u7684\u65b9\u5757/\u7269\u54c1=%s%s",
                what,
                bad == null ? "\u672a\u7ed9\u51fa" : bad.toShortString(),
                countType ?
                    "\u6570\u91cf\u7c7b\u9519\u8bef\uff1a\u8fd9\u53ea\u662f\u300c\u6700\u540e\u88ab\u68c0\u67e5\u7684\u90a3\u4e00\u683c\u300d\uff0c\u4e0d\u662f\u300c\u67d0\u4e00\u683c\u653e\u9519\u4e86\u300d" :
                    "",
                bad == null ? "\u672a\u77e5" : describeSlotContent(state.getWorld(), bad),
                expected == null ? "\u65e0" : expected.getString(),
                describeCandidates(error),
                type < 0 ? "" :
                    "\uff1bGTCEu \u9519\u8bef\u7c7b\u578b=" + error.getClass().getSimpleName() + "(type=" + type + ")"
            );
        } catch (RuntimeException e) {
            return null;
        }
    }

    static String summarizeModuleSlots(
        NanochipAssemblyComplexMachine machine, List<BlockPos> slots
    ) {
        Level level = machine.getLevel();
        if (level == null || slots.isEmpty()) {
            return "\u7f13\u5b58\u91cc\u6ca1\u6709 F \u4f4d\u5750\u6807\uff08\u672c\u673a\u8fd9\u6b21\u4f1a\u8bdd\u8fd8\u6ca1\u6709\u6210\u529f\u5339\u914d\u8fc7\u4e00\u6b21\uff09";
        }
        int formed = 0;
        for (BlockPos pos : slots) {
            NanochipModuleMachine module;
            MetaMachine metaMachine = MetaMachine.getMachine((BlockGetter) level, (BlockPos) pos);
            if (
                !(metaMachine instanceof NanochipModuleMachine) ||
                    !(module = (NanochipModuleMachine) metaMachine).isFormed()
            ) continue;
            ++formed;
        }
        StringBuilder sb = new StringBuilder();
        int shown = 0;
        for (BlockPos pos : slots) {
            if (shown >= 6) break;
            if (shown > 0) {
                sb.append(" | ");
            }
            sb.append(pos.toShortString()).append('=').append(describeSlotContent(level, pos));
            ++shown;
        }
        if (slots.size() > shown) {
            sb.append(" | \u2026\u53e6 ").append(slots.size() - shown).append(" \u683c");
        }
        return "\u4e0a\u6b21\u6210\u529f\u5339\u914d\u7684 F \u4f4d " + slots.size() +
            " \u4e2a\uff0c\u5176\u4e2d\u5df2\u6210\u5f62\u6a21\u5757 " + formed + " \u4e2a\uff1a" + String.valueOf(sb);
    }

    /** 一格上现在是什么（模块/NAC 模块机 → 种类；否则方块 id）。 */
    private static String describeSlotContent(Level level, BlockPos pos) {
        MetaMachine machine;
        MetaMachine metaMachine = machine = level == null ? null :
            MetaMachine.getMachine((BlockGetter) level, (BlockPos) pos);
        if (machine instanceof NanochipModuleMachine) {
            NanochipModuleMachine module = (NanochipModuleMachine) machine;
            return module.getModuleKind().nameZh() +
                (module.isFormed() ? " \u00b7 \u5df2\u6210\u5f62" : " \u00b7 \u672a\u6210\u5f62");
        }
        ResourceLocation id = level == null ? null :
            BuiltInRegistries.BLOCK.getKey(level.getBlockState(pos).getBlock());
        String base = id == null ? "\u53d6\u4e0d\u5230\u65b9\u5757 id" : id.toString();
        return machine == null ? base : base + " \u00b7 " + machine.getClass().getSimpleName();
    }

    private static String describeCandidates(PatternError error) {
        List candidates = error.getCandidates();
        if (candidates == null || candidates.isEmpty()) {
            return "GTCEu \u672a\u7ed9\u51fa\u5019\u9009\u8868";
        }
        StringBuilder sb = new StringBuilder();
        int groups = 0;
        for (List<?> group : (List<List<?>>) candidates) {
            ItemStack first;
            if (group == null || group.isEmpty()) continue;
            if (groups >= 6) {
                sb.append(" / \u2026");
                break;
            }
            if (groups > 0) {
                sb.append(" / ");
            }
            ResourceLocation id = (first = (ItemStack) group.get(0)).isEmpty() ? null :
                BuiltInRegistries.ITEM.getKey(first.getItem());
            sb.append(id == null ? "\u7a7a" : id.toString());
            if (group.size() > 1) {
                sb.append("(+").append(group.size() - 1).append(')');
            }
            ++groups;
        }
        return sb.length() == 0 ? "GTCEu \u672a\u7ed9\u51fa\u5019\u9009\u8868" : sb.toString();
    }
}
