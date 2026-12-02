package com.gtlmodular.common.machine.coolingtower;

import com.gregtechceu.gtceu.api.capability.recipe.EURecipeCapability;
import com.gregtechceu.gtceu.api.machine.IMachineBlockEntity;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.machine.feature.IMachineModifyDrops;
import com.gregtechceu.gtceu.api.machine.feature.IOverclockMachine;
import com.gregtechceu.gtceu.api.machine.multiblock.WorkableElectricMultiblockMachine;
import com.gregtechceu.gtceu.api.machine.multiblock.WorkableMultiblockMachine;
import com.gregtechceu.gtceu.api.machine.trait.RecipeLogic;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.RecipeHelper;
import com.gregtechceu.gtceu.api.recipe.content.Content;
import com.gregtechceu.gtceu.utils.GTUtil;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

import com.gtladd.gtladditions.common.items.GTLAddItems;
import com.gtlmodular.common.machine.engine.IThreadedRecipeMachine;
import com.gtlmodular.common.machine.engine.ThreadedRecipeLogic;
import com.gtlmodular.common.machine.fuel.OverclockProfiles;
import com.lowdragmc.lowdraglib.syncdata.annotation.DescSynced;
import com.lowdragmc.lowdraglib.syncdata.annotation.Persisted;
import com.lowdragmc.lowdraglib.syncdata.field.ManagedFieldHolder;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;

public class CoolingTowerCondensationCenterMachine extends WorkableElectricMultiblockMachine
    implements IThreadedRecipeMachine, IMachineModifyDrops {

    public static final int BASE_THREADS = 1;

    public static final int HEAT_CAPACITOR_STACK_SIZE = 64;

    public static final double HEAT_CAPACITOR_EU_MULTIPLIER = 0.09;

    private static final int FREE_RECIPE_OVERCLOCK_DIVISOR = 4;

    private static final int FREE_RECIPE_MAX_OVERCLOCKS = 12;

    /** 已嵌入相对论级热容（持久化 + 同步）。 */
    @Persisted
    @DescSynced
    private boolean relativisticHeatCapacitorInstalled;

    public static final ManagedFieldHolder MANAGED_FIELD_HOLDER = new ManagedFieldHolder(
        CoolingTowerCondensationCenterMachine.class,
        WorkableMultiblockMachine.MANAGED_FIELD_HOLDER
    );

    public CoolingTowerCondensationCenterMachine(
        @NotNull IMachineBlockEntity holder,
        Object... args
    ) {
        super(holder, args);
    }

    @Override
    @NotNull
    public ManagedFieldHolder getFieldHolder() {
        return MANAGED_FIELD_HOLDER;
    }

    @Override
    @NotNull
    protected RecipeLogic createRecipeLogic(Object... args) {
        return new ThreadedRecipeLogic(this);
    }

    @Override
    public boolean engineRequiresThreadHatch() {
        return true;
    }

    @Override
    public RecipeLogic createEngineFallbackLogic() {
        return new VanillaFallbackLogic(this);
    }

    @Override
    public int baseThreads() {
        return BASE_THREADS;
    }

    @Override
    public int parallelMultiplier() {
        return 1;
    }

    @Override
    public boolean usesParallelHatch() {
        return true;
    }

    public static GTRecipe applyTimeOverclockForFreeRecipes(
        @NotNull GTRecipe recipe, @NotNull MetaMachine machine
    ) {
        if (RecipeHelper.getInputEUt(recipe) > 0 || RecipeHelper.getOutputEUt(recipe) > 0) {
            return recipe;
        }
        if (recipe.duration <= 1) {
            return recipe;
        }
        long maxVoltage = machine instanceof IOverclockMachine overclockMachine ?
            overclockMachine.getOverclockVoltage() : 0L;
        if (maxVoltage <= 0L) {
            return recipe;
        }
        int maxTier = GTUtil.getTierByVoltage(maxVoltage);
        int overclocks = Math.min(FREE_RECIPE_MAX_OVERCLOCKS, Math.max(0, maxTier - 1));
        if (overclocks <= 0) {
            return recipe;
        }
        int duration = recipe.duration;
        for (int i = 0; i < overclocks && duration > 1; i++) {
            duration = Math.max(1, duration / FREE_RECIPE_OVERCLOCK_DIVISOR);
        }
        if (duration >= recipe.duration) {
            return recipe;
        }
        GTRecipe copy = recipe.copy();
        copy.duration = duration;
        return copy;
    }

    public static GTRecipe applyHeatCapacitorEu(@NotNull GTRecipe recipe) {
        List<Content> euContents = recipe.tickInputs.get(EURecipeCapability.CAP);
        if (euContents == null || euContents.isEmpty()) {
            return recipe;
        }
        GTRecipe copy = recipe.copy();
        List<Content> scaled = new ArrayList<>(euContents.size());
        for (Content content : euContents) {
            long amount = content.content instanceof Number number ? number.longValue() : 0L;
            long reduced = Math.max(1L, (long) (amount * HEAT_CAPACITOR_EU_MULTIPLIER));
            scaled.add(
                new Content(
                    reduced,
                    content.chance,
                    content.maxChance,
                    content.tierChanceBoost,
                    content.slotName,
                    content.uiName
                )
            );
        }
        copy.tickInputs.put(EURecipeCapability.CAP, scaled);
        return copy;
    }

    @Override
    public void addDisplayText(@NotNull List<Component> textList) {
        super.addDisplayText(textList);
        if (!isFormed()) {
            return;
        }
        textList.add(
            Component.translatable("gtlmodular.multiblock.parallel", effectiveThreads())
                .withStyle(ChatFormatting.GRAY)
        );
        textList.add(
            Component.translatable(
                "gtlmodular.cooling_tower_condensation_center.heat_capacitor",
                Component.literal(hasRelativisticHeatCapacitor() ? "\u2713" : "x")
                    .withStyle(
                        hasRelativisticHeatCapacitor() ? ChatFormatting.GREEN : ChatFormatting.RED
                    )
            )
        );
        // 当前超频口径（装了超频仓就显示它的 S/E，否则显示默认）
        OverclockProfiles.addOverclockDisplayLine(this, textList);
        if (getRecipeLogic() instanceof ThreadedRecipeLogic logic) {
            String detail = logic.diagnosticDetail();
            if (detail != null && !detail.isEmpty() && !detail.contains("还没试")) {
                textList.add(Component.literal("§7诊断：§f" + detail));
            }
        }
    }

    @Override
    public InteractionResult onUse(
        @NotNull BlockState state,
        @NotNull Level world,
        @NotNull BlockPos pos,
        @NotNull Player player,
        @NotNull InteractionHand hand,
        @NotNull BlockHitResult hit
    ) {
        ItemStack stack = player.getItemInHand(hand);
        if (stack.is(GTLAddItems.INSTANCE.getRELATIVISTIC_HEAT_CAPACITOR().get())) {
            if (world.isClientSide) {
                return InteractionResult.SUCCESS;
            }
            if (!(player instanceof ServerPlayer serverPlayer)) {
                return InteractionResult.SUCCESS;
            }
            if (this.relativisticHeatCapacitorInstalled) {
                serverPlayer.displayClientMessage(
                    Component.translatable(
                        "gtlmodular.cooling_tower_condensation_center.heat_capacitor_already_installed"
                    ),
                    false
                );
            } else if (stack.getCount() < HEAT_CAPACITOR_STACK_SIZE) {
                serverPlayer.displayClientMessage(
                    Component.translatable(
                        "gtlmodular.cooling_tower_condensation_center.heat_capacitor_need_stack"
                    ),
                    false
                );
            } else {
                if (!player.isCreative()) {
                    stack.shrink(HEAT_CAPACITOR_STACK_SIZE);
                }
                this.relativisticHeatCapacitorInstalled = true;
                serverPlayer.displayClientMessage(
                    Component.translatable(
                        "gtlmodular.cooling_tower_condensation_center.heat_capacitor_installed"
                    ),
                    false
                );
            }
            return InteractionResult.SUCCESS;
        }
        return super.onUse(state, world, pos, player, hand, hit);
    }

    @Override
    public void onDrops(@NotNull List<ItemStack> list) {
        if (this.relativisticHeatCapacitorInstalled) {
            list.add(
                new ItemStack(
                    GTLAddItems.INSTANCE.getRELATIVISTIC_HEAT_CAPACITOR().get(),
                    HEAT_CAPACITOR_STACK_SIZE
                )
            );
        }
    }

    public final boolean hasRelativisticHeatCapacitor() {
        return this.relativisticHeatCapacitorInstalled;
    }

    private static final class VanillaFallbackLogic extends RecipeLogic {

        VanillaFallbackLogic(@NotNull CoolingTowerCondensationCenterMachine machine) {
            super(machine);
        }

        @Override
        public void updateTickSubscription() {
            // 由跨配方线程引擎统一驱动，这里必须是空实现。
        }
    }
}
