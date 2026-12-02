package com.gtlmodular.common.event;

import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import com.gtlmodular.GTLModular;
import com.gtlmodular.common.machine.MoltenStripperModuleMachine;

@Mod.EventBusSubscriber(modid = GTLModular.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class StripperEmbedEventHandler {

    private StripperEmbedEventHandler() {}

    @SubscribeEvent
    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        ItemStack stack = event.getItemStack();
        if (!MoltenStripperModuleMachine.isEmbeddable(stack)) {
            return;
        }
        Level level = event.getLevel();
        MoltenStripperModuleMachine stripper = MoltenStripperModuleMachine.findStripperFor(level, event.getPos());
        if (stripper == null) {
            return;
        }
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        if (!level.isClientSide) {
            stripper.embedFromHeld(event.getEntity(), stack);
        }
    }
}
