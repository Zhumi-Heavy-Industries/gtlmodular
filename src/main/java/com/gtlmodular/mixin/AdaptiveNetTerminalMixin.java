package com.gtlmodular.mixin;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.gui.fancy.ConfiguratorPanel;
import com.gregtechceu.gtceu.api.gui.fancy.IFancyConfigurator;
import com.gregtechceu.gtceu.api.machine.IMachineBlockEntity;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.machine.trait.NotifiableItemStackHandler;
import com.gtlmodular.common.data.fuel.AdaptiveBoostConfigurator;
import com.gtlmodular.common.machine.fuel.AdaptiveParallelHatchPartMachine;
import com.gtlmodular.common.machine.thread.AdaptiveThreadHatchPartMachine;
import com.lowdragmc.lowdraglib.syncdata.annotation.DescSynced;
import com.lowdragmc.lowdraglib.syncdata.annotation.Persisted;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.function.Supplier;

/**
 * 给自适配电网终端追加「增益仓档位」下发能力。
 *
 * <p>槽位字段必须带 {@code @Persisted} 才能被终端的 ManagedFieldHolder 扫描到，
 * 否则客户端和服务端各持一份互不相通的 handler，表现为「样品塞不进去 / 塞了立刻消失」。
 */
@Mixin(targets = "com.xingmot.gtmadvancedhatch.common.machines.adaptivehatch.AdaptiveNetEnergyTerminal", remap = false)
public abstract class AdaptiveNetTerminalMixin {

    public static final String ACC_PREFIX = "accelerate_hatch_";
    public static final String OC_PREFIX = "overclock_hatch_";

    @Persisted
    private NotifiableItemStackHandler gtlmodularAccelerateSlot;
    @Persisted
    private NotifiableItemStackHandler gtlmodularOverclockSlot;
    @Persisted
    private NotifiableItemStackHandler gtlmodularParallelSlot;
    @Persisted
    private NotifiableItemStackHandler gtlmodularThreadSlot;
    @DescSynced
    private int gtlmodularAccelerateStat;
    @DescSynced
    private int gtlmodularOverclockStat;

    @Inject(method = "<init>", at = @At("TAIL"), remap = false)
    private void gtlmodular$initBoostSlots(IMachineBlockEntity holder, CallbackInfo ci) {
        MetaMachine self = (MetaMachine) (Object) this;
        gtlmodularAccelerateSlot = new NotifiableItemStackHandler(self, 1, IO.BOTH, IO.NONE)
                .setFilter(stack -> isSample(stack, ACC_PREFIX));
        gtlmodularOverclockSlot = new NotifiableItemStackHandler(self, 1, IO.BOTH, IO.NONE)
                .setFilter(stack -> isSample(stack, OC_PREFIX));
        gtlmodularParallelSlot = new NotifiableItemStackHandler(self, 1, IO.BOTH, IO.NONE)
                .setFilter(AdaptiveNetTerminalMixin::isParallelSample);
        gtlmodularThreadSlot = new NotifiableItemStackHandler(self, 1, IO.BOTH, IO.NONE)
                .setFilter(AdaptiveNetTerminalMixin::isThreadSample);
    }

    @Inject(method = "getData", at = @At("RETURN"), cancellable = true, remap = false)
    private void gtlmodular$appendBoostData(CallbackInfoReturnable<Supplier<? extends CompoundTag>> cir) {
        CompoundTag tag = cir.getReturnValue().get();
        int accTier = tierOf(gtlmodularAccelerateSlot.storage.getStackInSlot(0), ACC_PREFIX);
        tag.putInt("accelerateTier", accTier);
        tag.putInt("acceleratePercent", accTier > 0 ? Math.max(1, 52 - 2 * accTier) : 0);
        tag.putInt("overclockTier", tierOf(gtlmodularOverclockSlot.storage.getStackInSlot(0), OC_PREFIX));
        ItemStack parallelSample = gtlmodularParallelSlot.storage.getStackInSlot(0);
        int parallelTier = AdaptiveParallelHatchPartMachine.tierOfParallelSample(parallelSample);
        tag.putInt("parallelTier", Math.max(0, parallelTier));
        tag.putInt("parallel", AdaptiveParallelHatchPartMachine.parallelForSample(parallelSample));
        ItemStack threadSample = gtlmodularThreadSlot.storage.getStackInSlot(0);
        tag.putInt("threadTier", Math.max(0, AdaptiveThreadHatchPartMachine.tierOfThreadSample(threadSample)));
        tag.putInt("threadCount", AdaptiveThreadHatchPartMachine.threadsForSample(threadSample));
        cir.setReturnValue(() -> tag);
    }

    @Inject(method = "attachConfigurators", at = @At("TAIL"), remap = false)
    private void gtlmodular$attachBoostPage(ConfiguratorPanel panel, CallbackInfo ci) {
        panel.attachConfigurators(new IFancyConfigurator[]{
                new AdaptiveBoostConfigurator(
                        gtlmodularAccelerateSlot.storage,
                        gtlmodularOverclockSlot.storage,
                        gtlmodularParallelSlot.storage,
                        gtlmodularThreadSlot.storage)
        });
    }

    /** 并行仓样品：{@code *_parallel_hatch}（含 {@code super_parallel_hatch}）。 */
    public static boolean isParallelSample(ItemStack stack) {
        return AdaptiveParallelHatchPartMachine.tierOfParallelSample(stack) >= 0;
    }

    /** 线程仓样品：{@code thread_hatch_<tier>}。 */
    public static boolean isThreadSample(ItemStack stack) {
        return AdaptiveThreadHatchPartMachine.tierOfThreadSample(stack) >= 0;
    }

    /** 只认普通仓样品（{@code accelerate_hatch_*}），不认自适配舱自身。 */
    public static boolean isSample(ItemStack stack, String prefix) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        ResourceLocation key = ForgeRegistries.ITEMS.getKey(stack.getItem());
        return key != null && key.getPath().startsWith(prefix);
    }

    /** 从样品 id 尾段解析电压档，口径与上游并行仓一致（opv=13 / luv=6 特例）。 */
    public static int tierOf(ItemStack stack, String prefix) {
        if (!isSample(stack, prefix)) {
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
