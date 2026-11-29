package com.gtlmodular.common.machine.fuel;

import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.machine.feature.multiblock.IMaintenanceMachine;
import com.gtlmodular.common.config.GTLModularConfig;
import org.gtlcore.gtlcore.api.machine.trait.IRecipeCapabilityMachine;
import org.gtlcore.gtlcore.common.machine.multiblock.part.maintenance.IAutoConfigurationMaintenanceHatch;

/**
 * 可配置维护舱（{@code durationMultiplier}）与加速舱（{@code percentage}）的<b>加速效果仲裁</b>。
 *
 * <h2>为什么需要</h2>
 * <p>两个舱都在缩 {@code recipe.duration}，但生效点不同：
 * <ul>
 *   <li>可配置维护舱：{@code AutoConfigurationMaintenanceHatchPartMachine#modifyRecipe}，
 *       在 {@code WorkableMultiblockMachine#doModifyRecipe} 遍历部件时先乘一次
 *       {@code durationMultiplier}（gtladditions 的 mixin 把下限放到 0.05，越小越快）；</li>
 *   <li>加速舱：自身 {@code modifyRecipe} 是空实现，由 {@link AccelerateHatchLogic#applyIfNeeded}
 *       在 {@code setupRecipe} / 引擎 {@code modifyRecipe} 里后乘一次 {@code percentage/100}。</li>
 * </ul>
 * 两者同时装 ⇒ 先乘维护舱再乘加速舱 ⇒ <b>倍率相乘</b>（例 0.2 × 0.24 = 0.048），
 * 相当于两个舱的加速叠加，既不符合任一舱的面板读数，也违背 GTO「同类加速只取一份」的口径。
 *
 * <h2>口径</h2>
 * <p>加速效果 = 时长倍率（越小越快）。同结构内两个舱都在时：
 * <ul>
 *   <li>维护舱倍率 ≤ 加速舱倍率 ⇒ 维护舱更优（或相等）：<b>加速舱不生效</b>，
 *       保留维护舱已经乘好的结果；</li>
 *   <li>加速舱倍率 &lt; 维护舱倍率 ⇒ 加速舱更优：把维护舱已乘的倍率<b>除掉</b>，
 *       换成加速舱倍率（{@code duration × accFactor / maintFactor}），只生效最快的一个。</li>
 * </ul>
 *
 * <h2>边界与安全</h2>
 * <ul>
 *   <li>没有可配置维护舱 / 维护舱倍率 = 1（无加速）⇒ 不干预，加速舱照常生效；</li>
 *   <li>没有加速舱 ⇒ 不涉及本仲裁；</li>
 *   <li>只依赖 gtlcore 的 {@link IAutoConfigurationMaintenanceHatch} 接口（编译期/运行时都在），
 *       <b>不硬链 gtladditions 的类</b>，避免可选依赖缺失时崩；</li>
 *   <li>整个仲裁受 {@link GTLModularConfig#isGainHatchArbiter()} 控制，关掉即恢复叠加旧行为。</li>
 * </ul>
 */
public final class GainHatchArbiter {

    private GainHatchArbiter() {
    }

    /** 仲裁开关：只认配置，调用方已确认有加速舱。 */
    public static boolean enabled() {
        return GTLModularConfig.isGainHatchArbiter();
    }

    /**
     * <b>当前真正生效</b>的可配置维护舱时长倍率；没有 / 不是可配置维护舱 ⇒ {@code 1.0f}（无加速）。
     *
     * <p>为什么不遍历部件：gtlcore 的 {@code WorkableMultiblockMachineMixin#doModifyRecipe}
     * 只调<b>单台</b> {@code maintenanceMachine.modifyRecipe()}，不遍历所有部件。
     * 若结构里装了可配置维护舱、但它不是当前生效的 maintenanceMachine（例如还有别的维护舱），
     * 它的倍率根本没乘进 duration——此时若还去仲裁、除一次倍率，会把时长错误放大。
     * 因此必须用与 gtlcore 同一个权威入口 {@link IRecipeCapabilityMachine#getMaintenanceMachine()} 判断。
     */
    public static float maintenanceFactor(MetaMachine machine) {
        if (!(machine instanceof IRecipeCapabilityMachine cap)) {
            return 1.0f;
        }
        IMaintenanceMachine maint = cap.getMaintenanceMachine();
        if (maint instanceof IAutoConfigurationMaintenanceHatch hatch) {
            float f = hatch.getDurationMultiplier();
            return f > 0.0f ? f : 1.0f;
        }
        return 1.0f;
    }
}
