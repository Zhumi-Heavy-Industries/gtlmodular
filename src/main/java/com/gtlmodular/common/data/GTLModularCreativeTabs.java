package com.gtlmodular.common.data;

import com.gregtechceu.gtceu.api.block.IMachineBlock;
import com.gregtechceu.gtceu.api.machine.MachineDefinition;
import com.gregtechceu.gtceu.api.machine.MultiblockMachineDefinition;
import com.gregtechceu.gtceu.api.machine.multiblock.PartAbility;
import com.gtlmodular.GTLModular;
import com.gtlmodular.common.data.fuel.AccelerateHatches;
import com.gtlmodular.common.data.fuel.OverclockHatches;
import com.gtlmodular.common.data.thread.ThreadHatchMachines;
import com.tterrag.registrate.util.entry.RegistryEntry;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.HashSet;
import java.util.Set;
import java.util.stream.IntStream;

import static com.gtlmodular.common.data.GTLModularMachines.REGISTRATE;

/**
 * 创造模式标签页。
 *
 * <p>旧标签页（{@code itemGroup.gtlmodular.creative_tab}）是「更多实用设备-机器」，只放
 * <b>机器方块</b>（多方块控制器 + 单方块机器）；本类再补两个分类：
 * <ul>
 *   <li>{@link #ITEMS}（{@code gtlmodular:items}）：普通物品（非方块物品）；</li>
 *   <li>{@link #MULTIBLOCK_PARTS}（{@code gtlmodular:multiblock_parts}）：多方块结构用的
 *       舱室/仓/机壳等结构部件（PartAbility 可插的仓 + 非机器的结构方块）。</li>
 * </ul>
 *
 * <p>「哦鲸鲸终端」的 {@link #TOOLS} 页保持原样，只收终端类工具。
 *
 * <p><b>不重不漏</b>：三个分类都从本模组 Registrate 的全量方块/物品里按同一套规则分类，
 * 每个条目只会命中一个分类；被 {@code setCreativeTab(entry, null)} 显式隐藏的条目
 * （如 {@code nanochip_splitter}）三页都不显示。
 */
public final class GTLModularCreativeTabs {

    /** 物品页：普通物品（方块物品由方块页负责）。 */
    public static RegistryEntry<CreativeModeTab> ITEMS;

    /** 多方块舱室页：结构里用的仓/舱室部件与非机器结构方块。 */
    public static RegistryEntry<CreativeModeTab> MULTIBLOCK_PARTS;

    /** 工具页：目前只收「哦鲸鲸终端」；后续工具物品直接加进 displayItems 即可。 */
    public static RegistryEntry<CreativeModeTab> TOOLS;

    private GTLModularCreativeTabs() {}

    /** 分类用的部件方块集合：首次显示时才构建（注册期调用会把 PartAbility 的空表记忆化）。 */
    private static Set<Block> partMachineBlocks;

    /** 触发类初始化并建好三个标签页（机器页在 {@link GTLModularMachines} 里）。 */
    public static void init() {
        ITEMS = REGISTRATE.defaultCreativeTab(REGISTRATE, "items", builder -> {
            builder.title(Component.translatable("itemGroup.gtlmodular.items"));
            builder.icon(GTLModularCreativeTabs::itemsTabIcon);
            builder.displayItems(GTLModularCreativeTabs::acceptItems);
            builder.build();
        }).register();

        MULTIBLOCK_PARTS = REGISTRATE.defaultCreativeTab(REGISTRATE, "multiblock_parts", builder -> {
            builder.title(Component.translatable("itemGroup.gtlmodular.multiblock_parts"));
            builder.icon(GTLModularCreativeTabs::multiblockPartsTabIcon);
            builder.displayItems(GTLModularCreativeTabs::acceptMultiblockParts);
            builder.build();
        }).register();

        TOOLS = REGISTRATE.defaultCreativeTab(REGISTRATE, "tools", builder -> {
            builder.title(Component.translatable("itemGroup.gtlmodular.tools"));
            builder.icon(() -> GTLModularItems.WHALE_TERMINAL == null
                    ? new ItemStack(Items.LAPIS_LAZULI)
                    : GTLModularItems.WHALE_TERMINAL.asStack());
            builder.displayItems((params, output) -> {
                if (GTLModularItems.WHALE_TERMINAL != null) {
                    output.accept(GTLModularItems.WHALE_TERMINAL.get());
                }
            });
            builder.build();
        }).register();

        GTLModular.LOGGER.debug("[gtlmodular] 物品/多方块舱室/工具创造标签页已就绪: {} / {} / {}",
                ITEMS.getId(), MULTIBLOCK_PARTS.getId(), TOOLS.getId());
    }

    // ------------------------------------------------------------------ 分类填充

    /** 机器页的显示生成器（由 {@link GTLModularMachines} 的旧标签页引用）。 */
    static void acceptMachines(CreativeModeTab.ItemDisplayParameters params, CreativeModeTab.Output output) {
        accept(Category.MACHINES, output);
    }

    private static void acceptItems(CreativeModeTab.ItemDisplayParameters params, CreativeModeTab.Output output) {
        accept(Category.ITEMS, output);
    }

    private static void acceptMultiblockParts(CreativeModeTab.ItemDisplayParameters params,
                                              CreativeModeTab.Output output) {
        accept(Category.MULTIBLOCK_PARTS, output);
    }

    private static void accept(Category category, CreativeModeTab.Output output) {
        // 方块：方块物品统一在这里输出，物品循环里跳过 BlockItem，保证不重复。
        for (RegistryEntry<Block> entry : REGISTRATE.getAll(Registries.BLOCK)) {
            if (!isShown(entry)) {
                continue;
            }
            Block block = entry.get();
            Item item = block.asItem();
            if (item == Items.AIR) {
                continue;
            }
            if (categorize(block, entry.getId().getPath()) == category) {
                output.accept(item);
            }
        }
        // 普通物品：非方块物品（方块物品已在上面的方块循环里输出）。
        for (RegistryEntry<Item> entry : REGISTRATE.getAll(Registries.ITEM)) {
            if (!isShown(entry)) {
                continue;
            }
            Item item = entry.get();
            if (item instanceof BlockItem || isToolItem(item)) {
                continue;
            }
            if (category == Category.ITEMS) {
                output.accept(item);
            }
        }
    }

    private static Category categorize(Block block, String path) {
        if (block instanceof IMachineBlock machineBlock) {
            MachineDefinition definition = machineBlock.getDefinition();
            // 多方块控制器 = 机器；无 PartAbility 的单方块机器 = 机器。
            if (definition instanceof MultiblockMachineDefinition || !isPartMachine(block, path)) {
                return Category.MACHINES;
            }
            return Category.MULTIBLOCK_PARTS;
        }
        // 非机器方块（机壳/玻璃/管道等）都是多方块结构的建造部件。
        return Category.MULTIBLOCK_PARTS;
    }

    private static boolean isPartMachine(Block block, String path) {
        // 真空传送管道是结构部件，但 GTCEu 注册时没挂 PartAbility，只能按 id 兜底。
        if ("nanochip_vacuum_pipe".equals(path)) {
            return true;
        }
        return partMachineBlocks().contains(block);
    }

    /**
     * 收集所有 PartAbility（含本模组自建的线程/超频/加速仓能力）下的方块。
     *
     * <p>用 {@link PartAbility#getBlocks(int...)} 直接读注册表，而不用
     * {@link PartAbility#getAllBlocks()}：后者是记忆化快照，GTCEu 早期构建结构谓词时
     * 可能已经把它冻在「本模组机器尚未注册」的状态，用来分类会漏掉后注册的仓。
     */
    private static Set<Block> partMachineBlocks() {
        if (partMachineBlocks != null) {
            return partMachineBlocks;
        }
        int[] allTiers = IntStream.rangeClosed(0, 31).toArray();
        Set<Block> blocks = new HashSet<>();
        for (Field field : PartAbility.class.getDeclaredFields()) {
            if (!Modifier.isStatic(field.getModifiers())
                    || !PartAbility.class.isAssignableFrom(field.getType())) {
                continue;
            }
            try {
                PartAbility ability = (PartAbility) field.get(null);
                if (ability != null) {
                    blocks.addAll(ability.getBlocks(allTiers));
                }
            } catch (IllegalAccessException ignored) {
                // 公开静态常量，正常不会走到这里
            }
        }
        // 本模组自建的 PartAbility 不在 PartAbility 类的静态常量里，单独补上。
        blocks.addAll(ThreadHatchMachines.THREAD_HATCH.getBlocks(allTiers));
        blocks.addAll(OverclockHatches.OVERCLOCK_HATCH.getBlocks(allTiers));
        blocks.addAll(AccelerateHatches.ACCELERATE_HATCH.getBlocks(allTiers));
        partMachineBlocks = blocks;
        return blocks;
    }

    /** 显式隐藏（TAB_LOOKUP 置 null）的条目不进任何分类页。 */
    private static boolean isShown(RegistryEntry<?> entry) {
        return REGISTRATE.isInCreativeTab(entry, GTLModularMachines.CREATIVE_TAB);
    }

    private static boolean isToolItem(Item item) {
        return GTLModularItems.WHALE_TERMINAL != null && GTLModularItems.WHALE_TERMINAL.get() == item;
    }

    // ------------------------------------------------------------------ 图标

    private static ItemStack itemsTabIcon() {
        for (RegistryEntry<Item> entry : REGISTRATE.getAll(Registries.ITEM)) {
            Item item = entry.get();
            if (!(item instanceof BlockItem) && !isToolItem(item)) {
                return new ItemStack(item);
            }
        }
        return new ItemStack(Items.DIAMOND);
    }

    private static ItemStack multiblockPartsTabIcon() {
        for (MachineDefinition definition : ThreadHatchMachines.THREAD_HATCHES.values()) {
            return definition.asStack();
        }
        return new ItemStack(Items.IRON_BARS);
    }

    private enum Category {
        MACHINES,
        ITEMS,
        MULTIBLOCK_PARTS
    }
}
