package com.gtlmodular.mixin.enhancedcore;

import com.gregtechceu.gtceu.api.machine.multiblock.WorkableElectricMultiblockMachine;

import net.minecraft.network.chat.Component;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;

/**
 * 清理增强版机器界面上的冗余行：
 * <ol>
 *   <li>去掉「结构装入超级猪咪样板总成时启用跨配方类型并行」的黄字；</li>
 *   <li>去掉重复出现的并行行（同一句话、同一个数值只保留一行）。</li>
 * </ol>
 *
 * <h2>为什么要拦</h2>
 * <p>增强版（GTL-Enhancedcore）在 {@code IvMachineDisplay#update} 里，当机器是它接管的
 * 「IV 隔离目标」且当前<b>没有</b>开启跨配方时，会往机器界面的显示文本列表里追加一行
 * {@code gtl_enhancedcore.tooltip.iv_native.1}：
 * <blockquote>结构装入§6超级猪咪样板总成§r时启用跨配方类型并行模式，否则按原版机器模式运行</blockquote>
 * 按现在的口径，跨配方由<b>线程仓</b>提供（模式与配置页也由本模组补），这句话已经不再成立，
 * 留着只会误导玩家去装样板总成。
 *
 * <h2>怎么拦</h2>
 * <p>增强版的 {@code GalaxyMachineDisplayMixin} 用 {@code @ModifyArg} 把
 * {@code ComponentPanelWidget} 的文本 consumer 换成了 {@code IvMachineDisplay.wrap(...)} 的返回值。
 * 我们在同一个注入点上、以<b>更低的优先级（更大的数字 = 更晚应用）</b>再包一层：
 * 增强版先包好，我们在它外面，等它填完再删那一行。
 * 优先级取 1500（增强版默认 1000）—— 小于 1000 会先于它执行，那时这行还没加进去，拦不到。
 *
 * <p>不直接改增强版的 lang：那是另一份 jar，改语言文件会被它覆盖，而且升级就丢。
 *
 * <h2>为什么还要去重并行行</h2>
 * <p>增强版的 {@code PlusFactoryMachine.addDisplayText} 先调 {@code super.addDisplayText(text)}
 * （基类已经写过一行 {@code gtceu.multiblock.parallel}），随后自己又
 * {@code addParallelsLine(getMaxParallel())} 写一次，界面上就出现两行一模一样的
 * 「同时处理至多 N 个配方」。两行数值相同，纯属重复，玩家会误以为有两个不同上限。
 *
 * <p>只删除<b>内容完全相同</b>的并行行；两行数值不同（例如并行仓 1 与机器自身 256）
 * 一律保留，那是口径问题，需要靠上游版本或 Jade 修正，不能在这里硬删掉其中一行。
 */
@Pseudo
@Mixin(value = WorkableElectricMultiblockMachine.class, remap = false, priority = 1500)
public abstract class EnhancedcoreNativeTooltipMixin {

    /** 要剔除的翻译键（增强版 {@code IvMachineDisplay} 用的就是它）。 */
    private static final String HIDE_KEY = "gtl_enhancedcore.tooltip.iv_native.1";

    /** 并行行的翻译键：只有它参与「完全相同才去重」。 */
    private static final String PARALLEL_KEY = "gtceu.multiblock.parallel";

    @ModifyArg(
        method = "createUIWidget",
        at = @At(
            value = "INVOKE",
            target = "Lcom/lowdragmc/lowdraglib/gui/widget/ComponentPanelWidget;" +
                "<init>(IILjava/util/function/Consumer;)V"
        ),
        index = 2,
        require = 0,
        remap = false
    )
    private Consumer<List<Component>> gtlmodular$initialDisplay(Consumer<List<Component>> upstream) {
        return gtlmodular$strip(upstream);
    }

    @ModifyArg(
        method = "createUIWidget",
        at = @At(
            value = "INVOKE",
            target = "Lcom/lowdragmc/lowdraglib/gui/widget/ComponentPanelWidget;" +
                "textSupplier(Ljava/util/function/Consumer;)Lcom/lowdragmc/lowdraglib/gui/widget/ComponentPanelWidget;"
        ),
        index = 0,
        require = 0,
        remap = false
    )
    private Consumer<List<Component>> gtlmodular$updatedDisplay(Consumer<List<Component>> upstream) {
        return gtlmodular$strip(upstream);
    }

    private static Consumer<List<Component>> gtlmodular$strip(Consumer<List<Component>> upstream) {
        if (upstream == null) {
            return null;
        }
        return lines -> {
            upstream.accept(lines);
            try {
                lines.removeIf(EnhancedcoreNativeTooltipMixin::isHiddenLine);
                gtlmodular$dedupParallelLines(lines);
            } catch (RuntimeException | LinkageError ignored) {
                // 列表不可变等意外：宁可留着那行，也不能让机器界面画不出来
            }
        };
    }

    /**
     * 并行行去重：保留第一次出现的那一条，删除之后内容完全相同的副本。
     *
     * <p>从前往后遍历，保证留下的是基类（super）写入的那一行；用渲染后的字符串比较，
     * 因此「256」与「1」不会被当成同一行。
     */
    private static void gtlmodular$dedupParallelLines(List<Component> lines) {
        Set<String> seen = new HashSet<>(4);
        for (Iterator<Component> it = lines.iterator(); it.hasNext();) {
            Component line = it.next();
            if (!PARALLEL_KEY.equals(gtlmodular$keyOf(line))) {
                continue;
            }
            if (!seen.add(line.getString())) {
                it.remove();
            }
        }
    }

    private static String gtlmodular$keyOf(Component line) {
        if (line == null) {
            return null;
        }
        try {
            return line.getContents() instanceof net.minecraft.network.chat.contents
                    .TranslatableContents translatable ? translatable.getKey() : null;
        } catch (RuntimeException | LinkageError ignored) {
            return null;
        }
    }

    private static boolean isHiddenLine(Component line) {
        if (line == null) {
            return false;
        }
        try {
            return HIDE_KEY.equals(line.getContents() instanceof net.minecraft.network.chat.contents
                    .TranslatableContents translatable ? translatable.getKey() : null);
        } catch (RuntimeException | LinkageError ignored) {
            return false;
        }
    }
}
