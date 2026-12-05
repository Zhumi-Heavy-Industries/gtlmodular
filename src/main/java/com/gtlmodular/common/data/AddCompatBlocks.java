package com.gtlmodular.common.data;

import com.gregtechceu.gtceu.api.pattern.Predicates;
import com.gregtechceu.gtceu.api.pattern.TraceabilityPredicate;
import com.lowdragmc.lowdraglib.utils.BlockInfo;
import com.tterrag.registrate.util.entry.BlockEntry;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraftforge.registries.ForgeRegistries;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;

/**
 * 与 GTL Additions 共用的结构方块桥接。
 *
 * <p>3.6.2+ 的 Add 自带 {@code gtladditions:nanochip_complex_glass} / {@code extreme_density_casing} /
 * {@code quantum_glass}，而 3.3-fix15 一个都没有。本模组对这三件都注册了<b>同名替身</b>
 * （{@link NanochipBlocks#COMPLEX_GLASS}、{@link AddFallbackBlocks}），结构判定统一走这里的
 * 「Add 的在就收 Add 的、不在就收替身」—— 两个版本都能成形，老存档里放的是哪一块都认。
 *
 * <p>一律用<b>注册表按 id 取</b>而不是编译期依赖 Add 的类：既兼容普通版/亚空间版，
 * 也避免加载顺序导致的“注册表还没填满 ⇒ 取到 null”问题（谓词在实际结构检查时才解析）。
 */
public final class AddCompatBlocks {

    public static final ResourceLocation NANOCHIP_COMPLEX_GLASS =
            new ResourceLocation("gtladditions", "nanochip_complex_glass");
    public static final ResourceLocation EXTREME_DENSITY_CASING =
            new ResourceLocation("gtladditions", "extreme_density_casing");
    public static final ResourceLocation QUANTUM_GLASS =
            new ResourceLocation("gtladditions", "quantum_glass");

    private AddCompatBlocks() {
    }

    @Nullable
    public static Block glassBlock() {
        Block add = ForgeRegistries.BLOCKS.getValue(NANOCHIP_COMPLEX_GLASS);
        // 3.3-fix15 没有 gtladditions:nanochip_complex_glass ⇒ 回落到本模组自有方块。
        return add != null ? add : NanochipBlocks.COMPLEX_GLASS.get();
    }

    public static ItemStack glassStack() {
        Block block = glassBlock();
        return block == null ? ItemStack.EMPTY : new ItemStack(block.asItem());
    }

    /** 结构判定用的延迟谓词：解析发生在结构检查时，而不是机器注册窗口。 */
    public static TraceabilityPredicate glassPredicate() {
        return blockPredicate(NANOCHIP_COMPLEX_GLASS, NanochipBlocks.COMPLEX_GLASS);
    }

    /** 极密机械方块：Add 的在就收 Add 的，3.3 上回落到 {@link AddFallbackBlocks#EXTREME_DENSITY_CASING}。 */
    public static TraceabilityPredicate extremeDensityCasingPredicate() {
        return blockPredicate(EXTREME_DENSITY_CASING, AddFallbackBlocks.EXTREME_DENSITY_CASING);
    }

    /** 量子玻璃：Add 的在就收 Add 的，3.3 上回落到 {@link AddFallbackBlocks#QUANTUM_GLASS}。 */
    public static TraceabilityPredicate quantumGlassPredicate() {
        return blockPredicate(QUANTUM_GLASS, AddFallbackBlocks.QUANTUM_GLASS);
    }

    /**
     * 「Add 的方块 或 本模组替身」二选一的结构谓词。
     *
     * @param addId Add 里的方块 id（可能不存在于 3.3）
     * @param own   本模组的替身条目
     */
    public static TraceabilityPredicate blockPredicate(ResourceLocation addId, BlockEntry<? extends Block> own) {
        return Predicates.custom(state -> {
            for (Block block : candidates(addId, own)) {
                if (state.getBlockState().getBlock() == block) {
                    return true;
                }
            }
            return false;
        }, () -> {
            List<BlockInfo> infos = new ArrayList<>();
            for (Block block : candidates(addId, own)) {
                infos.add(new BlockInfo(block.defaultBlockState()));
            }
            return infos.toArray(new BlockInfo[0]);
        });
    }

    /** 便捷重载：Add 侧固定在 {@code gtladditions} 命名空间。 */
    public static TraceabilityPredicate blockPredicate(String addPath, BlockEntry<? extends Block> own) {
        return blockPredicate(new ResourceLocation("gtladditions", addPath), own);
    }

    private static List<Block> candidates(ResourceLocation addId, BlockEntry<? extends Block> own) {
        List<Block> blocks = new ArrayList<>(2);
        Block add = ForgeRegistries.BLOCKS.getValue(addId);
        if (add != null) {
            blocks.add(add);
        }
        Block mine = own.get();
        if (mine != null && !blocks.contains(mine)) {
            blocks.add(mine);
        }
        return blocks;
    }
}
