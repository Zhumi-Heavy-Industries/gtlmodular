package com.gtlmodular.mixin.enhancedcore;

import com.gregtechceu.gtceu.api.blockentity.MetaMachineBlockEntity;
import com.gregtechceu.gtceu.api.machine.multiblock.WorkableElectricMultiblockMachine;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;

import org.gtlcore.gtlcore.api.machine.multiblock.ParallelMachine;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import snownee.jade.api.BlockAccessor;

/**
 * 让 Jade 的「同时处理至多 N 个配方」与机器界面（GUI）取同一个数。
 *
 * <h2>问题</h2>
 * <p>GTCEu 的 {@code ParallelProvider#appendServerData} 只做一件事：找到机器上的
 * {@code IParallelHatch}（并行控制仓）并把它的 {@code getCurrentParallel()} 写进
 * serverData 的 {@code parallel} 键。Jade 那一行因此永远读<b>并行仓</b>。
 *
 * <p>而增强版（GTL-Enhancedcore）自己注册的机器，界面上的并行行来自
 * {@code MultiblockDisplayText#addParallelsLine(machine.getMaxParallel())}
 * —— 例如 {@code PlusFactoryMachine} 是「LV 16，每级翻倍，IV 及以上固定 256」，
 * 完全<b>不看</b>并行仓（它的结构里连 {@code PARALLEL_HATCH} 能力位都没有）。
 * 两边于是出现「Jade 说 1、GUI 说 256」这种同一件事两个数。
 *
 * <h2>口径</h2>
 * <p>本注入在 GTCEu 那个 provider 的 {@code appendServerData} 末尾改写 {@code parallel} 键：
 * <ul>
 *   <li>只处理<b>增强版自己注册的机器</b>：机器定义 id 的命名空间为
 *       {@code gtl_enhancedcore}，且机器实现了 gtlcore 的 {@link ParallelMachine}；</li>
 *   <li>值直接取 {@code getMaxParallel()} —— 与 GUI 那行<b>同一个方法</b>，
 *       不引入第三方口径，也不改机器的任何能力；</li>
 *   <li>值 ≤ 1 时删键：GUI 的 {@code addParallelsLine} 在 ≤1 时本来就不画这一行，
 *       留着仓的 1 只会多出一句废话。</li>
 * </ul>
 *
 * <h2>为什么不碰 gtceu: 的隔离目标</h2>
 * <p>{@code gtceu:} 命名空间下的 IV 隔离目标由增强版自己的
 * {@code Jade.IvParallelProviderMixin} 接管（跨配方时的隔离口径），
 * 那套数值我们不复刻、也不覆盖；本注入按命名空间直接放行。
 *
 * <h2>为什么写 {@code putInt}</h2>
 * <p>GTCEu 的客户端那一侧读的是 {@code CompoundTag#getInt}。上游自己也是
 * {@code putInt}；这里照抄同一类型，不制造额外的类型差异（别处混入会写
 * {@code putLong}，虽然 Minecraft 的数值标签会互相兼容，但没必要冒这个险）。
 *
 * <p>Jade 是软依赖：没装时 GTCEu 的这个 provider 类永远不会被加载，本混入也就不会应用。
 */
@Mixin(targets = "com.gregtechceu.gtceu.integration.jade.provider.ParallelProvider",
        remap = false, priority = 2000)
public abstract class EnhancedcoreJadeParallelMixin {

    /** GTCEu {@code ParallelProvider} 与 Jade 客户端共用的键名。 */
    private static final String PARALLEL_KEY = "parallel";

    /** 增强版自己注册机器的命名空间（{@code GTLEnhancedcore.MOD_ID}）。 */
    private static final String ENHANCED_NAMESPACE = "gtl_enhancedcore";

    @Inject(
        method = "appendServerData(Lnet/minecraft/nbt/CompoundTag;Lsnownee/jade/api/BlockAccessor;)V",
        at = @At("TAIL"),
        remap = false,
        require = 0
    )
    private void gtlmodular$alignEnhancedParallel(CompoundTag data, BlockAccessor accessor, CallbackInfo ci) {
        try {
            if (!(accessor.getBlockEntity() instanceof MetaMachineBlockEntity entity)) {
                return;
            }
            if (!(entity.getMetaMachine() instanceof WorkableElectricMultiblockMachine machine)
                    || !machine.isFormed()) {
                return;
            }
            ResourceLocation id = machine.getDefinition().getId();
            if (id == null || !ENHANCED_NAMESPACE.equals(id.getNamespace())) {
                return;
            }
            if (!(machine instanceof ParallelMachine parallelMachine)) {
                return;
            }
            int parallel = parallelMachine.getMaxParallel();
            if (parallel > 1) {
                data.putInt(PARALLEL_KEY, parallel);
            } else {
                // GUI 在 ≤1 时不画并行行；删掉仓写进来的旧值，保持两边一致。
                data.remove(PARALLEL_KEY);
            }
        } catch (RuntimeException | LinkageError ignored) {
            // Jade 是显示层：任何意外都不能影响方块信息本身。
        }
    }
}
