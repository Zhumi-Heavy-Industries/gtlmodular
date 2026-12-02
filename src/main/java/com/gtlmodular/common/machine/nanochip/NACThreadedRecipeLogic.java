package com.gtlmodular.common.machine.nanochip;

import com.gregtechceu.gtceu.api.capability.recipe.RecipeCapability;
import com.gregtechceu.gtceu.api.machine.trait.RecipeLogic;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;

import com.gtladd.gtladditions.api.machine.logic.GTLAddMultipleRecipesLogic;
import com.gtlmodular.common.machine.engine.IThreadBatchLogic;
import com.gtlmodular.common.machine.engine.ThreadedRecipeLogic;
import it.unimi.dsi.fastutil.objects.Object2IntMap;

import java.util.List;
import java.util.Map;

public final class NACThreadedRecipeLogic extends GTLAddMultipleRecipesLogic
    implements IThreadBatchLogic {

    private final ThreadedRecipeLogic delegate;

    public NACThreadedRecipeLogic(NanochipAssemblyComplexMachine machine) {
        super(machine);
        this.delegate = new ThreadedRecipeLogic(machine);
    }

    @Override
    public void serverTick() {
        delegate.serverTick();
    }

    @Override
    public boolean isWorking() {
        return delegate.isWorking();
    }

    @Override
    public boolean isActive() {
        return delegate.isActive();
    }

    @Override
    public boolean isIdle() {
        return delegate.isIdle();
    }

    @Override
    public boolean isWaiting() {
        return delegate.isWaiting();
    }

    @Override
    public boolean isSuspend() {
        return delegate.isSuspend();
    }

    @Override
    public boolean isWorkingEnabled() {
        return delegate.isWorkingEnabled();
    }

    @Override
    public void setWorkingEnabled(boolean enabled) {
        delegate.setWorkingEnabled(enabled);
    }

    @Override
    public int getProgress() {
        return delegate.getProgress();
    }

    @Override
    public int getMaxProgress() {
        return delegate.getMaxProgress();
    }

    @Override
    public int getDuration() {
        return delegate.getDuration();
    }

    @Override
    public GTRecipe getLastRecipe() {
        return delegate.getLastRecipe();
    }

    @Override
    public GTRecipe getLastOriginRecipe() {
        return delegate.getLastOriginRecipe();
    }

    @Override
    public RecipeLogic.Status getStatus() {
        return delegate.getStatus();
    }

    @Override
    public double getProgressPercent() {
        return delegate.getProgressPercent();
    }

    @Override
    public long getTotalContinuousRunningTime() {
        return delegate.getTotalContinuousRunningTime();
    }

    @Override
    public Map<RecipeCapability<?>, Object2IntMap<?>> getChanceCaches() {
        return delegate.getChanceCaches();
    }

    @Override
    public List<Component> getFancyTooltip() {
        return delegate.getFancyTooltip();
    }

    @Override
    public void markLastRecipeDirty() {
        delegate.markLastRecipeDirty();
    }

    @Override
    public void saveCustomPersistedData(CompoundTag tag, boolean forDrop) {
        delegate.saveCustomPersistedData(tag, forDrop);
    }

    @Override
    public void loadCustomPersistedData(CompoundTag tag) {
        delegate.loadCustomPersistedData(tag);
    }

    @Override
    public int threadLimit() {
        return delegate.threadLimit();
    }

    @Override
    public int runningBatches() {
        return delegate.runningBatches();
    }

    @Override
    public List<ThreadedRecipeLogic.BatchView> snapshotBatches() {
        return delegate.snapshotBatches();
    }
}
