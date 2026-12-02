package com.gtlmodular.common.data.host;

import com.gregtechceu.gtceu.api.machine.MachineDefinition;
import com.gregtechceu.gtceu.api.machine.MultiblockMachineDefinition;
import com.gregtechceu.gtceu.api.registry.GTRegistries;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;

import com.gtlmodular.common.data.GTLModularMachines;
import com.gtlmodular.common.data.nanochip.NanochipComplexPattern;
import com.gtlmodular.common.data.nanochip.NanochipMachines;
import com.gtlmodular.common.machine.nanochip.NanochipModuleKind;
import org.gtlcore.gtlcore.utils.datastructure.ModuleRenderInfo;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;

public final class ModulePreviewSlots {

    private ModulePreviewSlots() {}

    public static List<ModuleRenderInfo> moltenHostModules(BlockPos hostPos, Cache cache) {
        if (hostPos == null || cache == null) {
            return List.of();
        }
        List<ModuleRenderInfo> cached = cache.get(hostPos);
        if (cached != null) {
            return cached;
        }
        List<ModuleRenderInfo> built;
        try {
            built = buildMoltenHost();
        } catch (Throwable t) {

            built = List.of();
        }
        cache.put(hostPos, built);
        logOnce("molten@" + hostPos.asLong(), "地心涌动能量转换枢纽", hostPos, built);
        return built;
    }

    public static List<ModuleRenderInfo> nacModules(BlockPos hostPos) {
        if (hostPos == null) {
            return List.of();
        }
        List<ModuleRenderInfo> cached = NAC_MODULES;
        if (cached == null) {
            synchronized (ModulePreviewSlots.class) {
                if (NAC_MODULES == null) {
                    List<ModuleRenderInfo> built;
                    try {
                        built = buildNac();
                    } catch (Throwable t) {

                        built = List.of();
                    }
                    NAC_MODULES = built;
                    cached = built;
                } else {
                    cached = NAC_MODULES;
                }
            }
        }
        logOnce("nac@" + hostPos.asLong(), "纳米芯片组装复合体", hostPos, cached);
        return cached;
    }

    /** 每台宿主至多一份不可变列表；键 = 宿主坐标，变了就整体替换（不累积）。 */
    public static final class Cache {

        private volatile BlockPos key;
        private volatile List<ModuleRenderInfo> value;

        public List<ModuleRenderInfo> get(BlockPos hostPos) {
            List<ModuleRenderInfo> v = value;
            return v != null && hostPos.equals(key) ? v : null;
        }

        /** 幂等写入（同一键重复写同一份列表，无副作用）。 */
        public void put(BlockPos hostPos, List<ModuleRenderInfo> list) {
            this.key = hostPos.immutable();
            this.value = list;
        }
    }

    private static volatile List<ModuleRenderInfo> NAC_MODULES;

    private static List<ModuleRenderInfo> buildNac() {
        List<NanochipComplexPattern.ModuleControllerSlot> slots = NanochipComplexPattern.moduleControllerOffsets();
        if (slots.isEmpty()) {
            return List.of();
        }
        MultiblockMachineDefinition anyDef = firstNacDefinition();
        if (anyDef == null) {
            return List.of();
        }
        List<ModuleRenderInfo> out = new ArrayList<>(slots.size());
        for (NanochipComplexPattern.ModuleControllerSlot slot : slots) {
            MultiblockMachineDefinition def = nacDefinition(slot.moduleId());
            if (def == null) {
                def = anyDef;
            }
            out.add(
                new ModuleRenderInfo(
                    slot.offset(),
                    Direction.NORTH,
                    Direction.UP,
                    slot.front(),
                    Direction.UP,
                    def
                )
            );
        }
        return List.copyOf(out);
    }

    private static MultiblockMachineDefinition firstNacDefinition() {
        for (NanochipModuleKind kind : NanochipModuleKind.values()) {
            MultiblockMachineDefinition def = NanochipMachines.NANOCHIP_MODULES.get(kind);
            if (def != null) {
                return def;
            }
        }
        return null;
    }

    private static MultiblockMachineDefinition nacDefinition(String moduleId) {
        if (moduleId == null) {
            return null;
        }
        for (NanochipModuleKind kind : NanochipModuleKind.values()) {
            if (moduleId.equals(kind.machineId())) {
                MultiblockMachineDefinition def = NanochipMachines.NANOCHIP_MODULES.get(kind);
                if (def != null) {
                    return def;
                }
                break;
            }
        }
        return lookupDefinition("gtlmodular", moduleId);
    }

    private static final int[][] MOLTEN_MODULE_CONTROLLERS = {
        { 22, 2, 51 },
        { -22, 2, 51 },
        { 0, 20, 54 },
    };

    private static final String[] MOLTEN_MODULE_IDS = {
        "molten_blast_module", "molten_stripper_module", "molten_space_ore_module",
    };

    @SuppressWarnings("unused")
    private static final BlockPos MOLTEN_HOST_CONTROLLER = new BlockPos(48, 8, 8);

    private static final Direction MOLTEN_HOST_FRONT = Direction.NORTH;

    private static final Direction MOLTEN_HOST_UP = Direction.UP;

    private static final Direction MOLTEN_MODULE_FRONT = Direction.SOUTH;

    private static final Direction MOLTEN_MODULE_UP = Direction.UP;

    private static List<ModuleRenderInfo> buildMoltenHost() {
        List<ModuleRenderInfo> out = new ArrayList<>(MOLTEN_MODULE_IDS.length);
        for (int i = 0; i < MOLTEN_MODULE_IDS.length; i++) {
            int[] c = MOLTEN_MODULE_CONTROLLERS[i];
            MultiblockMachineDefinition def = moltenDefinition(MOLTEN_MODULE_IDS[i]);
            if (def == null) {
                continue;
            }
            BlockPos offset = new BlockPos(c[0], c[1], c[2]);
            // 同时取负（= new BlockPos(-c[0], c[1], -c[2])），且必须与 MOLTEN_HOST_FRONT 成对改；
            out.add(
                new ModuleRenderInfo(
                    offset,
                    MOLTEN_HOST_FRONT,
                    MOLTEN_HOST_UP,
                    MOLTEN_MODULE_FRONT,
                    MOLTEN_MODULE_UP,
                    def
                )
            );
        }
        return List.copyOf(out);
    }

    private static MultiblockMachineDefinition moltenDefinition(String moduleId) {
        MultiblockMachineDefinition direct = switch (moduleId) {
            case "molten_blast_module" -> GTLModularMachines.MOLTEN_BLAST_MODULE;
            case "molten_stripper_module" -> GTLModularMachines.MOLTEN_STRIPPER_MODULE;
            case "molten_space_ore_module" -> GTLModularMachines.MOLTEN_SPACE_ORE_MODULE;
            default -> null;
        };
        return direct != null ? direct : lookupDefinition("gtlmodular", moduleId);
    }

    private static MultiblockMachineDefinition lookupDefinition(String namespace, String path) {
        try {
            MachineDefinition def = GTRegistries.MACHINES.get(new ResourceLocation(namespace, path));
            return def instanceof MultiblockMachineDefinition multi ? multi : null;
        } catch (Throwable t) {
            return null;
        }
    }

    private static final int MAX_LOGGED_KEYS = 64;

    private static final Set<String> LOGGED_KEYS = new LinkedHashSet<>(16);
    private static final AtomicInteger DROPPED = new AtomicInteger();

    private static void logOnce(
        String key, String hostName, BlockPos hostPos, List<ModuleRenderInfo> list
    ) {
        boolean emit;
        synchronized (LOGGED_KEYS) {
            if (LOGGED_KEYS.contains(key)) {
                emit = false;
            } else if (LOGGED_KEYS.size() < MAX_LOGGED_KEYS) {
                LOGGED_KEYS.add(key);
                emit = true;
            } else {
                emit = (DROPPED.incrementAndGet() & 0x3F) == 0;
            }
        }
        if (emit) {}
    }
}
