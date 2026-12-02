package com.gtlmodular.common.machine.nanochip;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.world.level.Level;

import com.gtlmodular.common.data.host.ModulePreviewSlots;
import com.gtlmodular.common.data.nanochip.NanochipComplexPattern;
import org.gtlcore.gtlcore.api.machine.multiblock.IModularMachineModule;
import org.gtlcore.gtlcore.utils.datastructure.ModuleRenderInfo;

import java.util.List;

final class NanochipModuleLinkHost {

    private NanochipModuleLinkHost() {}

    static int countModules(NanochipAssemblyComplexMachine machine, NanochipModuleKind kind) {
        int n = 0;
        for (IModularMachineModule m : machine.getModules()) {
            NanochipModuleMachine module;
            if (
                !(m instanceof NanochipModuleMachine) || !(module = (NanochipModuleMachine) m).isFormed() ||
                    module.getModuleKind() != kind
            ) continue;
            ++n;
        }
        return n;
    }

    static int formedModuleCount(NanochipAssemblyComplexMachine machine) {
        int n = 0;
        for (IModularMachineModule m : machine.getModules()) {
            NanochipModuleMachine module;
            if (!(m instanceof NanochipModuleMachine) || !(module = (NanochipModuleMachine) m).isFormed()) continue;
            ++n;
        }
        return n;
    }

    static boolean isModuleConnected(
        NanochipAssemblyComplexMachine machine,
        IModularMachineModule<NanochipAssemblyComplexMachine, ?> module
    ) {
        return module != null && machine.getModuleSet().contains(module);
    }

    static boolean structureChunksLoaded(Level level, BlockPos controllerPos) {
        if (level == null || controllerPos == null) {
            return false;
        }
        try {
            for (int dx = -32; dx <= 32; dx += 16) {
                for (int dz = -32; dz <= 32; dz += 16) {
                    if (level.isLoaded(controllerPos.offset(dx, 0, dz))) continue;
                    return false;
                }
            }
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    static int getMaxModuleCount() {
        return 15;
    }

    static BlockPos[] getModuleScanPositions(NanochipAssemblyComplexMachine machine) {
        List<NanochipComplexPattern.ModuleControllerSlot> slots = NanochipComplexPattern.moduleControllerOffsets();
        if (slots.isEmpty()) {
            return new BlockPos[0];
        }
        BlockPos origin = machine.getPos();
        Direction front = machine.getFrontFacing();
        Direction up = machine.getUpwardsFacing();
        if (origin == null || front == null || up == null) {
            return new BlockPos[0];
        }
        BlockPos[] out = new BlockPos[slots.size()];
        boolean rotateByHost = false;
        for (int i = 0; i < out.length; ++i) {
            NanochipComplexPattern.ModuleControllerSlot slot = slots.get(i);
            if (!rotateByHost) {
                out[i] = origin.offset((Vec3i) slot.offset());
                continue;
            }
            ModuleRenderInfo info = new ModuleRenderInfo(
                slot.offset(),
                Direction.NORTH,
                Direction.UP,
                slot.front(),
                Direction.UP,
                null
            );
            out[i] = origin.offset((Vec3i) info.calculateModuleOffset(front, up));
        }
        return out;
    }

    static List<ModuleRenderInfo> getModulesForRendering(NanochipAssemblyComplexMachine machine) {
        try {
            return ModulePreviewSlots.nacModules(machine.getPos());
        } catch (Throwable t) {

            return List.of();
        }
    }

    static int moduleSlotCount(List<BlockPos> slots) {
        return slots.size();
    }

    static final boolean NAC_MODULE_SCAN_ROTATE_BY_HOST = false;
}
