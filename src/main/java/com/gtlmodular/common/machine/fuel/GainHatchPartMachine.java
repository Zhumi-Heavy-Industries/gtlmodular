package com.gtlmodular.common.machine.fuel;

import com.gregtechceu.gtceu.api.machine.IMachineBlockEntity;
import com.gregtechceu.gtceu.api.machine.feature.IInteractedMachine;
import com.gregtechceu.gtceu.api.machine.feature.IMachineLife;
import com.gregtechceu.gtceu.api.machine.multiblock.part.TieredPartMachine;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

import java.util.List;

public abstract class GainHatchPartMachine extends TieredPartMachine implements IInteractedMachine, IMachineLife {

    private AdaptiveLink adaptiveLink;

    protected GainHatchPartMachine(IMachineBlockEntity holder, int tier) {
        super(holder, tier);
    }

    public final void attachAdaptiveLink(AdaptiveLink link) {
        this.adaptiveLink = link;
    }

    public final boolean isGainActive() {
        return adaptiveLink == null || adaptiveLink.tier() >= 0;
    }

    @Override
    public int getTier() {
        if (adaptiveLink == null) {
            return super.getTier();
        }
        int adaptiveTier = adaptiveLink.tier();
        return adaptiveTier >= 0 ? adaptiveTier : getDefinition().getTier();
    }

    protected final int settingTier() {
        return super.getTier();
    }

    protected final boolean appendInactiveStatus(List<Component> text) {
        if (isGainActive()) {
            return false;
        }
        text.add(Component.translatable("gtlmodular.adaptive_hatch.inactive"));
        return true;
    }

    @Override
    public void onMachinePlaced(LivingEntity placer, ItemStack stack) {
        if (adaptiveLink != null && placer instanceof Player player && !isRemote()) {
            adaptiveLink.bindFromPlayer(player);
        }
    }

    @Override
    public InteractionResult onUse(
        BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit
    ) {
        ItemStack stack = player.getItemInHand(hand);
        if (adaptiveLink == null || !adaptiveLink.isBindingStick(stack)) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide) {
            adaptiveLink.bind(player, stack);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public boolean onLeftClick(Player player, Level level, InteractionHand hand, BlockPos pos, Direction direction) {
        if (adaptiveLink == null || !adaptiveLink.isBindingStick(player.getItemInHand(hand))) {
            return false;
        }
        if (!level.isClientSide) {
            adaptiveLink.clear(player);
        }
        return true;
    }

    public interface AdaptiveLink {

        int tier();

        boolean isBindingStick(ItemStack stack);

        void bindFromPlayer(Player player);

        void bind(Player player, ItemStack stack);

        void clear(Player player);
    }
}
