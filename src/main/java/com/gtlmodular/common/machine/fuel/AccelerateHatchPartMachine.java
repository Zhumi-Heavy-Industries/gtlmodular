package com.gtlmodular.common.machine.fuel;

import com.gregtechceu.gtceu.api.gui.widget.IntInputWidget;
import com.gregtechceu.gtceu.api.machine.IMachineBlockEntity;
import com.gregtechceu.gtceu.api.machine.feature.multiblock.IMultiPart;
import com.gregtechceu.gtceu.api.machine.multiblock.part.MultiblockPartMachine;
import com.gregtechceu.gtceu.api.machine.multiblock.part.TieredPartMachine;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.RecipeHelper;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;

import com.lowdragmc.lowdraglib.gui.widget.LabelWidget;
import com.lowdragmc.lowdraglib.gui.widget.Widget;
import com.lowdragmc.lowdraglib.gui.widget.WidgetGroup;
import com.lowdragmc.lowdraglib.syncdata.annotation.DescSynced;
import com.lowdragmc.lowdraglib.syncdata.field.ManagedFieldHolder;
import org.jetbrains.annotations.NotNull;

import java.util.List;

/**
 * @author 小爱与大肥鱼
 */
public class AccelerateHatchPartMachine extends TieredPartMachine implements IMultiPart {

    public static final ManagedFieldHolder MANAGED_FIELD_HOLDER = new ManagedFieldHolder(
        AccelerateHatchPartMachine.class, MultiblockPartMachine.MANAGED_FIELD_HOLDER
    );

    @Override
    public ManagedFieldHolder getFieldHolder() {
        return MANAGED_FIELD_HOLDER;
    }

    private static final String TAG_PERCENTAGE = "GTLModularAcceleratePercentage";

    @DescSynced
    private int percentage = -1;

    public AccelerateHatchPartMachine(IMachineBlockEntity holder, int tier) {
        super(holder, tier);
        this.percentage = minPercentage(tier);
    }

    public static int minPercentage(int tier) {
        return Math.max(1, 52 - 2 * tier);
    }

    public int getMinPercentage() {
        return minPercentage(getTier());
    }

    public int getPercentage() {
        int p = percentage < 0 ? getMinPercentage() : percentage;
        return Math.max(getMinPercentage(), Math.min(100, p));
    }

    public void setPercentage(int value) {
        this.percentage = Math.max(getMinPercentage(), Math.min(100, value));
        markDirty();
    }

    @Override
    public GTRecipe modifyRecipe(@NotNull GTRecipe recipe) {
        return recipe;
    }

    public static GTRecipe applyTo(@NotNull GTRecipe recipe, int percentage, int tier) {
        int reduction = percentage;
        int t = RecipeHelper.getRecipeEUtTier(recipe) - tier;
        if (t > 0) {
            reduction = Math.min(100, reduction + 20 * t);
        }
        recipe.duration = Math.max(1, recipe.duration * reduction / 100);
        return recipe;
    }

    @Override
    public Widget createUIWidget() {
        WidgetGroup group = new WidgetGroup(0, 0, 130, 40);
        group.addWidget(
            new LabelWidget(
                6,
                4,
                Component.translatable("gtlmodular.accelerate_hatch.config.title")
                    .getString()
            )
        );
        group.addWidget(
            new IntInputWidget(6, 18, 118, 18, this::getPercentage, this::setPercentage)
                .setMin(getMinPercentage())
                .setMax(100)
        );
        return group;
    }

    /** 与 GTO 对齐：加速仓<b>不可被多台多方块共享</b>（GTO tooltip 明写「可共享：✗」）。 */
    @Override
    public boolean canShared() {
        return false;
    }

    @Override
    public void addMultiText(List<Component> textList) {
        textList.add(
            Component.translatable("gtlmodular.accelerate_hatch.tooltip", getPercentage())
                .withStyle(ChatFormatting.AQUA)
        );
    }
}
