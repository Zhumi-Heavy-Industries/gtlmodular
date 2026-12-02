package com.gtlmodular.common.machine.engine;

import com.gregtechceu.gtceu.api.recipe.GTRecipe;

public final class Thread {

    public final GTRecipe recipe;
    public final int duration;
    public int progress;
    public final long use;
    public final int id;

    private static int nextId;

    public Thread(GTRecipe recipe, int id) {
        this.recipe = recipe;
        this.duration = Math.max(1, recipe.duration);
        this.use = Math.max(1L, recipe.parallels);
        this.id = id;
    }

    static Thread restore(GTRecipe recipe, int progress, int id) {
        Thread thread = new Thread(recipe, id);
        thread.progress = Math.max(0, progress);
        return thread;
    }

    public static int nextId() {
        return nextId++;
    }

    public boolean finished() {
        return progress >= duration;
    }

    public float getProgressPercent() {
        return Math.min(1.0F, (float) progress / (float) duration);
    }

    public int getID() {
        return id;
    }
}
