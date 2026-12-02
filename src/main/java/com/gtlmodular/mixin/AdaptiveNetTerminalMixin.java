package com.gtlmodular.mixin;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.gui.fancy.ConfiguratorPanel;
import com.gregtechceu.gtceu.api.gui.fancy.IFancyConfigurator;
import com.gregtechceu.gtceu.api.machine.IMachineBlockEntity;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gtlmodular.common.data.fuel.AdaptiveBoostConfigurator;
import com.gregtechceu.gtceu.api.machine.trait.NotifiableItemStackHandler;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.function.Supplier;

/**
 * 给自适配电网终端追加「增益仓档位」下发能力。
 *
 * <p>只做三件事，不动上游并行仓逻辑：
 * <ol>
 *   <li>加两张槽位，放普通加速仓 / 超频仓样品；</li>
 *   <li>{@code getData()} 返回前，把从样品解析出的档位写进同一个 tag；</li>
 *   <li>追加一个配置页承载这两张槽位。</li>
 * </ol>
 *
 * <p>{@code remap=false}：上游类已经是运行时名，且 0.1.9（编译依赖）与 0.1.10（实际运行）
 * 的这两个注入点签名一致。
 */
@Mixin(targets = "com.xingmot.gtmadvancedhatch.common.machines.adaptivehatch.AdaptiveNetEnergyTerminal", remap = false)
public abstract class AdaptiveNetTerminalMixin {

    private static final String ACC_PREFIX = "accelerate_hatch_";
    private static final String OC_PREFIX = "overclock_hatch_";

    @Unique
    private NotifiableItemStackHandler gtlmodular$accelerateSlot;
    @Unique
    private NotifiableItemStackHandler gtlmodular$overclockSlot;

    @Inject(method = "<init>", at = @At("TAIL"), remap = false)
    private void gtlmodular$initBoostSlots(IMachineBlockEntity holder, CallbackInfo ci) {
        MetaMachine self = (MetaMachine) (Object) this;
        gtlmodular$accelerateSlot = new NotifiableItemStackHandler(self, 1, IO.BOTH, IO.NONE)
                .setFilter(stack -> gtlmodular$isSample(stack, ACC_PREFIX));
        gtlmodular$overclockSlot = new NotifiableItemStackHandler(self, 1, IO.BOTH, IO.NONE)
                .setFilter(stack -> gtlmodular$isSample(stack, OC_PREFIX));
    }

    @Inject(method = "getData", at = @At("RETURN"), cancellable = true, remap = false)
    private void gtlmodular$appendBoostData(CallbackInfoReturnable<Supplier<? extends CompoundTag>> cir) {
        CompoundTag tag = cir.getReturnValue().get();
        int accTier = gtlmodular$tierOf(gtlmodular$accelerateSlot.getStackInSlot(0), ACC_PREFIX);
        tag.putInt("accelerateTier", accTier);
        // 0 = 终端未放样品；从端回退到自身默认档位与百分比
        tag.putInt("acceleratePercent", accTier > 0 ? Math.max(1, 52 - 2 * accTier) : 0);
        tag.putInt("overclockTier", gtlmodular$tierOf(gtlmodular$overclockSlot.getStackInSlot(0), OC_PREFIX));
        cir.setReturnValue(() -> tag);
    }

    @Inject(method = "attachConfigurators", at = @At("TAIL"), remap = false)
    private void gtlmodular$attachBoostPage(ConfiguratorPanel panel, CallbackInfo ci) {
        panel.attachConfigurators(new IFancyConfigurator[]{
                new AdaptiveBoostConfigurator(gtlmodular$accelerateSlot, gtlmodular$overclockSlot)
        });
    }

    /** 只认普通仓样品（{@code accelerate_hatch_*}），不认自适配舱自身（{@code adaptive_*}）。 */
    private static boolean gtlmodular$isSample(ItemStack stack, String prefix) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        ResourceLocation key = ForgeRegistries.ITEMS.getKey(stack.getItem());
        return key != null && key.getPath().startsWith(prefix);
    }

    /** 从样品 id 尾段解析电压档，口径与上游并行仓一致（opv=13 / luv=6 特例）。 */
    private static int gtlmodular$tierOf(ItemStack stack, String prefix) {
        if (!gtlmodular$isSample(stack, prefix)) {
            return 0;
        }
        ResourceLocation key = ForgeRegistries.ITEMS.getKey(stack.getItem());
        if (key == null) {
            return 0;
        }
        String path = key.getPath();
        String tierStr = path.substring(prefix.length()).toLowerCase(java.util.Locale.ROOT);
        if ("opv".equals(tierStr)) {
            return GTValues.OpV;
        }
        if ("luv".equals(tierStr)) {
            return GTValues.LuV;
        }
        for (int i = 0; i < GTValues.VN.length; i++) {
            if (GTValues.VN[i].equalsIgnoreCase(tierStr)) {
                return i;
            }
        }
        return 0;
    }
}
