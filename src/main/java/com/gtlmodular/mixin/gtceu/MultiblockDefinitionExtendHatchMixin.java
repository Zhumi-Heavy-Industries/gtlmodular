package com.gtlmodular.mixin.gtceu;

import com.gregtechceu.gtceu.api.machine.MultiblockMachineDefinition;
import com.gregtechceu.gtceu.api.pattern.BlockPattern;
import com.gtlmodular.common.machine.fuel.AccelerateHatchPredicate;
import com.gtlmodular.common.machine.fuel.ExtendHatchPredicate;
import com.gtlmodular.common.machine.fuel.HatchQuotaRepair;

import net.minecraft.resources.ResourceLocation;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import java.util.function.Supplier;

/**
 * 结构工厂包装：登记「当前在给哪台机器建结构」，并在结构<b>完全定型之后</b>补加速仓。
 *
 * <h2>为什么需要这一层</h2>
 * <p>线程仓 / 超频仓只应出现在<b>会读它们的机器</b>上，而唯一能追加仓室位置的入口
 * {@code Predicates.abilities} 或结构收尾 {@code HatchQuotaRepair} 拿不到
 * 「正在为谁构建结构」。结构本身是惰性的 {@code Supplier<BlockPattern>}
 * （首次 {@code getPattern()} / 预览时才 build），所以这里把供应商包一层：
 * 构建期间登记机器 id，构建结束立即清除。
 *
 * <h2>★ 0.3.644：加速仓改为「所有结构都补」，且在增强版改写之后</h2>
 * <p>用户口径：「加速仓应该能放到所有结构上」。旧实现的缺口是：
 * <ul>
 *   <li>增强版自建结构的机器（如「大型熔炉」）根本不走 {@code GtlMegastructurePatterns.replace}，
 *       {@code EnhancedcoreReplaceHatchMixin} 永远不会触发 ⇒ 没有加速仓位；</li>
 *   <li>而增强版机器的结构构建处在「扩展窗口内」，{@code HatchQuotaRepair} 会整体早退
 *       （那里的早退是为了不破坏 {@code replace(...)} 的 requiredParts 校验）。</li>
 * </ul>
 *
 * <p>现在把加速仓补位放到<b>本包装的最外层</b> —— 也就是
 * 「增强版的 replace / restrict / hollowing 全部跑完之后」。
 * 这一点很关键：
 * <ul>
 *   <li>增强版的所有结构校验都在它自己的供应商内完成，此时早已跑完；</li>
 *   <li>我们只往 {@code limited} 里 <b>add</b> 新的 {@link com.gregtechceu.gtceu.api.pattern.predicates.SimplePredicate}，
 *       不改任何既有谓词的数值 ⇒ 后续没有人再校验「原始规则」；</li>
 *   <li>{@code NativeStructureHollowing.isFixedOpaque} 只影响「壳体是否可隐藏」，
 *       遇到多出来的 limited 项只会更保守（不隐藏），不会抛异常。</li>
 * </ul>
 *
 * <p>发电机例外由 {@link HatchQuotaRepair#appendAccelerateToAll} 内部判定。
 *
 * <h2>嵌套构建</h2>
 * <p>凭据用栈管理，重复进入会正确嵌套与恢复，不会因为某台机器构建失败而把凭据永久污染给下一台。
 */
@Mixin(value = MultiblockMachineDefinition.class, remap = false)
public abstract class MultiblockDefinitionExtendHatchMixin {

    @ModifyVariable(method = "setPatternFactory", at = @At("HEAD"), argsOnly = true, remap = false)
    private Supplier<BlockPattern> gtlmodular$tagBuild(Supplier<BlockPattern> original) {
        if (original == null) {
            return null;
        }
        MultiblockMachineDefinition definition = (MultiblockMachineDefinition) (Object) this;
        ResourceLocation id = definition == null ? null : definition.getId();

        // ★ 0.3.651：必须 memoize。IMultiController#getPattern() 每次都调
        //   patternFactory.get()，而工厂内部会重新构建 BlockPattern。
        //   若不缓存，每检查一次结构就会<再>追加一遍增益仓分支 ->
        //   结构预览里会列出一整排重复的「最多 1 个」分组（用户实测 11 组）。
        Supplier<BlockPattern> memoized = com.google.common.base.Suppliers.memoize(() -> {
            HatchQuotaRepair.pushBuild(id);
            try {
                BlockPattern pattern = ExtendHatchPredicate.buildWithCredential(id, original);
                // 最外层收尾：此时增强版的 replace / restrict / hollowing 均已跑完，
                // 补充加速仓不会再影响任何结构校验。
                if (AccelerateHatchPredicate.shouldExtend()) {
                    HatchQuotaRepair.appendAccelerateToAll(pattern);
                }
                return pattern;
            } finally {
                HatchQuotaRepair.popBuild();
            }
        });
        return memoized::get;
    }
}
