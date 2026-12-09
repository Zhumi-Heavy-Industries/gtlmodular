package com.gtlmodular.mixin.enhancedcore;

import com.gregtechceu.gtceu.api.machine.MachineDefinition;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.world.item.ItemStack;

import org.spongepowered.asm.mixin.Mixin;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

import java.util.List;
import java.util.function.BiConsumer;

/**
 * 把增强版「支持线程仓」那行的后半句删掉。
 *
 * <h2>原文</h2>
 * <p>{@code tooltip.gtl_enhancedcore.hatch.thread} =
 * <blockquote>支持§6线程仓§r；线程数由线程仓决定，未装仓按§f1§r条计</blockquote>
 * 后半句是旧口径（「没装仓也按 1 条算」）。现在的行为是：<b>没装线程仓就不补模式页、
 * 也不显示线程数</b>，所以这句话已经误导玩家。
 *
 * <h2>做法</h2>
 * <p>增强版在 {@code IvNativeTooltipMixin} 里用 {@code @ModifyReturnValue} 包了
 * {@code MachineDefinition#getTooltipBuilder}，把 {@code HatchCapabilityTooltip.append(...)}
 * 挂到物品 tooltip 上。我们在<b>同一个方法、同一个返回点</b>再包一层（优先级 1500 ⇒ 更晚应用，
 * 在它外面），等它填完逐行比对翻译键，命中就换成只有前半句的文本。
 *
 * <p>不改对方 jar 的语言文件：那是另一份 jar，改动会被覆盖、升级即丢。
 * {@code require = 0} + {@code @Pseudo}：增强版没装或它改了实现都不会崩，最多那句还在。
 */
@Pseudo
@Mixin(value = MachineDefinition.class, remap = false, priority = 1500)
public abstract class EnhancedcoreThreadTooltipMixin {

    /** 被改写的翻译键。 */
    private static final String THREAD_KEY = "tooltip.gtl_enhancedcore.hatch.thread";

    /** 只保留前半句。颜色码与原文一致，视觉上不突兀。 */
    private static final String THREAD_SHORT = "支持§6线程仓§r";

    @ModifyReturnValue(method = "getTooltipBuilder", at = @At("RETURN"), remap = false)
    private BiConsumer<ItemStack, List<Component>> gtlmodular$shortenThreadLine(
            BiConsumer<ItemStack, List<Component>> upstream) {
        if (upstream == null) {
            return null;
        }
        return (stack, lines) -> {
            upstream.accept(stack, lines);
            try {
                for (int i = 0; i < lines.size(); i++) {
                    Component line = lines.get(i);
                    if (line == null) {
                        continue;
                    }
                    if (line.getContents() instanceof TranslatableContents translatable
                            && THREAD_KEY.equals(translatable.getKey())) {
                        lines.set(i, Component.literal(THREAD_SHORT));
                    }
                }
            } catch (RuntimeException | LinkageError ignored) {
                // 列表不可变等意外：宁可留着原文本，也不能让 tooltip 画不出来
            }
        };
    }
}
