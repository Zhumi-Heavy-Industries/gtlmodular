package com.gtlmodular.common.machine.thread;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.gui.GuiTextures;
import com.gregtechceu.gtceu.api.gui.fancy.ConfiguratorPanel;
import com.gregtechceu.gtceu.api.gui.fancy.IFancyConfiguratorButton;
import com.gregtechceu.gtceu.api.gui.widget.IntInputWidget;
import com.gregtechceu.gtceu.api.machine.IMachineBlockEntity;
import com.gregtechceu.gtceu.api.machine.feature.multiblock.IMultiPart;
import com.gregtechceu.gtceu.api.machine.multiblock.part.MultiblockPartMachine;

import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;

import com.gtladd.gtladditions.api.machine.feature.IThreadModifierPart;
import com.gtlmodular.common.machine.fuel.GainHatchPartMachine;
import com.lowdragmc.lowdraglib.gui.texture.GuiTextureGroup;
import com.lowdragmc.lowdraglib.gui.texture.IGuiTexture;
import com.lowdragmc.lowdraglib.gui.texture.ResourceTexture;
import com.lowdragmc.lowdraglib.gui.util.ClickData;
import com.lowdragmc.lowdraglib.gui.widget.LabelWidget;
import com.lowdragmc.lowdraglib.gui.widget.Widget;
import com.lowdragmc.lowdraglib.gui.widget.WidgetGroup;
import com.lowdragmc.lowdraglib.syncdata.annotation.DescSynced;
import com.lowdragmc.lowdraglib.syncdata.field.ManagedFieldHolder;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

public class ThreadHatchPartMachine extends GainHatchPartMachine
    implements IMultiPart, IThreadHatchPart, IThreadModifierPart {

    public static final ManagedFieldHolder MANAGED_FIELD_HOLDER = new ManagedFieldHolder(
        ThreadHatchPartMachine.class, MultiblockPartMachine.MANAGED_FIELD_HOLDER
    );

    @Override
    public ManagedFieldHolder getFieldHolder() {
        return MANAGED_FIELD_HOLDER;
    }

    private static final String TAG_THREADS = "GTLModularThreadCount";
    private static final String TAG_REPEATED = "GTLModularRepeatedRecipes";
    private static final String TAG_INDEPENDENT = "GTLModularIndependentThread";

    @DescSynced
    private int threadCount;

    @DescSynced
    private boolean repeatedRecipes = true;

    @DescSynced
    private boolean independentThread = false;

    public ThreadHatchPartMachine(IMachineBlockEntity holder, int tier) {
        super(holder, tier);
        this.threadCount = threadsForTier(tier);
    }

    @Override
    public boolean isThreadHatchActive() {
        return isGainActive();
    }

    @Override
    public int getThreads() {
        return isGainActive() ? configuredThreads() : 0;
    }

    private int configuredThreads() {
        return Math.max(1, Math.min(getMaxThreads(), threadCount));
    }

    @Override
    public int getThreadCount() {
        return getThreads();
    }

    @Override
    public int getMaxThreads() {
        return threadsForTier(getTier());
    }

    @Override
    public boolean isRepeatedRecipes() {
        return !isGainActive() || repeatedRecipes;
    }

    @Override
    public boolean isIndependentThread() {
        return isGainActive() && independentThread;
    }

    public void setThreadCount(int value) {
        int clamped = Math.max(1, Math.min(getMaxThreads(), value));
        if (clamped == threadCount) {
            return;
        }
        this.threadCount = clamped;
        if (!isRemote()) {
            markDirty();
        }
    }

    public void setRepeatedRecipes(boolean value) {
        if (value == repeatedRecipes) {
            return;
        }
        this.repeatedRecipes = value;
        if (!isRemote()) {
            markDirty();
        }
    }

    public void setIndependentThread(boolean value) {
        if (value == independentThread) {
            return;
        }
        this.independentThread = value;
        if (!isRemote()) {
            markDirty();
        }
    }

    @Override
    public void saveCustomPersistedData(CompoundTag tag, boolean forDrop) {
        super.saveCustomPersistedData(tag, forDrop);
        tag.putInt(TAG_THREADS, threadCount);
        tag.putBoolean(TAG_REPEATED, repeatedRecipes);
        tag.putBoolean(TAG_INDEPENDENT, independentThread);
    }

    @Override
    public void loadCustomPersistedData(CompoundTag tag) {
        super.loadCustomPersistedData(tag);
        int max = threadsForTier(settingTier());
        this.threadCount = tag.contains(TAG_THREADS) ? Math.max(1, Math.min(max, tag.getInt(TAG_THREADS))) : max;
        this.repeatedRecipes = !tag.contains(TAG_REPEATED) || tag.getBoolean(TAG_REPEATED);
        this.independentThread = tag.contains(TAG_INDEPENDENT) && tag.getBoolean(TAG_INDEPENDENT);
    }

    @Override
    public void addMultiText(List<Component> textList) {
        if (appendInactiveStatus(textList)) {
            return;
        }
        textList.add(
            Component.translatable("gtlmodular.thread_hatch.tooltip", getThreads())
                .withStyle(ChatFormatting.GRAY)
        );
        textList.add(
            Component.translatable(
                "gtlmodular.thread_hatch.setting", getThreads(), getMaxThreads()
            )
                .withStyle(ChatFormatting.DARK_GRAY)
        );
    }

    public static Component onOff(boolean value) {
        return Component.translatable(
            value ? "gtlmodular.thread_hatch.on" : "gtlmodular.thread_hatch.off"
        );
    }

    @Override
    public Widget createUIWidget() {
        WidgetGroup group = new WidgetGroup(0, 0, 130, 40);
        group.addWidget(
            new LabelWidget(
                6,
                4,
                Component.translatable("gtlmodular.thread_hatch.config.title")
                    .getString()
            )
        );
        group.addWidget(
            new IntInputWidget(6, 18, 118, 18, this::configuredThreads, this::setThreadCount)
                .setMin(1)
                .setMax(getMaxThreads())
        );
        return group;
    }

    @Override
    public void attachConfigurators(ConfiguratorPanel panel) {
        super.attachConfigurators(panel);
        panel.attachConfigurators(
            createToggle(
                "gtlmodular.thread_hatch.repeated",
                true,
                () -> repeatedRecipes,
                this::setRepeatedRecipes
            )
        );
        panel.attachConfigurators(
            createToggle(
                "gtlmodular.thread_hatch.independent",
                false,
                () -> independentThread,
                this::setIndependentThread
            )
        );
    }

    private IFancyConfiguratorButton.Toggle createToggle(
        String titleKey, boolean gear, BooleanSupplier getter, Consumer<Boolean> setter
    ) {
        IFancyConfiguratorButton.Toggle toggle = new IFancyConfiguratorButton.Toggle(
            toggleIcon(false, gear),
            toggleIcon(true, gear),
            getter,
            (ClickData clickData, Boolean pressed) -> {
                if (!clickData.isRemote) {
                    setter.accept(pressed);
                }
            }
        );
        return toggle.setTooltipsSupplier(
            pressed -> {
                List<Component> lines = new ArrayList<>(2);
                lines.add(Component.translatable(titleKey, onOff(pressed)));
                lines.add(
                    Component.translatable(titleKey + ".desc")
                        .withStyle(ChatFormatting.DARK_GRAY)
                );
                return lines;
            }
        );
    }

    private static IGuiTexture toggleIcon(boolean on, boolean gear) {
        IGuiTexture base = GuiTextures.TOGGLE_BUTTON_BACK.getSubTexture(0.0F, on ? 0.5F : 0.0F, 1.0F, 0.5F);
        IGuiTexture iconTex = new ResourceTexture(
            "gtlmodular:textures/gui/thread_hatch/" + (gear ? "gear" : "letter_c") + ".png"
        );
        if (!on) {
            iconTex = new GuiTextureGroup(
                iconTex,
                new ResourceTexture("gtlmodular:textures/gui/thread_hatch/cross.png")
            );
        }
        return new GuiTextureGroup(base, iconTex);
    }

    public static int threadsForTier(int tier) {
        int steps = Math.max(0, tier - GTValues.LuV);
        if (steps >= 30) {
            return Integer.MAX_VALUE;
        }
        return 1 << steps;
    }
}
