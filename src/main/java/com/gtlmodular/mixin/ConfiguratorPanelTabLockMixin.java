package com.gtlmodular.mixin;

import com.gregtechceu.gtceu.api.gui.fancy.ConfiguratorPanel;
import com.gregtechceu.gtceu.api.gui.fancy.IFancyConfigurator;
import com.gtlmodular.common.mode.AddModePanelGate;
import com.gtlmodular.common.mode.AddModePanelLock;
import com.lowdragmc.lowdraglib.gui.util.ClickData;
import com.lowdragmc.lowdraglib.gui.widget.Widget;
import com.lowdragmc.lowdraglib.utils.Position;
import com.lowdragmc.lowdraglib.utils.Size;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

/**
 * ADD 模式页签的锁定外观：页签始终占位，没装线程仓 / 未成形时置灰、不可点开，并在悬停时提示。
 */
@Mixin(targets = "com.gregtechceu.gtceu.api.gui.fancy.ConfiguratorPanel$Tab", remap = false)
public abstract class ConfiguratorPanelTabLockMixin {

    private static final String LOCKED_KEY = "gtlmodular.add_mode.locked";

    @Shadow
    @Final
    protected IFancyConfigurator configurator;

    @Inject(method = "onClick", at = @At("HEAD"), cancellable = true, remap = false)
    private void gtlmodular$blockLockedClick(ClickData clickData, CallbackInfo ci) {
        if (gtlmodular$locked()) {
            ci.cancel();
        }
    }

    @Inject(method = "drawInBackground", at = @At("TAIL"), remap = false)
    private void gtlmodular$greyOutLocked(GuiGraphics graphics, int mouseX, int mouseY, float partialTicks,
                                          CallbackInfo ci) {
        if (!gtlmodular$locked()) {
            return;
        }
        Widget self = (Widget) (Object) this;
        Position position = self.getPosition();
        Size size = self.getSize();
        graphics.fill(position.x, position.y, position.x + size.width, position.y + size.height, 0x99000000);
    }

    @Inject(method = "drawInForeground", at = @At("TAIL"), remap = false)
    private void gtlmodular$lockedTooltip(GuiGraphics graphics, int mouseX, int mouseY, float partialTicks,
                                          CallbackInfo ci) {
        Widget self = (Widget) (Object) this;
        if (!gtlmodular$locked() || !self.isMouseOverElement(mouseX, mouseY)
                || self.getGui() == null || self.getGui().getModularUIGui() == null) {
            return;
        }
        self.getGui().getModularUIGui().setHoverTooltip(
                List.of(Component.translatable(LOCKED_KEY)), ItemStack.EMPTY, null, null);
    }

    private boolean gtlmodular$locked() {
        if (!AddModePanelGate.isAddModeConfigurator(this.configurator)) {
            return false;
        }
        Object parent = ((Widget) (Object) this).getParent();
        if (!(parent instanceof ConfiguratorPanel panel)) {
            return false;
        }
        return AddModePanelLock.locked(AddModePanelGate.machine(panel));
    }
}
