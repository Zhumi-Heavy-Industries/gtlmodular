package com.gtlmodular.mixin.gtceu;

import com.gregtechceu.gtceu.api.blockentity.MetaMachineBlockEntity;
import com.gregtechceu.gtceu.integration.jade.provider.WorkableBlockProvider;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;

import com.gtlmodular.client.jade.NanochipJadeKeys;
import com.gtlmodular.client.jade.NanochipJadeThreadRows;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.ITooltip;
import snownee.jade.api.config.IPluginConfig;

@Mixin(
    value = WorkableBlockProvider.class,
    remap = false
)
public class MixinWorkableProgressBar {

    private static int diagBudget = 3;

    private static long diagNextAt;

    private static final long DIAG_INTERVAL_MS = 30_000L;

    private static final String KEY_PROGRESS = "Progress";

    private static final String KEY_MAX_PROGRESS = "MaxProgress";

    /** 本模组的命名空间字面量（辅判据用）—— 不引用 {@code GTLModular} 以免拉长本类的加载链。 */
    private static final String OWN_NAMESPACE = NanochipJadeKeys.MODID;

    @Inject(method = "addTooltip", at = @At("HEAD"), cancellable = true, require = 0, remap = false)
    private void gtlmodular$hideSingleRecipeBar(
        CompoundTag capData,
        ITooltip tooltip,
        Player player,
        BlockAccessor accessor,
        BlockEntity blockEntity,
        IPluginConfig config,
        CallbackInfo ci
    ) {
        try {
            if (!NanochipJadeThreadRows.OUR_OWN_BARS || accessor == null) {
                return; // 回退形态（原生条 + 追加）⇒ 原生条必须留下
            }
            if (!isOurThreadedMachine(accessor)) {
                return;
            }
            CompoundTag data = accessor.getServerData();
            if (data == null || !data.contains(NanochipJadeKeys.KEY_THREAD_LIMIT)) {
                return;
            }
            ci.cancel();
            diagLog(
                "[gtlmodular] Jade 显示：自绘形态 —— 已取消 GTCEu 原生单配方进度条，" +
                    "多条进度条由 NanochipThreadedJadeProvider 逐条线程画出（原生条已取消={}）",
                true
            );
        } catch (Throwable ignored) {}
    }

    @Inject(method = "addTooltip", at = @At("TAIL"), require = 0, remap = false)
    private void gtlmodular$appendOtherThreadBars(
        CompoundTag capData,
        ITooltip tooltip,
        Player player,
        BlockAccessor accessor,
        BlockEntity blockEntity,
        IPluginConfig config,
        CallbackInfo ci
    ) {
        try {
            if (
                NanochipJadeThreadRows.OUR_OWN_BARS || !NanochipJadeThreadRows.NATIVE_BAR_FOR_FIRST_THREAD ||
                    tooltip == null || accessor == null
            ) {
                return;
            }
            if (!isOurThreadedMachine(accessor)) {
                return;
            }
            CompoundTag data = accessor.getServerData();
            if (data == null || !data.contains(NanochipJadeKeys.KEY_THREAD_LIMIT)) {
                return;
            }
            boolean nativeBarDrawn = hasProgressKeys(capData) || hasProgressKeys(data);
            NanochipJadeThreadRows.appendAfterNativeBar(tooltip, data, nativeBarDrawn);
            diagLog(
                "[gtlmodular] Jade 显示：回退形态 —— 原生条保留，其余线程的条已逐行追加在其下方" + "（原生条是否已画={}）",
                nativeBarDrawn
            );
        } catch (Throwable ignored) {}
    }

    private static void diagLog(String message, boolean nativeBarDrawn) {
        if (diagBudget <= 0) {
            return;
        }
        long nowMs = System.currentTimeMillis();
        if (nowMs < diagNextAt) {
            return;
        }
        diagBudget--;
        diagNextAt = nowMs + DIAG_INTERVAL_MS;
        try {

        } catch (Throwable ignored) {}
    }

    private static boolean hasProgressKeys(CompoundTag tag) {
        return tag != null && (tag.contains(KEY_PROGRESS) || tag.contains(KEY_MAX_PROGRESS));
    }

    private static boolean isOurThreadedMachine(BlockAccessor accessor) {
        try {
            if (!(accessor.getBlockEntity() instanceof MetaMachineBlockEntity)) {
                return false;
            }
        } catch (Throwable ignored) {
            return false;
        }
        return isOwnBlock(accessor);
    }

    private static boolean isOwnBlock(BlockAccessor accessor) {
        try {
            BlockPos pos = accessor.getPosition();
            Level level = accessor.getLevel();
            if (pos == null || level == null) {
                return false;
            }
            ResourceLocation id = BuiltInRegistries.BLOCK.getKey(level.getBlockState(pos).getBlock());
            return id != null && OWN_NAMESPACE.equals(id.getNamespace());
        } catch (Throwable ignored) {
            return false;
        }
    }
}
