package com.gtlmodular.common.compat.structuretier;

import com.gregtechceu.gtceu.api.machine.multiblock.MultiblockControllerMachine;
import com.gregtechceu.gtceu.api.pattern.BlockPattern;
import kotlin.Unit;
import kotlin.jvm.functions.Function1;
import kotlin.ranges.IntRange;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Player;
import org.gtlcore.gtlcore.common.item.UltimateTerminalBehavior;

import java.util.Set;

/**
 * 3.6 的 {@code com.gtladd.gtladditions.common.machine.trait.StructureTierTrait} 的本地降级实现。
 *
 * <p><b>行为</b>：结构等级恒定 1 级，不会升级，也没有「结构升级」页。
 * {@link #checkPattern()} 用 1 级结构（2 级专属格视为任意方块）判定，
 * 因此老存档里已成形的机器不会失形，2 级结构也能正常成形（只是不升级）。
 *
 * <p><b>为什么不是空实现</b>：这些机器覆写了 {@code checkPattern()} 把判定交给本类；
 * 若这里恒返回 {@code true}，会绕过结构判定导致「空气也能成形」。所以这里仍真判结构。
 */
public final class StructureTierTrait {

    private final MultiblockControllerMachine controller;
    private final StructureTierLayout layout;
    private int structureTier = 1;
    private int unlockedTier = 1;

    public StructureTierTrait(MultiblockControllerMachine controller, StructureTierLayout layout,
                              Object structureModifyTrait, Set<String> sharedContextKeys,
                              Function1<IntRange, Unit> onTierSynced) {
        this.controller = controller;
        this.layout = layout;
    }

    public StructureTierLayout getLayout() {
        return layout;
    }

    public int getStructureTier() {
        return structureTier;
    }

    public int getUnlockedTier() {
        return unlockedTier;
    }

    public boolean getHasDropData() {
        return false;
    }

    public boolean getHasPendingTier() {
        return false;
    }

    public TierRequirement requirement(int tier) {
        return null;
    }

    public boolean checkPattern() {
        BlockPattern pattern = structureTier >= 2 ? layout.getPattern() : layout.getBase();
        return pattern != null && pattern.checkPatternAt(controller.getMultiblockState(), false);
    }

    public void onStructureFormed() {
    }

    public void onStructureInvalid() {
    }

    public void onMachineRemoved() {
    }

    public void onStructureRestored() {
    }

    /** 3.3 下没有自动搭建：山海终端的「自动搭建升级段」静默不执行。 */
    public void autoBuild(Player player, UltimateTerminalBehavior.AutoBuildSetting setting) {
    }

    public void saveCustomPersistedData(CompoundTag tag, boolean forDrop) {
    }

    public void loadCustomPersistedData(CompoundTag tag) {
    }
}
