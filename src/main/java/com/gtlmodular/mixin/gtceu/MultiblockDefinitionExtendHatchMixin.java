package com.gtlmodular.mixin.gtceu;

import com.gregtechceu.gtceu.api.machine.MultiblockMachineDefinition;
import com.gregtechceu.gtceu.api.pattern.BlockPattern;
import com.gtlmodular.common.machine.fuel.ExtendHatchPredicate;
import com.gtlmodular.common.machine.fuel.HatchQuotaRepair;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import java.util.function.Supplier;

/**
 * 在结构构建期间登记「当前是哪台机器」。
 *
 * <h2>为什么需要这一层</h2>
 * <p>线程仓 / 超频仓只应出现在<b>会读它们的机器</b>上，而唯一能追加仓室位置的入口
 * {@code Predicates.abilities} 或结构收尾 {@code HatchQuotaRepair} 拿不到
 * 「正在为谁构建结构」。结构本身是惰性的 {@code Supplier<BlockPattern>}
 * （首次 {@code getPattern()} / 预览时才 build），所以这里把供应商包一层：
 * 构建期间登记机器 id，构建结束立即清除。
 *
 * <h2>为什么对所有机器都包</h2>
 * <p>线程仓补位需要按命名空间 / 增强版名单判定归属（见
 * {@code HatchQuotaRepair#threadHatchAllowed()}），因此每台机器都要留下凭据；
 * 增强版专属的超频 / 加速仓仍由 {@link ExtendHatchPredicate} 内部按 id 判断，
 * 非增强版机器不会被动结构。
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
        return () -> {
            HatchQuotaRepair.pushBuild(id);
            try {
                return ExtendHatchPredicate.buildWithCredential(id, original);
            } finally {
                HatchQuotaRepair.popBuild();
            }
        };
    }
}
