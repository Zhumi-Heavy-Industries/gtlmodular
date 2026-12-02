package com.gtlmodular.client.jade;

import com.gregtechceu.gtceu.api.blockentity.MetaMachineBlockEntity;
import com.gregtechceu.gtceu.api.machine.feature.IRecipeLogicMachine;
import com.gregtechceu.gtceu.utils.FormattingUtil;
import com.gregtechceu.gtceu.utils.GTUtil;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;

import com.gtlmodular.common.machine.engine.IThreadBatchLogic;
import com.gtlmodular.common.machine.engine.ThreadedRecipeLogic;
import com.gtlmodular.common.machine.nanochip.NanochipAssemblyComplexMachine;
import com.gtlmodular.common.machine.nanochip.NanochipRecipeOutputs;
import com.lowdragmc.lowdraglib.side.fluid.FluidStack;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.IServerDataProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.config.IPluginConfig;
import snownee.jade.api.fluid.JadeFluidObject;
import snownee.jade.api.ui.IElement;
import snownee.jade.api.ui.IElementHelper;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class NanochipThreadedJadeProvider
    implements IBlockComponentProvider, IServerDataProvider<BlockAccessor> {

    public static final NanochipThreadedJadeProvider INSTANCE = new NanochipThreadedJadeProvider();

    private static final ResourceLocation UID = new ResourceLocation(NanochipJadeKeys.MODID, NanochipJadeKeys.UID_PATH);

    private static final String KEY_CALIB_EU_MUL = "KalibEuMul";

    private static final String KEY_CALIB_DUR_MUL = "KalibDurMul";

    private static final String LANG_CALIB_REDUCTION = "gtlmodular.nanochip.jade.calibration_reduction";

    private static final String LANG_THREADS = "gtlmodular.nanochip.threads.status";

    private static final String LANG_THREADS_RUNS = "gtlmodular.nanochip.threads.runs";

    private static final String LANG_GTO_PARALLEL = "gtlmodular.nanochip.parallel.gto";
    private static final String LANG_GTO_BATCH = "gtlmodular.nanochip.parallel.gto.batch";

    private static final String KEY_DISTINCT_RECIPES = "DistinctRecipes";

    private static final String LANG_DISTINCT_RECIPES = "gtlmodular.nanochip.jade.distinct_recipes";

    private static final String KEY_OUTPUT_ID = "OutputId";

    private static final String KEY_OUTPUT_COUNT = "OutputCount";

    private static final String KEY_OUTPUTS_LIST = "Outputs";
    private static final String KEY_OUTPUT_KIND = "k";
    private static final String KEY_OUTPUT_REG = "id";
    private static final String KEY_OUTPUT_AMOUNT = "n";

    private static final String KEY_OUTPUT_STACK = "stack";

    private static final String LANG_OUTPUTS_JOINED = "gtlmodular.nanochip.jade.thread_outputs.joined";
    private static final String LANG_OUTPUTS_ITEM_PART = "gtlmodular.nanochip.jade.thread_outputs.item_part";
    private static final String LANG_OUTPUTS_FLUID_PART = "gtlmodular.nanochip.jade.thread_outputs.fluid_part";

    private static final String LANG_OUTPUTS_HEADER = "gtlmodular.nanochip.jade.thread_outputs";

    private static final int OUTPUT_ROW_HEIGHT = 22;

    private static final String LANG_OUTPUTS_LINE = "gtlmodular.nanochip.jade.thread_outputs.line";

    private static final String LANG_OUTPUTS_NONE = "gtlmodular.nanochip.jade.thread_outputs.none";

    private static final String GTCEU_DIVIDER_TEXT = "=========================";

    @Override
    public void appendServerData(CompoundTag data, BlockAccessor accessor) {
        try {
            if (data == null || accessor == null) {
                return;
            }
            IThreadBatchLogic generic = genericThreadedLogic(accessor);
            // 装了仓 / 有批次在跑才接管（否则 limit=1 的空表会给旧玩法凭空多出几行）。
            if (generic != null && (generic.threadLimit() > 1 || generic.runningBatches() > 0)) {
                writeGenericThreadData(data, generic);
            }
        } catch (Throwable t) {

        }
    }

    private static void filterUpstreamLines(ITooltip tooltip) {
        int size = tooltip.size();
        if (size <= 0) {
            return;
        }
        List<IElement> kept = new ArrayList<>(size);
        boolean dropped = false;
        for (int i = 0; i < size; i++) {
            List<IElement> row = tooltip.get(i, IElement.Align.LEFT);
            if (row == null || row.isEmpty()) {
                continue;
            }
            StringBuilder joined = new StringBuilder();
            for (IElement part : row) {
                try {
                    String m = part == null ? null : part.getMessage();
                    if (m != null) {
                        joined.append(m);
                    }
                } catch (RuntimeException ignored) {}
            }
            if (isUpstreamParallelLine(joined.toString())) {
                dropped = true;
                continue;
            }
            kept.addAll(row);
        }
        if (!dropped) {
            return;
        }
        tooltip.clear();
        tooltip.add(kept);
    }

    private static boolean isUpstreamParallelLine(String message) {
        if (message.isEmpty()) {
            return false;
        }
        if (
            (message.startsWith("同时处理至多") && message.endsWith("个配方")) ||
                (message.startsWith("Simultaneously processes up to") && message.endsWith("recipes"))
        ) {
            return true;
        }
        if (message.startsWith("拥有") && message.endsWith("个跨配方线程")) {
            return true;
        }
        return message.contains("cross-recipe thread") || message.contains("cross recipe thread");
    }

    @Override
    public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
        try {
            if (tooltip == null || accessor == null) {
                return;
            }
            CompoundTag data = accessor.getServerData();
            if (data == null || !data.contains(NanochipJadeKeys.KEY_THREAD_LIMIT)) {
                return;
            }
            int limit = data.getInt(NanochipJadeKeys.KEY_THREAD_LIMIT);
            int running = data.getInt(NanochipJadeKeys.KEY_THREAD_RUNNING);
            tooltip.add(Component.translatable(LANG_THREADS, limit, running));
            appendDistinctRecipes(tooltip, data);
            if (running <= 0) {
                // ⇒ 这条早退分支里也必须追加，否则「一条没跑时读数整行消失」= 撒谎。
                appendCalibrationReduction(tooltip, data);
                return;
            }
            appendGtoParallelLine(tooltip, data);
            if (NanochipJadeThreadRows.OUR_OWN_BARS || !NanochipJadeThreadRows.NATIVE_BAR_FOR_FIRST_THREAD) {
                // （另一支是回退形态：原生条不参与，也由这里自己画全部条。）
                appendGtceuDivider(tooltip);
                NanochipJadeThreadRows.appendAllRows(tooltip, data);
            }
            appendThreadOutputs(tooltip, data);
            appendCalibrationReduction(tooltip, data);
        } catch (Throwable t) {

        }
    }

    private static void appendCalibrationReduction(ITooltip tooltip, CompoundTag data) {
        if (!data.contains(KEY_CALIB_EU_MUL) || !data.contains(KEY_CALIB_DUR_MUL)) {
            return;
        }
        double euMul = data.getDouble(KEY_CALIB_EU_MUL);
        double durMul = data.getDouble(KEY_CALIB_DUR_MUL);
        tooltip.add(
            Component.translatable(
                LANG_CALIB_REDUCTION,
                percentOfReduction(euMul),
                percentOfReduction(durMul)
            )
        );
    }

    private static void appendGtoParallelLine(ITooltip tooltip, CompoundTag data) {
        if (!data.contains(NanochipJadeKeys.KEY_GTO_PARALLEL)) {
            tooltip.add(
                Component.translatable(
                    LANG_THREADS_RUNS,
                    FormattingUtil.formatNumbers(
                        data.getLong(NanochipJadeKeys.KEY_THREAD_RUNS)
                    )
                )
            );
            return;
        }
        long parallel = data.getLong(NanochipJadeKeys.KEY_GTO_PARALLEL);
        if (parallel <= 1L) {
            return;
        }
        long batchParallel = data.getLong(NanochipJadeKeys.KEY_GTO_BATCH_PARALLEL);
        var line = Component.translatable(LANG_GTO_PARALLEL, FormattingUtil.formatNumbers(parallel));
        if (batchParallel > 1L) {
            line = line.copy()
                .append(
                    Component.translatable(
                        LANG_GTO_BATCH,
                        "×" + FormattingUtil.formatNumbers(batchParallel)
                    )
                );
        }
        tooltip.add(line);
    }

    private static void appendDistinctRecipes(ITooltip tooltip, CompoundTag data) {
        if (!data.contains(KEY_DISTINCT_RECIPES)) {
            return;
        }
        int threads = data.getInt(NanochipJadeKeys.KEY_THREAD_RUNNING);
        int distinct = data.getInt(KEY_DISTINCT_RECIPES);
        tooltip.add(Component.translatable(LANG_DISTINCT_RECIPES, threads, distinct));
    }

    private static void appendGtceuDivider(ITooltip tooltip) {
        tooltip.add(Component.literal(GTCEU_DIVIDER_TEXT));
    }

    private static void appendThreadOutputs(ITooltip tooltip, CompoundTag data) {
        if (!data.contains(NanochipJadeKeys.KEY_THREAD_LIST)) {
            return;
        }
        int running = data.getInt(NanochipJadeKeys.KEY_THREAD_RUNNING);
        if (running <= 0) {
            return;
        }
        ListTag list = data.getList(NanochipJadeKeys.KEY_THREAD_LIST, Tag.TAG_COMPOUND);
        if (list.size() <= 0) {
            return;
        }
        appendGtceuDivider(tooltip);
        tooltip.add(Component.translatable(LANG_OUTPUTS_HEADER));
        int listed = 0;
        for (int i = 0; i < list.size() && listed < NanochipJadeKeys.OUTPUT_LINES; i++) {
            CompoundTag entry = list.getCompound(i);
            ListTag multi = entry.getList(KEY_OUTPUTS_LIST, Tag.TAG_COMPOUND);
            if (multi.size() > 0) {
                MutableComponent joined = Component.empty();
                IElement firstIcon = null;
                boolean firstPart = true;
                for (int j = 0; j < multi.size(); j++) {
                    CompoundTag o = multi.getCompound(j);
                    String kind = o.getString(KEY_OUTPUT_KIND);
                    String reg = o.getString(KEY_OUTPUT_REG);
                    long amount = o.getLong(KEY_OUTPUT_AMOUNT);
                    if (reg.isEmpty() || amount <= 0L) {
                        continue;
                    }
                    boolean isFluid = "f".equals(kind);
                    CompoundTag packed = o.getCompound(KEY_OUTPUT_STACK);
                    Component part;
                    IElement icon = null;
                    if (isFluid) {
                        FluidStack fluid = unpackFluid(packed);
                        part = Component.translatable(
                            LANG_OUTPUTS_FLUID_PART,
                            FormattingUtil.formatNumbers(amount),
                            fluid != null ? fluid.getDisplayName().getString() : fluidNameOf(reg)
                        );
                        if (firstPart) {
                            icon = fluid != null ? fluidIconOf(tooltip, fluid) : fluidIconOf(tooltip, reg);
                        }
                    } else {
                        ItemStack stack = unpackItem(packed);
                        part = Component.translatable(
                            LANG_OUTPUTS_ITEM_PART,
                            FormattingUtil.formatNumbers(amount),
                            stack != null ? stack.getHoverName().getString() : displayNameOf(reg)
                        );
                        if (firstPart) {
                            icon = stack != null ? itemIconOf(tooltip, stack) : itemIconOf(tooltip, reg);
                        }
                    }
                    if (!firstPart) {
                        joined.append(Component.literal("§7, §r"));
                    } else {
                        firstIcon = icon;
                    }
                    joined.append(part);
                    firstPart = false;
                }
                if (!firstPart) {
                    if (firstIcon != null) {
                        tooltip.add(firstIcon);
                        tooltip.append(tooltip.getElementHelper().spacer(0, OUTPUT_ROW_HEIGHT));
                    }
                    Component line = Component.translatable(LANG_OUTPUTS_JOINED, i, joined);
                    if (firstIcon != null) {
                        tooltip.append(line);
                    } else {
                        tooltip.add(line);
                    }
                } else {
                    tooltip.add(Component.translatable(LANG_OUTPUTS_NONE, i));
                }
                listed++;
                continue;
            }
            String outputId = entry.getString(KEY_OUTPUT_ID);
            long count = entry.getLong(KEY_OUTPUT_COUNT);
            if (outputId.isEmpty() || count <= 0L) {
                tooltip.add(Component.translatable(LANG_OUTPUTS_NONE, i));
            } else {
                IElement icon = itemIconOf(tooltip, outputId);
                if (icon != null) {
                    tooltip.add(icon);
                    tooltip.append(tooltip.getElementHelper().spacer(0, OUTPUT_ROW_HEIGHT));
                }
                Component line = Component.translatable(
                    LANG_OUTPUTS_LINE,
                    i,
                    FormattingUtil.formatNumbers(count),
                    displayNameOf(outputId)
                );
                if (icon != null) {
                    tooltip.append(line);
                } else {
                    tooltip.add(line);
                }
            }
            listed++;
        }
        if (listed < running) {
            tooltip.add(
                Component.translatable(
                    NanochipJadeThreadRows.LANG_MORE_UNLISTED, running - listed
                )
            );
        }
    }

    private static IElement itemIconOf(ITooltip tooltip, String outputId) {
        if (outputId == null || outputId.isEmpty()) {
            return null;
        }
        try {
            ResourceLocation id = ResourceLocation.tryParse(outputId);
            if (id == null) {
                return null;
            }
            Item item = BuiltInRegistries.ITEM.get(id);
            if (item == null) {
                return null;
            }
            ItemStack stack = new ItemStack(item);
            if (stack.isEmpty()) {
                return null;
            }
            IElementHelper helper = tooltip.getElementHelper();
            return helper == null ? null : helper.item(stack);
        } catch (Throwable t) {
            return null;
        }
    }

    private static IElement fluidIconOf(ITooltip tooltip, String fluidId) {
        if (fluidId == null || fluidId.isEmpty()) {
            return null;
        }
        try {
            ResourceLocation id = ResourceLocation.tryParse(fluidId);
            if (id == null) {
                return null;
            }
            Fluid fluid = BuiltInRegistries.FLUID.get(id);
            if (fluid == null || fluid == Fluids.EMPTY) {
                return null;
            }
            IElementHelper helper = tooltip.getElementHelper();
            if (helper == null) {
                return null;
            }
            IElement icon = helper.fluid(JadeFluidObject.of(fluid, 1L));
            return icon;
        } catch (Throwable t) {
            return null;
        }
    }

    private static ItemStack unpackItem(CompoundTag packed) {
        if (packed == null || packed.isEmpty()) {
            return null;
        }
        try {
            ItemStack stack = GTUtil.loadItemStack(packed);
            return stack == null || stack.isEmpty() ? null : stack;
        } catch (Throwable t) {
            return null;
        }
    }

    private static FluidStack unpackFluid(CompoundTag packed) {
        if (packed == null || packed.isEmpty()) {
            return null;
        }
        try {
            FluidStack fluid = FluidStack.loadFromTag(packed);
            return fluid == null || fluid.isEmpty() ? null : fluid;
        } catch (Throwable t) {
            return null;
        }
    }

    private static IElement itemIconOf(ITooltip tooltip, ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return null;
        }
        try {
            IElementHelper helper = tooltip.getElementHelper();
            return helper == null ? null : helper.item(stack.copy());
        } catch (Throwable t) {
            return null;
        }
    }

    private static IElement fluidIconOf(ITooltip tooltip, FluidStack fluid) {
        if (fluid == null || fluid.isEmpty()) {
            return null;
        }
        try {
            IElementHelper helper = tooltip.getElementHelper();
            if (helper == null) {
                return null;
            }
            IElement icon = helper.fluid(JadeFluidObject.of(fluid.getRawFluid(), 1L, fluid.getTag()));
            return icon;
        } catch (Throwable t) {
            return null;
        }
    }

    private static String translatedNameOf(String descriptionId) {
        try {
            return Component.translatable(descriptionId).getString();
        } catch (RuntimeException e) {
            return descriptionId;
        }
    }

    private static String displayNameOf(String outputId) {
        String byRegistry = descriptionIdOfRegistryName(outputId);
        return translatedNameOf(byRegistry == null ? outputId : byRegistry);
    }

    private static String fluidNameOf(String fluidId) {
        if (fluidId == null || fluidId.isEmpty()) {
            return "";
        }
        try {
            ResourceLocation id = ResourceLocation.tryParse(fluidId);
            if (id == null) {
                return fluidId;
            }
            Fluid fluid = BuiltInRegistries.FLUID.get(id);
            if (fluid == null || fluid == Fluids.EMPTY) {
                return fluidId;
            }
            return Component.translatable(fluid.getFluidType().getDescriptionId()).getString();
        } catch (Throwable t) {
            return fluidId;
        }
    }

    private static String descriptionIdOfRegistryName(String outputId) {
        if (outputId == null || outputId.isEmpty()) {
            return null;
        }
        try {
            ResourceLocation id = ResourceLocation.tryParse(outputId);
            if (id == null) {
                return null;
            }
            Item item = BuiltInRegistries.ITEM.get(id);
            if (item == null) {
                return null;
            }
            ItemStack stack = new ItemStack(item);
            return stack.isEmpty() ? null : stack.getDescriptionId();
        } catch (Throwable t) {
            return null;
        }
    }

    private static String percentOfReduction(double multiplier) {
        return String.format(Locale.ROOT, "%.1f％", (1.0D - multiplier) * 100.0D);
    }

    @Override
    public ResourceLocation getUid() {
        return UID;
    }

    private static IThreadBatchLogic genericThreadedLogic(BlockAccessor accessor) {
        if (!(accessor.getBlockEntity() instanceof MetaMachineBlockEntity mbe)) {
            return null;
        }
        if (!(mbe.getMetaMachine() instanceof IRecipeLogicMachine machine)) {
            return null;
        }
        return machine.getRecipeLogic() instanceof IThreadBatchLogic logic ? logic : null;
    }

    private static void writeGenericThreadData(CompoundTag data, IThreadBatchLogic logic) {
        data.putInt(NanochipJadeKeys.KEY_THREAD_LIMIT, logic.threadLimit());
        int running = logic.runningBatches();
        data.putInt(NanochipJadeKeys.KEY_THREAD_RUNNING, running);
        long runs = 0L;
        ListTag list = new ListTag();
        int slot = 0;
        for (ThreadedRecipeLogic.BatchView batch : logic.snapshotBatches()) {
            CompoundTag entry = new CompoundTag();
            entry.putInt(NanochipJadeKeys.KEY_SLOT, slot++);
            entry.putInt(NanochipJadeKeys.KEY_PROGRESS, batch.progress());
            entry.putInt(NanochipJadeKeys.KEY_DURATION, batch.duration());
            entry.putLong(NanochipJadeKeys.KEY_PARALLELS, batch.parallels());
            ListTag outputs = new ListTag();
            for (NanochipRecipeOutputs.OutputView view : NanochipRecipeOutputs.itemOutputs(batch.recipe())) {
                outputs.add(outputTag(view, false));
            }
            for (NanochipRecipeOutputs.OutputView view : NanochipRecipeOutputs.fluidOutputs(batch.recipe())) {
                outputs.add(outputTag(view, true));
            }
            if (outputs.size() > 0) {
                entry.put(KEY_OUTPUTS_LIST, outputs);
            }
            // 旧键保留（第一个物品产物），兼容旧客户端/其它显示。
            String outputId = NanochipRecipeOutputs.firstItemOutputId(batch.recipe());
            long outputCount = NanochipRecipeOutputs.firstItemOutputAmount(batch.recipe());
            if (outputId != null && outputCount > 0L) {
                entry.putString(KEY_OUTPUT_ID, outputId);
                entry.putLong(KEY_OUTPUT_COUNT, outputCount);
            }
            list.add(entry);
            runs += batch.parallels();
        }
        data.putLong(NanochipJadeKeys.KEY_THREAD_RUNS, runs);
        data.putLong(NanochipJadeKeys.KEY_MAX_PARALLEL, logic.maxParallel());
        data.putLong(NanochipJadeKeys.KEY_AVAILABLE_PARALLEL, logic.availableParallel());
        data.putLong(NanochipJadeKeys.KEY_LAST_PARALLEL, logic.lastParallel());
        long origin = Math.max(1L, logic.originParallel());
        long cur = logic.currentRecipeParallel();
        boolean working = cur > 0L;
        long parallel = working ? cur : origin;
        data.putLong(NanochipJadeKeys.KEY_GTO_PARALLEL, parallel);
        if (working) {
            data.putBoolean(NanochipJadeKeys.KEY_GTO_EXACT, true);
        }
        long batchParallel = origin > 0L ? parallel / origin : 0L;
        if (batchParallel > 1L) {
            data.putLong(NanochipJadeKeys.KEY_GTO_BATCH_PARALLEL, batchParallel);
        }
        data.put(NanochipJadeKeys.KEY_THREAD_LIST, list);
        data.putInt(NanochipJadeKeys.KEY_MIRRORED_SLOT, -1);
        data.putLong(NanochipJadeKeys.KEY_MIRRORED_PARALLELS, 0L);
    }

    private static CompoundTag outputTag(NanochipRecipeOutputs.OutputView view, boolean fluid) {
        CompoundTag tag = new CompoundTag();
        tag.putString(KEY_OUTPUT_KIND, fluid ? "f" : "i");
        tag.putString(KEY_OUTPUT_REG, view.id());
        tag.putLong(KEY_OUTPUT_AMOUNT, view.amount());
        try {
            if (view.content() instanceof ItemStack stack && !stack.isEmpty()) {
                tag.put(KEY_OUTPUT_STACK, GTUtil.saveItemStack(stack.copy(), new CompoundTag()));
            } else if (view.content() instanceof FluidStack fluidStack && !fluidStack.isEmpty()) {
                tag.put(KEY_OUTPUT_STACK, fluidStack.saveToTag(new CompoundTag()));
            }
        } catch (Throwable ignored) {}
        return tag;
    }

    private static void writeCalibrationReduction(CompoundTag data, BlockAccessor accessor) {
        if (!(accessor.getBlockEntity() instanceof MetaMachineBlockEntity mbe)) {
            return;
        }
        if (!(mbe.getMetaMachine() instanceof NanochipAssemblyComplexMachine nac)) {
            return;
        }
        data.putDouble(KEY_CALIB_EU_MUL, nac.calibrationEuMultiplierForDisplay());
        data.putDouble(KEY_CALIB_DUR_MUL, nac.calibrationDurationMultiplierForDisplay());
    }
}
