package com.gtlmodular.common.compat.adaptive;

import com.gregtechceu.gtceu.api.gui.GuiTextures;
import com.gregtechceu.gtceu.api.gui.fancy.IFancyConfigurator;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.machine.trait.MachineTrait;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;

import com.lowdragmc.lowdraglib.gui.texture.IGuiTexture;
import com.lowdragmc.lowdraglib.gui.widget.LabelWidget;
import com.lowdragmc.lowdraglib.gui.widget.SlotWidget;
import com.lowdragmc.lowdraglib.gui.widget.Widget;
import com.lowdragmc.lowdraglib.gui.widget.WidgetGroup;
import com.lowdragmc.lowdraglib.misc.ItemStackTransfer;
import com.lowdragmc.lowdraglib.syncdata.annotation.Persisted;
import com.lowdragmc.lowdraglib.syncdata.field.ManagedFieldHolder;

public final class AdaptiveGainTerminalInventory extends MachineTrait implements IFancyConfigurator {

    private static final ManagedFieldHolder FIELDS = new ManagedFieldHolder(AdaptiveGainTerminalInventory.class);
    private static final AdaptiveGainHatchKind[] KINDS = AdaptiveGainHatchKind.values();

    @Persisted
    private final ItemStackTransfer gtlmodularAdaptiveGainHatches = new ItemStackTransfer(KINDS.length) {

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return KINDS[slot].stackTier(stack) >= 0;
        }
    };

    public AdaptiveGainTerminalInventory(MetaMachine machine) {
        super(machine);
        gtlmodularAdaptiveGainHatches.setOnContentsChanged(machine::markDirty);
    }

    @Override
    public ManagedFieldHolder getFieldHolder() {
        return FIELDS;
    }

    public void writeTiers(CompoundTag data) {
        for (AdaptiveGainHatchKind kind : KINDS) {
            data.putInt(kind.dataKey(), kind.activeTier(gtlmodularAdaptiveGainHatches.getStackInSlot(kind.ordinal())));
        }
    }

    public void dropContents() {
        if (machine.getLevel() instanceof ServerLevel level) {
            BlockPos pos = machine.getPos();
            for (AdaptiveGainHatchKind kind : KINDS) {
                int slot = kind.ordinal();
                ItemStack stack = gtlmodularAdaptiveGainHatches.getStackInSlot(slot);
                if (!stack.isEmpty()) {
                    gtlmodularAdaptiveGainHatches.setStackInSlot(slot, ItemStack.EMPTY);
                    Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), stack);
                }
            }
        }
    }

    @Override
    public Component getTitle() {
        return Component.translatable("gtlmodular.adaptive_hatch.terminal");
    }

    @Override
    public IGuiTexture getIcon() {
        return GuiTextures.CONFIG_ARROW;
    }

    @Override
    public Widget createConfigurator() {
        WidgetGroup panel = new WidgetGroup(0, 0, 140, 68);
        for (AdaptiveGainHatchKind kind : KINDS) {
            int slot = kind.ordinal();
            int y = 4 + slot * 21;
            panel.addWidget(
                new SlotWidget(gtlmodularAdaptiveGainHatches, slot, 5, y, true, true)
                    .setBackgroundTexture(SlotWidget.ITEM_SLOT_TEXTURE)
                    .setOnAddedTooltips(
                        (widget, lines) -> lines.add(
                            Component.translatable(
                                "gtlmodular.adaptive_hatch.required", AdaptiveGainHatchKind.REQUIRED_COUNT
                            )
                        )
                    )
            );
            panel.addWidget(new LabelWidget(26, y + 5, Component.translatable(kind.translationKey())));
        }
        return panel;
    }
}
