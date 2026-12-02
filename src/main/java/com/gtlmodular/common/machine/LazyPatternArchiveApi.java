package com.gtlmodular.common.machine;

import com.gregtechceu.gtceu.api.machine.MetaMachine;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.wrapper.PlayerInvWrapper;

import appeng.core.definitions.AEItems;
import com.gtlmodular.GTLModular;
import org.gtlcore.gtlcore.common.machine.multiblock.part.ae.MEPatternBufferPartMachine;
import org.gtlcore.gtlcore.common.machine.multiblock.part.ae.MEPatternBufferPartMachineBase;

public final class LazyPatternArchiveApi {

    /** 物品 NBT 上档案容器的键名（tooltip 的调试行会显示它）。 */
    public static final String MOD_ARCHIVE_KEY = LazyPatternArchiveCodec.NBT_STAMP;

    public static final int ARCHIVE_VERSION = LazyPatternArchiveCodec.VERSION;

    private LazyPatternArchiveApi() {}

    public static final class StampResult {

        private final boolean ok;
        private final String messageKey;
        private final Object[] args;

        StampResult(boolean ok, String messageKey, Object[] args) {
            this.ok = ok;
            this.messageKey = messageKey;
            this.args = args == null ? new Object[0] : args;
        }

        public boolean isOk() {
            return ok;
        }

        public void tell(Player player) {
            tellKey(player, messageKey, args);
        }
    }

    public static void tellKey(Player player, String key, Object... args) {
        if (player == null || key == null) {
            return;
        }
        try {
            Level level = player.level();
            if (level != null && level.isClientSide) {
                return;
            }
            player.displayClientMessage(
                Component.translatable(key, args == null ? new Object[0] : args), false
            );
        } catch (Throwable ignored) {}
    }

    public static Object machineAt(Level level, BlockPos pos) {
        if (level == null || pos == null) {
            return null;
        }
        try {
            return MetaMachine.getMachine(level, pos);
        } catch (Throwable ignored) {
            return null;
        }
    }

    public static boolean supports(Object machine) {
        return machine instanceof MEPatternBufferPartMachineBase;
    }

    public static boolean isMolten(Object machine) {
        return machine instanceof MoltenPatternAssemblyPartMachine;
    }

    private static PatternArchiveTarget toTarget(Object machine) {
        if (machine instanceof MoltenPatternAssemblyPartMachine molten) {
            return new MoltenPatternArchiveTarget(molten);
        }
        if (machine instanceof MEPatternBufferPartMachine buffer) {
            return new VanillaPatternArchiveTarget(buffer);
        }
        // 剩下的是"在这个家族里、但不是样板仓本身"的机器（例如代理部件）⇒ 与改动前一样返回 null（报"不支持"）
        return null;
    }

    public static StampResult copyFrom(Object machine, ItemStack stack, Player player) {
        PatternArchiveTarget target = toTarget(machine);
        if (target == null) {
            return new StampResult(
                false, "gtlmodular.pattern_assembly.archive.result.unsupported", null
            );
        }
        try {
            LazyPatternArchiveCodec.Payload payload = target.buildArchive(
                target.includeSettingsInArchive(), target.includeNameInArchive()
            );
            if (payload == null || payload.isEmpty()) {
                return new StampResult(
                    false, "gtlmodular.pattern_assembly.archive.result.source_empty", null
                );
            }
            int need = payload.patternCount;
            int have = countBlankPatterns(player);
            if (have < need) {

                return new StampResult(
                    false,
                    "gtlmodular.pattern_assembly.archive.result.blank_short",
                    new Object[] { need, have }
                );
            }
            if (!LazyPatternArchiveCodec.writeToStack(stack, payload, false)) {
                return new StampResult(
                    false, "gtlmodular.pattern_assembly.archive.result.write_failed", null
                );
            }
            int consumed = extractBlankPatterns(player, need);
            if (consumed != need) {}

            return new StampResult(
                true,
                "gtlmodular.pattern_assembly.archive.result.copied",
                new Object[] { payload.patternCount, consumed }
            );
        } catch (Throwable failure) {
            GTLModular.LOGGER.warn(
                "[gtlmodular] 样板仓归档：复制失败（源机未改动）pos={} 原因={}", target.pos(), failure.toString()
            );
            return new StampResult(false, "gtlmodular.pattern_assembly.archive.result.error", null);
        }
    }

    public static StampResult cutFrom(Object machine, ItemStack stack, Player player) {
        PatternArchiveTarget target = toTarget(machine);
        if (target == null) {
            return new StampResult(
                false, "gtlmodular.pattern_assembly.archive.result.unsupported", null
            );
        }
        try {
            LazyPatternArchiveCodec.Payload payload = target.buildArchive(
                target.includeSettingsInArchive(), target.includeNameInArchive()
            );
            if (payload == null || payload.isEmpty()) {
                // 但 **AE 侧可能仍拿着旧的样板表** ✗ ⇒ 这里也必须补一次"样板表过期"的收尾通知，
                // 让 AE 重新读一次、与机器真实状态收敛；否则就会出现"机器里没有、AE 里一堆"的鬼影 ✗。
                try {
                    target.afterBulkChange();
                } catch (Throwable failure) {

                }
                return new StampResult(
                    false, "gtlmodular.pattern_assembly.archive.result.source_empty", null
                );
            }
            if (!LazyPatternArchiveCodec.writeToStack(stack, payload, true)) {
                return new StampResult(
                    false, "gtlmodular.pattern_assembly.archive.result.write_failed", null
                );
            }
            target.clearAll();
            try {
                target.afterBulkChange();
            } catch (Throwable failure) {

            }

            return new StampResult(
                true,
                "gtlmodular.pattern_assembly.archive.result.cut",
                new Object[] { payload.patternCount }
            );
        } catch (Throwable failure) {
            GTLModular.LOGGER.warn(
                "[gtlmodular] 样板仓归档：剪切异常（已中止）pos={} 原因={}", target.pos(), failure.toString()
            );
            return new StampResult(false, "gtlmodular.pattern_assembly.archive.result.error", null);
        }
    }

    public static StampResult pasteInto(Object machine, ItemStack stack, Player player) {
        PatternArchiveTarget target = toTarget(machine);
        if (target == null) {
            return new StampResult(
                false, "gtlmodular.pattern_assembly.archive.result.unsupported", null
            );
        }
        try {
            LazyPatternArchiveCodec.Payload payload = LazyPatternArchiveCodec.readFromStack(stack);
            if (payload == null || payload.isEmpty()) {
                return new StampResult(
                    false, "gtlmodular.pattern_assembly.archive.result.empty", null
                );
            }
            boolean cutSourced = payload.cutSourced;
            LazyPatternArchiveCodec.ApplyResult result = LazyPatternArchiveCodec.apply(
                target,
                payload,
                target.includeSettingsInArchive(),
                target.includeNameInArchive(),
                target.placeMode()
            );
            if (result == null) {
                return new StampResult(
                    false, "gtlmodular.pattern_assembly.archive.result.error", null
                );
            }
            if (!result.ok) {

                return new StampResult(false, result.messageKey, result.messageArgs);
            }
            if (cutSourced) {
                LazyPatternArchiveCodec.clearStack(stack);

                tellKey(
                    player,
                    "gtlmodular.pattern_assembly.archive.result.cut_consumed",
                    payload.patternCount
                );
            }
            // "样板表过期 + AE 重读"，否则玩家粘回去后 AE 侧仍看不到（要重进游戏才刷新）✗
            target.afterBulkChange();
            return new StampResult(true, result.messageKey, result.messageArgs);
        } catch (Throwable failure) {
            GTLModular.LOGGER.warn(
                "[gtlmodular] 样板仓归档：粘贴异常（已中止，目标机按操作前）pos={} 原因={}",
                target.pos(),
                failure.toString()
            );
            return new StampResult(false, "gtlmodular.pattern_assembly.archive.result.error", null);
        }
    }

    private static ItemStack blankPatternStack() {
        try {
            ItemStack stack = AEItems.BLANK_PATTERN.stack();
            if (stack != null && !stack.isEmpty()) {
                return stack;
            }
        } catch (Throwable ignored) {}
        try {
            Item item = BuiltInRegistries.ITEM.get(new ResourceLocation("ae2", "blank_pattern"));
            if (item != null) {
                return new ItemStack(item);
            }
        } catch (Throwable ignored) {}
        return ItemStack.EMPTY;
    }

    public static int countBlankPatterns(Player player) {
        if (player == null) {
            return 0;
        }
        ItemStack blank = blankPatternStack();
        if (blank.isEmpty()) {
            return 0;
        }
        int count = 0;
        try {
            IItemHandler handler = new PlayerInvWrapper(player.getInventory());
            int slots = handler.getSlots();
            for (int i = 0; i < slots; i++) {
                ItemStack stack = handler.getStackInSlot(i);
                if (!stack.isEmpty() && stack.is(blank.getItem())) {
                    count += stack.getCount();
                }
            }
        } catch (Throwable ignored) {}
        return count;
    }

    public static int extractBlankPatterns(Player player, int amount) {
        if (player == null || amount <= 0) {
            return 0;
        }
        ItemStack blank = blankPatternStack();
        if (blank.isEmpty()) {
            return 0;
        }
        int remaining = amount;
        int consumed = 0;
        try {
            IItemHandler handler = new PlayerInvWrapper(player.getInventory());
            int slots = handler.getSlots();
            for (int i = 0; i < slots && remaining > 0; i++) {
                ItemStack stack = handler.getStackInSlot(i);
                if (stack.isEmpty() || !stack.is(blank.getItem())) {
                    continue;
                }
                int take = Math.min(remaining, stack.getCount());
                ItemStack extracted = handler.extractItem(i, take, false);
                int got = extracted == null ? 0 : extracted.getCount();
                if (got > 0) {
                    remaining -= got;
                    consumed += got;
                } else {
                    break;
                }
            }
        } catch (Throwable failure) {

        }
        return consumed;
    }

    public static boolean hasArchive(ItemStack stack) {
        return LazyPatternArchiveCodec.hasStackArchive(stack);
    }

    /** 工具里的样板张数（读 NBT 的计数键，不解码整份档案 ⇒ tooltip 可以放心每帧问）。 */
    public static int archivePatternCount(ItemStack stack) {
        return LazyPatternArchiveCodec.stackPatternCount(stack);
    }

    public static String archiveSource(ItemStack stack) {
        return LazyPatternArchiveCodec.stackSource(stack);
    }

    public static void clearArchive(ItemStack stack) {
        LazyPatternArchiveCodec.clearStack(stack);
    }
}
