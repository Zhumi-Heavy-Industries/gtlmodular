package com.gtlmodular.common.event;

import com.gregtechceu.gtceu.api.blockentity.MetaMachineBlockEntity;
import com.gregtechceu.gtceu.api.machine.MetaMachine;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.DyeItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

import com.gtlmodular.GTLModular;
import com.gtlmodular.common.machine.nanochip.NanochipColor;
import com.gtlmodular.common.machine.nanochip.NanochipPipeMachine;
import com.gtlmodular.common.machine.nanochip.NanochipPortPartMachine;
import com.gtlmodular.common.machine.nanochip.NanochipVacuumHatchMachine;

@Mod.EventBusSubscriber(modid = GTLModular.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class NanochipSprayCanHandler {

    private NanochipSprayCanHandler() {}

    private static final String GTCEU_NS = "gtceu";
    private static final String DYE_SUFFIX = "_dye_spray_can";
    private static final String SOLVENT_CAN = "solvent_spray_can";

    @SubscribeEvent
    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        Level level = event.getLevel();
        if (level.isClientSide) {
            return;
        }
        ItemStack stack = event.getItemStack();
        boolean vanillaDye = stack.getItem() instanceof DyeItem;
        NanochipColor picked = null;
        boolean solvent = false;
        if (vanillaDye) {
            picked = NanochipColor.of(((DyeItem) stack.getItem()).getDyeColor());
            if (picked == null) {
                return;
            }
        } else {
            ResourceLocation id = ForgeRegistries.ITEMS.getKey(stack.getItem());
            if (id == null || !GTCEU_NS.equals(id.getNamespace())) {
                return;
            }
            String path = id.getPath();
            solvent = SOLVENT_CAN.equals(path);
            if (path.endsWith(DYE_SUFFIX)) {
                picked = byDyeName(path.substring(0, path.length() - DYE_SUFFIX.length()));
                if (picked == null) {
                    return;
                }
            } else if (!solvent) {
                return;
            }
        }
        if (!(level.getBlockEntity(event.getPos()) instanceof MetaMachineBlockEntity be)) {
            return;
        }
        MetaMachine machine = be.getMetaMachine();
        final NanochipColor chosen = picked;
        NanochipColor target = solvent ? null : chosen;
        String what;
        if (machine instanceof NanochipPortPartMachine port) {
            port.setColor(target);
            what = "总成";
        } else if (machine instanceof NanochipVacuumHatchMachine hatch) {
            hatch.setColor(target);
            what = "端口";
        } else if (machine instanceof NanochipPipeMachine pipe) {
            pipe.setColor(target, true);
            what = "管道";
        } else {
            return;
        }
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);

        Player player = event.getEntity();
        if (player != null) {
            player.displayClientMessage(
                Component.literal("[NAC " + what + "] 颜色 → ")
                    .append(
                        solvent ? Component.literal(NanochipColor.UNPAINTED_NAME_ZH)
                            .withStyle(style -> style.withColor(0xFFFFFF)) :
                            Component.literal(chosen.nameZh())
                                .withStyle(
                                    style -> style.withColor(
                                        chosen.textColor()
                                    )
                                )
                    ),
                true
            );
        }
    }

    private static NanochipColor byDyeName(String dyeName) {
        for (DyeColor dye : DyeColor.values()) {
            if (dye.getName().equals(dyeName)) {
                return NanochipColor.of(dye);
            }
        }
        return null;
    }
}
