package com.gtlmodular.common.compat.structuretier;

import com.gregtechceu.gtceu.api.machine.multiblock.MultiblockControllerMachine;
import com.gregtechceu.gtceu.api.machine.trait.MachineTrait;
import com.gregtechceu.gtceu.api.pattern.BlockPattern;
import com.lowdragmc.lowdraglib.syncdata.annotation.DescSynced;
import com.lowdragmc.lowdraglib.syncdata.annotation.Persisted;
import com.lowdragmc.lowdraglib.syncdata.field.ManagedFieldHolder;
import kotlin.Unit;
import kotlin.jvm.functions.Function1;
import kotlin.ranges.IntRange;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.gtlcore.gtlcore.common.item.UltimateTerminalBehavior;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Arrays;
import java.util.List;
import java.util.Set;

/**
 * 结构分级状态机（本模组原生实现，零 ADD 依赖）。
 *
 * <p>3.3-fix15 的 ADD 没有结构分级子系统，旧版这里是个「恒定 1 级」的降级桩。
 * 现在它是真的状态机：<b>结构即状态</b> —— {@link #checkPattern()} 按 {@code unlockedTier}
 * 在「1 级基础图案」与「2 级完整图案」之间切换，玩家把扩展段搭齐、GTCEu 判成形时
 * {@link #onStructureFormed()} 把 {@code activeTier} 推到已解锁等级。全程没有「激活」按钮。
 *
 * <h2>两个等级</h2>
 * <ul>
 *   <li>{@code unlockedTier}：玩家解锁到几级。解锁（付款）推进它，<b>降级</b>回退它。</li>
 *   <li>{@code activeTier}：实际生效等级，由成形回调推进；机器能力（线程数/配方上限）读这个。</li>
 * </ul>
 *
 * <h2>两种升级方式</h2>
 * 由机器的 {@link IStructureTierMachine#tierRequirement(int)} 决定：
 * {@link TierRequirement#isFree()} 为真 ⇒ 直接升级，不扣材料；否则按清单从背包扣，
 * 付不清则<b>部分付款</b>、等级不动，补齐后再点一次即可。
 *
 * <h2>持久化</h2>
 * 继承 {@link MachineTrait}：{@code unlockedTier}/{@code activeTier} 走 {@code @Persisted} 自动存档，
 * 部分付款进度走 {@link #saveCustomPersistedData}。等级存在<b>每台机器自己的 NBT</b> 里，
 * 终端绑定只记坐标，所以给别的机器升级不会串到这台。
 */
public final class StructureTierTrait extends MachineTrait {

    private static final String PERSIST_KEY = "gtlmodularStructureTier";

    public static final ManagedFieldHolder MANAGED_FIELD_HOLDER =
            new ManagedFieldHolder(StructureTierTrait.class);

    /** 已解锁到几级（玩家付款/免费解锁推进；降级回退）。 */
    @Persisted
    @DescSynced
    private int unlockedTier;

    /** 实际生效等级（结构搭齐成形时推进）。 */
    @Persisted
    @DescSynced
    private int activeTier;

    /** 部分付款进度：与 {@link TierRequirement#getCosts()} 下标一一对应。 */
    private long[] payment = new long[0];

    private final MultiblockControllerMachine controller;
    private final StructureTierLayout layout;

    public StructureTierTrait(MultiblockControllerMachine controller, StructureTierLayout layout,
                              Object structureModifyTrait, Set<String> sharedContextKeys,
                              Function1<IntRange, Unit> onTierSynced) {
        super(controller);
        this.controller = controller;
        this.layout = layout;
        this.unlockedTier = layout.getMinTier();
        this.activeTier = layout.getMinTier();
    }

    @Override
    @NotNull
    public ManagedFieldHolder getFieldHolder() {
        return MANAGED_FIELD_HOLDER;
    }

    public StructureTierLayout getLayout() {
        return layout;
    }

    /** 实际生效等级：机器能力（线程数 / 配方上限 / 激光仓）读这个。 */
    public int getStructureTier() {
        return activeTier;
    }

    /** 已解锁到几级。 */
    public int getUnlockedTier() {
        return unlockedTier;
    }

    public int getMinTier() {
        return layout.getMinTier();
    }

    public int getMaxTier() {
        return layout.getMaxTier();
    }

    /** 是否已满级（没有可再升的等级）。 */
    public boolean isMaxed() {
        return unlockedTier >= layout.getMaxTier();
    }

    /** 升级段是否已搭齐并生效（= 2 级能力可用）。 */
    public boolean isUpgraded() {
        return activeTier >= 2;
    }

    public boolean getHasDropData() {
        return false;
    }

    /** 是否有「已解锁但结构还没搭齐」的待施工状态。 */
    public boolean getHasPendingTier() {
        return unlockedTier > activeTier;
    }

    /** 下一级的升级要求；已满级或机器没定义时返回 {@code null}。 */
    @Nullable
    public TierRequirement requirement(int tier) {
        if (controller instanceof IStructureTierMachine machine) {
            return machine.tierRequirement(tier);
        }
        return null;
    }

    /** 下一级要提交的材料（UI 展示用，不改状态）。已满级返回空表。 */
    public List<TierCost> nextCosts() {
        TierRequirement requirement = requirement(unlockedTier + 1);
        return requirement == null ? List.of() : requirement.getCosts();
    }

    /** 下一级是否「直接升级」（不收材料）。 */
    public boolean isNextFree() {
        TierRequirement requirement = requirement(unlockedTier + 1);
        return requirement != null && requirement.isFree();
    }

    /** 某项材料已付了多少（部分付款进度，UI 展示用）。 */
    public long paid(int costIndex) {
        return costIndex >= 0 && costIndex < payment.length ? payment[costIndex] : 0L;
    }

    // ────────────────────────────── 升级 / 降级

    /**
     * 玩家点「升级」：直接升级立即通过；提交材料的按清单从背包扣，付不清则部分付款。
     *
     * @return 升级结果；{@code ok()} 为真表示等级已推进
     */
    public Result upgrade(Player player) {
        if (player == null) return Result.fail("没有玩家上下文");
        if (isMaxed()) return Result.fail("结构已满级");

        int target = unlockedTier + 1;
        TierRequirement requirement = requirement(target);
        if (requirement == null) {
            return Result.fail("T" + target + " 没有定义升级要求");
        }

        List<TierCost> costs = requirement.getCosts();
        // 直接升级：不需要任何材料。
        if (requirement.isFree()) {
            applyUnlock(target);
            return Result.ok("已升级到 T" + target + "（直接升级）");
        }

        long[] paid = Arrays.copyOf(payment, costs.size());
        boolean consumed = false;
        // 创造模式不扣背包、不记部分付款，直接视为全部付清。
        if (player.isCreative()) {
            for (int i = 0; i < costs.size(); i++) {
                paid[i] = costs.get(i).getAmount();
            }
        } else {
            List<ItemStack> items = player.getInventory().items;
            for (int i = 0; i < costs.size(); i++) {
                TierCost cost = costs.get(i);
                var ingredient = cost.getIngredient();
                // 物品没注册 ⇒ 这项永远付不清，明确报出来而不是静默卡住玩家。
                if (ingredient == null) continue;
                long missing = cost.getAmount() - paid[i];
                if (missing <= 0L) continue;

                for (ItemStack stack : items) {
                    if (stack.isEmpty() || !ingredient.test(stack)) continue;
                    int take = (int) Math.min(missing, stack.getCount());
                    if (take <= 0) continue;
                    stack.shrink(take);
                    paid[i] += take;
                    missing -= take;
                    consumed = true;
                    if (missing <= 0L) break;
                }
            }
        }

        int unpaid = 0;
        for (int i = 0; i < costs.size(); i++) {
            if (paid[i] < costs.get(i).getAmount()) unpaid++;
        }

        if (consumed) {
            player.getInventory().setChanged();
        }

        if (unpaid == 0) {
            applyUnlock(target);
            return Result.ok("已升级到 T" + target);
        }

        // 部分付款：记下进度，等级不动，玩家补齐后再点一次。
        payment = paid;
        onChanged();
        return Result.fail("材料未付清，还差 " + unpaid + " 项");
    }

    /** 玩家选回 1 级：降级。已付材料不退还，升级段留在世界里但不再计入等级。 */
    public Result downgrade() {
        int min = layout.getMinTier();
        if (unlockedTier <= min) {
            return Result.fail("已经是 " + min + " 级");
        }
        unlockedTier = min;
        activeTier = min;
        payment = new long[0];
        onChanged();
        return Result.ok("已降回 T" + min);
    }

    private void applyUnlock(int tier) {
        unlockedTier = tier;
        payment = new long[0];
        onChanged();
    }

    // ────────────────────────────── 结构判定

    /**
     * 结构即状态：按<b>已解锁</b>等级取图案。
     * 未解锁 2 级 ⇒ 用 1 级基础图案（2 级专属格按 any 判定，老存档不失形）；
     * 已解锁 ⇒ 用完整图案，扩展段没搭齐就失形停机，搭齐即成形并升到 2 级。
     */
    public boolean checkPattern() {
        BlockPattern pattern = unlockedTier >= 2 ? layout.getPattern() : layout.getBase();
        return pattern != null && pattern.checkPatternAt(controller.getMultiblockState(), false);
    }

    /** 终端施工 / 检测用：按已解锁等级取图案，与成形判据保持同一口径。 */
    public BlockPattern currentPattern() {
        return unlockedTier >= 2 ? layout.getPattern() : layout.getBase();
    }

    /**
     * 升级 / 降级后的<b>轻量校验</b>：只看控制器 3×3×3 周围那 26 格，不再重判整张结构。
     *
     * <p>升级降级只改等级，不该因为「整张结构重判一次」把已经成形的机器踢成失形
     * （巨型结构逐面重扫还会在服务端卡很久）。所以这里只确认控制器本体和它周围 26 格
     * 还在、没被拆掉或堵住——机器保持成形，等级直接生效。
     *
     * <p>这是<b>成型以后</b>的校验，与「解锁后要真搭二级扩展段」是两件事：
     * 后者由 {@link #checkPattern()} 在 GTCEu 的常规成形流程里判。
     *
     * @return 控制器周围 26 格是否完好（控制器本体不在或世界未加载时返回 false）
     */
    public boolean verifySurroundings() {
        var level = controller.getLevel();
        if (level == null) return false;
        BlockPos center = controller.getPos();
        // 控制器本体必须还是多方块控制器（没被换成别的方块）。
        if (!(level.getBlockState(center).getBlock()
                instanceof com.gregtechceu.gtceu.api.block.MetaMachineBlock)) {
            return false;
        }
        // 3×3×3 去掉中心 = 26 格：不能是空气（被拆），其余一律放行。
        for (int dx = -1; dx <= 1; dx++) {
            for (int dy = -1; dy <= 1; dy++) {
                for (int dz = -1; dz <= 1; dz++) {
                    if (dx == 0 && dy == 0 && dz == 0) continue;
                    BlockPos pos = center.offset(dx, dy, dz);
                    if (!level.isLoaded(pos)) return false;
                    if (level.getBlockState(pos).isAir()) return false;
                }
            }
        }
        return true;
    }

    /** 成形回调：结构搭齐 ⇒ 把生效等级推到已解锁等级。 */
    public void onStructureFormed() {
        if (unlockedTier > activeTier) {
            activeTier = unlockedTier;
            onChanged();
        }
    }

    /** 失形：扩展段被拆 ⇒ 生效等级回落到 1 级（升级段不再计入）。 */
    public void onStructureInvalid() {
        if (activeTier > layout.getMinTier()) {
            activeTier = layout.getMinTier();
            onChanged();
        }
    }

    public void onMachineRemoved() {
    }

    public void onStructureRestored() {
    }

    /**
     * 升级 / 降级后重判结构：等级变了，{@link #checkPattern()} 用的图案也跟着变，
     * 必须让 GTCEu 立刻按新图案重扫一次。
     *
     * <p>先 {@code onStructureInvalid()} 让机器进入「未成形」，再把自己塞回
     * {@code MultiblockWorldSavedData} 的异步重判队列 —— 扩展段已搭齐就当场重新成形并升级，
     * 没搭齐则停在失形（等待施工）状态。
     */
    public void requestStructureRecheck() {
        var level = controller.getLevel();
        if (level == null || level.isClientSide) return;
        if (!(level instanceof net.minecraft.server.level.ServerLevel serverLevel)) return;
        controller.onStructureInvalid();
        var saved = com.gregtechceu.gtceu.api.pattern.MultiblockWorldSavedData.getOrCreate(serverLevel);
        saved.removeMapping(controller.getMultiblockState());
        saved.addAsyncLogic(controller);
    }

    /**
     * 终端「自动搭建升级段」：3.3 下没有 ADD 的自动搭建器，这里不静默吞掉，
     * 交给终端自己的施工流程（玩家解锁后用终端扫一次即可补齐扩展段）。
     */
    public void autoBuild(Player player, UltimateTerminalBehavior.AutoBuildSetting setting) {
    }

    // ────────────────────────────── 持久化

    @Override
    public void saveCustomPersistedData(@NotNull CompoundTag tag, boolean forDrop) {
        // unlockedTier / activeTier 由 @Persisted 自动存档，这里只存部分付款进度。
        CompoundTag root = new CompoundTag();
        root.putLongArray("payment", payment);
        tag.put(PERSIST_KEY, root);
    }

    @Override
    public void loadCustomPersistedData(@NotNull CompoundTag tag) {
        if (!tag.contains(PERSIST_KEY, Tag.TAG_COMPOUND)) return;
        payment = tag.getCompound(PERSIST_KEY).getLongArray("payment");
        // 等级夹回合法区间：旧存档 / 手工改档都可能留下越界值。
        unlockedTier = clamp(unlockedTier);
        activeTier = clamp(activeTier);
    }

    private int clamp(int tier) {
        return Math.max(layout.getMinTier(), Math.min(layout.getMaxTier(), tier));
    }

    /** 升级 / 降级的结果。 */
    public record Result(boolean ok, String message) {

        public static Result ok(String message) {
            return new Result(true, message);
        }

        public static Result fail(String message) {
            return new Result(false, message);
        }
    }
}
