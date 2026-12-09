package com.gtlmodular.common.machine.fuel;

import com.gregtechceu.gtceu.api.pattern.BlockPattern;
import com.gregtechceu.gtceu.api.pattern.TraceabilityPredicate;
import com.gregtechceu.gtceu.api.pattern.predicates.PredicateBlocks;
import com.gregtechceu.gtceu.api.pattern.predicates.SimplePredicate;
import com.gtlmodular.common.data.fuel.AccelerateHatches;
import com.gtlmodular.common.data.fuel.OverclockHatches;
import com.gtlmodular.common.data.thread.ThreadHatchMachines;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;

/**
 * 增益仓（加速仓 / 超频仓 / 线程仓）的结构收尾：<b>整机最多 1 台、非必需</b>。
 *
 * <h2>为什么每个仓都只需要一个 maxCount</h2>
 * <p>{@code FactoryBlockPattern#where(char, predicate)} 把谓词存进 {@code symbolMap}，
 * {@code build()} 再把<b>同一个</b> {@link TraceabilityPredicate} 实例填进所有该符号的格子。
 * 所以同一符号的所有格共享同一批 {@link SimplePredicate} 对象 ——
 * 而结构计数（{@code MultiblockState#getGlobalCount()}）又是以 {@link SimplePredicate}
 * 为键的 ⇒ <b>一个 SimplePredicate 的上限天然就是整结构的配额</b>，不需要逐格处理。
 *
 * <p>反过来说：把某个 {@link SimplePredicate} 的 maxCount 归零会连带影响所有共享它的格子，
 * 所以本类<b>按对象身份</b>去重（{@link Collections#newSetFromMap} + IdentityHashMap），
 * 不按格子处理。
 *
 * <h2>绝不能改动的东西（改了会弄崩别的模组）</h2>
 * <p>{@code gtladditions} 用 {@code PatternPredicateSelector.matches(predicate)} 在结构构建后
 * 按谓词内容做补丁：它把 common + limited 里每一项的 candidates 摊平成方块集合再比对。
 * 因此本类：
 * <ul>
 *   <li>不删除列表里的任何 {@link SimplePredicate}；</li>
 *   <li>不替换结构数组里的谓词对象；</li>
 *   <li>只改 minCount / maxCount 两个数值，追加用 limited.add 就地补。</li>
 * </ul>
 *
 * <h2>为什么必须在结构构建之后</h2>
 * <p>{@code setMinGlobalLimited} / {@code setExactLimit} 会把整个 limited 列表
 * （并把 common 全部搬进来）逐项覆盖成同一值 ⇒ 增益仓会被设成「最少 1 台」。
 * 只有谓词表定型之后才能可靠复位。
 */
public final class HatchQuotaRepair {

    private static final int ACCELERATE = 0;
    private static final int OVERCLOCK = 1;
    private static final int THREAD = 2;

    private static final String GTLMODULAR_NAMESPACE = "gtlmodular";
    private static final String GTLADDITIONS_NAMESPACE = "gtladditions";
    private static final String ENHANCEDCORE_NAMESPACE = "gtl_enhancedcore";

    /**
     * 当前正在构建的结构属于哪台机器（由 {@code MultiblockDefinitionExtendHatchMixin}
     * 在结构工厂调用期间压栈）。栈空 ⇒ 无法判定归属，线程仓一律不补。
     */
    private static final Deque<ResourceLocation> BUILDING = new ArrayDeque<>();

    private HatchQuotaRepair() {
    }

    /** 结构工厂调用开始：登记机器 id。 */
    public static void pushBuild(ResourceLocation id) {
        BUILDING.push(id);
    }

    /** 结构工厂调用结束：恢复上一层（嵌套构建也能正确退栈）。 */
    public static void popBuild() {
        if (!BUILDING.isEmpty()) {
            BUILDING.pop();
        }
    }

    /**
     * 线程仓只补给<b>真的会读线程仓</b>的机器：
     * <ul>
     *   <li>本模组（{@code gtlmodular}）—— 自己的跨配方引擎；</li>
     *   <li>GTLAdditions（{@code gtladditions}）—— ADD 3.3 的并发引擎；</li>
     *   <li>增强版核心自己的机器（{@code gtl_enhancedcore}，例如「大型熔炉」——
     *       它们的结构是内联构建的，不在 {@code GtlMegastructurePatterns} 的 manifest 名单里，
     *       但 {@code CompositeRecipesMachine} 同样按 {@code ThreadHatchSupport} 读线程仓）；</li>
     *   <li>增强版核心接管的其它命名空间机器（{@code GtlMegastructurePatterns#targets}）。</li>
     * </ul>
     * 其余机器补上去只是一个占位格位，玩家会以为放了有用 ⇒ 不补。
     */
    private static boolean threadHatchAllowed() {
        ResourceLocation id = BUILDING.peek();
        if (id == null) {
            return false;
        }
        String namespace = id.getNamespace();
        if (GTLMODULAR_NAMESPACE.equals(namespace)
                || GTLADDITIONS_NAMESPACE.equals(namespace)
                || ENHANCEDCORE_NAMESPACE.equals(namespace)) {
            return true;
        }
        return ExtendHatchPredicate.isExtendMachine(id);
    }

    private static boolean matchesKind(SimplePredicate simple, int kind) {
        return switch (kind) {
            case ACCELERATE -> isAccelerate(simple);
            case OVERCLOCK -> isOverclock(simple);
            case THREAD -> isThread(simple);
            default -> false;
        };
    }

    private static boolean isAccelerate(SimplePredicate simple) {
        // getBlockRange 是实时视图；getAllBlocks() 会在注册前被首次调用时永久缓存空表。
        return isSubsetOf(simple,
                Set.copyOf(AccelerateHatches.ACCELERATE_HATCH.getBlockRange(0, Integer.MAX_VALUE)));
    }

    private static boolean isOverclock(SimplePredicate simple) {
        return isSubsetOf(simple,
                Set.copyOf(OverclockHatches.OVERCLOCK_HATCH.getBlockRange(0, Integer.MAX_VALUE)));
    }

    private static boolean isThread(SimplePredicate simple) {
        return isSubsetOf(simple, ThreadHatchMachines.blocksLive());
    }

    private static boolean isGainHatch(SimplePredicate simple) {
        return isAccelerate(simple) || isOverclock(simple) || isThread(simple);
    }

    private static boolean isSubsetOf(SimplePredicate simple, Set<Block> allowed) {
        if (!(simple instanceof PredicateBlocks blocks) || blocks.blocks == null || blocks.blocks.length == 0) {
            return false;
        }
        if (allowed.isEmpty()) {
            return false;
        }
        for (Block block : blocks.blocks) {
            if (!allowed.contains(block)) {
                // 混了别的方块 ⇒ 不是纯仓储谓词，不能动它。
                return false;
            }
        }
        return true;
    }

    /** 这一格能不能作为仓的可放位（空气格、any 格与控制器格都不行）。 */
    private static boolean usableSlot(TraceabilityPredicate predicate) {
        return predicate != null && !predicate.isAir() && !predicate.isAny() && !predicate.isController;
    }

    /** 这一格是否含指定类型的仓。 */
    private static boolean containsKind(TraceabilityPredicate predicate, int kind) {
        if (predicate == null) {
            return false;
        }
        for (SimplePredicate simple : predicate.common) {
            if (matchesKind(simple, kind)) {
                return true;
            }
        }
        for (SimplePredicate simple : predicate.limited) {
            if (matchesKind(simple, kind)) {
                return true;
            }
        }
        return false;
    }

    /** 这一格是否含增益仓分支。 */
    private static boolean containsGainHatch(TraceabilityPredicate predicate) {
        if (predicate == null) {
            return false;
        }
        for (SimplePredicate simple : predicate.common) {
            if (isGainHatch(simple)) {
                return true;
            }
        }
        for (SimplePredicate simple : predicate.limited) {
            if (isGainHatch(simple)) {
                return true;
            }
        }
        return false;
    }

    /** 就地把一个仓的上限收成 1、下限放开（非必需）。 */
    private static void limitToOne(SimplePredicate simple) {
        simple.minCount = -1;
        simple.minLayerCount = -1;
        simple.maxCount = 1;
    }

    /** 就地放宽下限，不动上限。 */
    private static void relaxMinimum(SimplePredicate simple) {
        simple.minCount = -1;
        simple.minLayerCount = -1;
    }

    /**
     * 线程仓分支：<b>惰性</b>解析方块表。
     *
     * <p>不能在这里调用 {@code Predicates.abilities(THREAD_HATCH)} —— 那会在结构构建期
     * 就读取并缓存方块表；结构构建可能早于线程仓注册，缓存会永久为空，导致所有线程仓
     * 都放不进结构（ADD 机器模式页随之因 {@code total()==0} 被全局摘掉）。
     * 这里把匹配与预览都延迟到实际判定/绘制时，届时注册一定已完成。
     */
    private static TraceabilityPredicate threadHatchBranch() {
        return ThreadHatchMachines.lazyBranch();
    }

    /**
     * 就地追加一份增益仓分支（不新建/替换谓词对象）。
     *
     * <p>★ 0.3.651：按<b>对象身份</b>去重。结构里的一个符号位往往被多个坐标共享
     * （{@code FactoryBlockPattern#where(char, pred)} 存的是同一个
     * {@link TraceabilityPredicate} 对象），对每个坐标各补一次会把同一个
     * {@link SimplePredicate} 重复塞进 limited ⇒ 结构预览会把它当成多个独立候选组，
     * 在左侧面板里列出一整排「最多 1 个」的加速仓分组（用户实测 11 组）。
     */
    private static void attachGainHatch(TraceabilityPredicate predicate, TraceabilityPredicate branch) {
        for (SimplePredicate simple : branch.limited) {
            if (predicate.limited.contains(simple)) {
                continue;
            }
            limitToOne(simple);
            predicate.limited.add(simple);
        }
        for (SimplePredicate simple : branch.common) {
            if (predicate.limited.contains(simple)) {
                continue;
            }
            limitToOne(simple);
            predicate.limited.add(simple);
        }
    }

    /**
     * 给一个<b>已经完全定型</b>的结构补加速仓（所有多方块都适用）。
     *
     * <p>调用点在 {@code MultiblockDefinitionExtendHatchMixin} 的结构工厂最外层：
     * 此时增强版的 {@code replace} / {@code restrict} / {@code hollowing} 都已跑完，
     * 不会再有任何「原始规则未被改动」类校验。
     *
     * <p>与 {@link #normalizePattern} 的区别：
     * <ul>
     *   <li>这里<b>只补加速仓</b>，不碰超频仓 / 线程仓（后两者仍然只给会读它们的机器）；</li>
     *   <li>不依赖构建窗口，因此增强版自建结构的机器（大型熔炉等）也能补上；</li>
     *   <li>发电机跳过：发电多方块没有「配方耗时」可缩，补上去只会误导玩家。</li>
     * </ul>
     *
     * <p>只往 {@code limited} 里 add 新谓词（maxCount=1 / minCount=-1），
     * 不改任何既有谓词的数值 ⇒ 原结构的必需件判定完全不变。
     */
    public static void appendAccelerateToAll(BlockPattern pattern) {
        TraceabilityPredicate[][][] matches = blockMatches(pattern);
        if (matches == null) {
            return;
        }
        if (isGeneratorPattern(matches)) {
            return;
        }
        // ★ 0.3.651：本方法可能对**同一个结构**被多次调用（结构工厂是 supplier，
        //   getPattern() / 预览 / 重建都会重新执行）⇒ 必须幂等。
        //   旧实现直接扫 limited/common，第二次调用时自己刚补的分支也会命中
        //   「已有加速仓」的分支而返回，看似幂等；但预览会按对象计数，
        //   同一个谓词被多格共享时就会在预览里列出多排候选。
        java.util.Set<TraceabilityPredicate> visited =
                java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());
        TraceabilityPredicate slot = null;
        for (TraceabilityPredicate[][] aisle : matches) {
            for (TraceabilityPredicate[] row : aisle) {
                for (TraceabilityPredicate cell : row) {
                    if (cell == null || !visited.add(cell)) {
                        continue;
                    }
                    if (containsKind(cell, ACCELERATE) || gtlmodular$hasLazyAccelerate(cell)) {
                        // 结构作者写过，或上一次已经补过 ⇒ 不重复补。
                        return;
                    }
                    if (slot == null && usableSlot(cell) && !containsGainHatch(cell)
                            && !cell.limited.isEmpty()) {
                        slot = cell;
                    }
                }
            }
        }
        if (slot == null) {
            slot = firstHatchableCell(matches);
        }
        if (slot == null) {
            return;
        }
        attachGainHatch(slot, AccelerateHatchPredicate.branch());
    }

    /**
     * 这一格是否已经含本模组的<b>惰性</b>加速仓分支（{@code AccelerateHatchPredicate.lazyBranch()}）。
     *
     * <p>惰性分支的 {@link SimplePredicate} 不是 {@code PredicateBlocks}，
     * 所以 {@link #isAccelerate} 认不出来 —— 不补上这一道，重复调用本方法就会反复追加。
     * 判法：lambdas/candidates 的提供方是 {@code AccelerateHatchPredicate}。
     */
    private static boolean gtlmodular$hasLazyAccelerate(TraceabilityPredicate cell) {
        for (SimplePredicate simple : cell.limited) {
            if (simple == null || simple instanceof PredicateBlocks) {
                continue;
            }
            if (simple.candidates != null
                    && simple.candidates.getClass().getName().contains("AccelerateHatchPredicate")) {
                return true;
            }
        }
        for (SimplePredicate simple : cell.common) {
            if (simple == null || simple instanceof PredicateBlocks) {
                continue;
            }
            if (simple.candidates != null
                    && simple.candidates.getClass().getName().contains("AccelerateHatchPredicate")) {
                return true;
            }
        }
        return false;
    }

    /**
     * 结构里是否含发电机控制器。
     *
     * <p>按控制器格里的方块反查定义，避免误判：只有真正声明为 generator 的
     * （或配方类型带 EU 输出的）才跳过加速仓补位。
     */
    private static boolean isGeneratorPattern(TraceabilityPredicate[][][] matches) {
        for (TraceabilityPredicate[][] aisle : matches) {
            for (TraceabilityPredicate[] row : aisle) {
                for (TraceabilityPredicate cell : row) {
                    if (cell == null || !cell.isController) {
                        continue;
                    }
                    for (SimplePredicate simple : cell.common) {
                        if (simple instanceof PredicateBlocks blocks
                                && blocks.blocks != null && blocks.blocks.length == 1
                                && blocks.blocks[0] instanceof com.gregtechceu.gtceu.api.block.IMachineBlock machineBlock) {
                            return isGeneratorDefinition(machineBlock.getDefinition());
                        }
                    }
                }
            }
        }
        return false;
    }

    private static boolean isGeneratorDefinition(
            com.gregtechceu.gtceu.api.machine.MachineDefinition definition) {
        if (definition instanceof com.gregtechceu.gtceu.api.machine.MultiblockMachineDefinition multiblock
                && multiblock.isGenerator()) {
            return true;
        }
        var types = definition == null ? null : definition.getRecipeTypes();
        if (types == null) {
            return false;
        }
        for (var type : types) {
            if (type != null && type.getMaxOutputs(com.gregtechceu.gtceu.api.capability.recipe
                    .EURecipeCapability.CAP) > 0) {
                return true;
            }
        }
        return false;
    }

    /**
     * 对整个结构做收尾修正。
     *
     * @param pattern       刚构建好的结构，可为 {@code null}
     * @param addAccelerate 是否允许给没有加速仓位的结构补一个
     */
    public static void normalizePattern(BlockPattern pattern, boolean addAccelerate) {
        if (ExtendHatchPredicate.inExtendBuild()) {
            // 增强版核心接管的机器：一个字节都不能改。
            // GtlMegastructurePatterns.replace(...) 会校验 requiredParts 的原始规则
            // （common.size()==1 且 limited 为空），并在缓存里复用同一个 BlockPattern，
            // 改过之后再被它或任何后续校验读到就会抛异常崩服。
            return;
        }
        TraceabilityPredicate[][][] matches = blockMatches(pattern);
        if (matches == null) {
            return;
        }

        // 同一格的同种仓可能被声明多次（autoAbilities 会为每种能力各调一次
        // abilities(...)），会产生多个互相独立的 SimplePredicate；同格内只保留
        // 一个上限 1，其余归零即可。
        //
        // ★ 必须按「格」而不是按「整机」去重：结构作者会在不同段落（例如部件组装机
        //   的 BASE 位 'a' 与扩展段 'Q'）各声明一份可放位，整机去重会把另一段的
        //   maxCount 归零 —— 玩家在那一格装仓就判定失败，结构无法成形。
        boolean hasAccelerate = false;
        boolean hasOverclock = false;
        boolean hasThread = false;

        for (TraceabilityPredicate[][] aisle : matches) {
            for (TraceabilityPredicate[] row : aisle) {
                for (TraceabilityPredicate cell : row) {
                    if (cell == null) {
                        continue;
                    }
                    Set<SimplePredicate> seen = Collections.newSetFromMap(new IdentityHashMap<>());
                    List<SimplePredicate> accelerate = new ArrayList<>();
                    List<SimplePredicate> overclock = new ArrayList<>();
                    List<SimplePredicate> thread = new ArrayList<>();

                    for (SimplePredicate simple : cell.limited) {
                        if (!isGainHatch(simple) || !seen.add(simple)) {
                            continue;
                        }
                        if (isAccelerate(simple)) {
                            accelerate.add(simple);
                        } else if (isOverclock(simple)) {
                            overclock.add(simple);
                        } else {
                            thread.add(simple);
                        }
                    }
                    for (SimplePredicate simple : cell.common) {
                        if (!isGainHatch(simple) || !seen.add(simple)) {
                            continue;
                        }
                        // common 项不参与上限计数，只保证「不是必需件」。
                        relaxMinimum(simple);
                        if (isAccelerate(simple)) {
                            accelerate.add(simple);
                        } else if (isOverclock(simple)) {
                            overclock.add(simple);
                        } else {
                            thread.add(simple);
                        }
                    }

                    hasAccelerate |= keepOnlyOne(accelerate);
                    hasOverclock |= keepOnlyOne(overclock);
                    hasThread |= keepOnlyOne(thread);
                }
            }
        }

        // 兜底：结构作者一处都没写某种仓时，补一个位置（整机只补一格）。
        //
        // 口径：<b>能放其中一种，就要能放另一种</b>。
        // 实测：gtlcore 的 isa_mill 结构只声明了能量/物品/维护仓，
        // 两种增益仓都没有 —— 若只补加速仓，玩家就会发现「加速仓能放、超频仓不能放」。
        // 因此这里对三种仓分别判断、分别补。
        TraceabilityPredicate slot = firstWithKind(matches, OVERCLOCK);
        if (slot == null) {
            slot = firstWithKind(matches, ACCELERATE);
        }
        if (slot == null) {
            slot = firstWithKind(matches, THREAD);
        }
        if (slot == null) {
            slot = firstHatchableCell(matches);
        }

        // 线程仓只补给真的会读它的机器。补位格与加速/超频仓同口径：
        // 优先挑「结构作者已经留出的仓室位」（含能量/物品/流体/维护仓的那一格）。
        // ★ 0.3.643：撤掉 0.3.639 起「补位格必须没有 minCount」的限制 ——
        //   那条规则在真实结构上几乎无解：autoAbilities 的能源仓自带
        //   setMinGlobalLimited(1)，而工厂结构的 every cell 都会被 setMinGlobalLimited 覆盖，
        //   于是所有机器都找不到补位格 ⇒ 加速/超频/线程仓一台都放不进（用户实测现象）。
        //   这里只往 limited 里追加新的 SimplePredicate（maxCount=1、minCount=-1），
        //   不改任何已有谓词的数值 ⇒ 原结构的必需件判定完全不变；
        //   玩家把机壳换成仓导致缺件，是玩家自己的选择，GTCEu 原生结构也是这个行为。
        if (!hasThread && slot != null && threadHatchAllowed()) {
            attachGainHatch(slot, threadHatchBranch());
        }

        // ★ 0.3.644：加速仓不再在这里补 —— 统一由
        //   {@code MultiblockDefinitionExtendHatchMixin} 的结构工厂最外层调用
        //   {@link #appendAccelerateToAll(BlockPattern)} 补。
        //   否则普通机器会在两处各补一次（虽然幂等，但渲染/预览会看到两份定义）。
        //   超频仓仍按旧口径：只补给会读它的机器，且不在窗口内动结构。
        if (slot == null || !addAccelerate) {
            return;
        }
        if (!hasOverclock) {
            attachGainHatch(slot, com.gtlmodular.common.data.fuel.OverclockHatches.branch());
        }
    }

    /** 找第一个含指定仓的可放格。 */
    private static TraceabilityPredicate firstWithKind(TraceabilityPredicate[][][] matches, int kind) {
        for (TraceabilityPredicate[][] aisle : matches) {
            for (TraceabilityPredicate[] row : aisle) {
                for (TraceabilityPredicate cell : row) {
                    if (usableSlot(cell) && containsKind(cell, kind)) {
                        return cell;
                    }
                }
            }
        }
        return null;
    }

    /**
     * 找第一个**确实带舱位谓词**（common/limited 里除机壳还有别的方块）的可放格。
     *
     * <p>这才是「结构作者留出的仓室位」：机壳 {@code or} 了能量/物品/流体/维护仓。
     * 只挑纯机壳格（大小写不同的 casing）会让玩家只能在机壳面装仓，很多结构上根本够不到，
     * 而且纯机壳格往往带 {@code setMinGlobalLimited} 覆盖后的 minCount。
     */
    private static TraceabilityPredicate firstHatchableCell(TraceabilityPredicate[][][] matches) {
        TraceabilityPredicate fallback = null;
        for (TraceabilityPredicate[][] aisle : matches) {
            for (TraceabilityPredicate[] row : aisle) {
                for (TraceabilityPredicate cell : row) {
                    if (!usableSlot(cell) || containsGainHatch(cell)) {
                        continue;
                    }
                    if (cell.limited.isEmpty()) {
                        // 纯机壳格（只含 blocks 的 common 项）：最后备选。
                        if (fallback == null) {
                            fallback = cell;
                        }
                        continue;
                    }
                    // limited 非空 ⇒ 这一格本来就在放仓（能量/物品/流体/维护/并行）。
                    return cell;
                }
            }
        }
        return fallback;
    }

    /**
     * 一组同类仓谓词里，只让第一个可放、可预览，其余全部关掉。
     *
     * <p><b>必须同时把 previewCount 归零</b>：结构预览是按
     * {@code cacheGlobal.get(predicate) < previewCount} 逐<b>对象</b>计数的。
     * 只把 maxCount 设成 0 而 previewCount 仍是 1 时，那个对象依然会在预览里占一格
     * ⇒ 玩家看到「一堆加速仓」。这是预览重复的真正来源。
     *
     * <p>归零而不是删除：{@code gtladditions} 的补丁按列表内容匹配，删掉会让它匹配不上。
     *
     * @return 这组是否非空
     */
    private static boolean keepOnlyOne(List<SimplePredicate> sameKind) {
        boolean first = true;
        for (SimplePredicate simple : sameKind) {
            relaxMinimum(simple);
            if (first) {
                simple.maxCount = 1;
                // 保留可放的那一个在预览里显示；兜底补的分支由调用方决定是否展示。
                if (simple.previewCount < 0) {
                    simple.previewCount = 1;
                }
                first = false;
            } else {
                simple.maxCount = 0;
                simple.previewCount = 0;
            }
        }
        return !sameKind.isEmpty();
    }

    private static TraceabilityPredicate[][][] blockMatches(BlockPattern pattern) {
        if (pattern == null) {
            return null;
        }
        try {
            var field = BlockPattern.class.getDeclaredField("blockMatches");
            field.setAccessible(true);
            Object raw = field.get(pattern);
            return raw instanceof TraceabilityPredicate[][][] matches ? matches : null;
        } catch (ReflectiveOperationException | RuntimeException failed) {
            return null;
        }
    }
}
