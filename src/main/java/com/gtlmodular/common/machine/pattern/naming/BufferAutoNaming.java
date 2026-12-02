package com.gtlmodular.common.machine.pattern.naming;

import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.machine.feature.IRecipeLogicMachine;
import com.gregtechceu.gtceu.api.machine.feature.multiblock.IMultiController;
import com.gregtechceu.gtceu.api.machine.feature.multiblock.IMultiPart;
import com.gregtechceu.gtceu.api.recipe.GTRecipeType;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;

import com.gtlmodular.common.compat.EnhancedcoreIvModeCompat;
import com.gtlmodular.common.compat.SupbMutableMachineCompat;
import org.gtlcore.gtlcore.common.machine.multiblock.part.ae.MEPatternBufferPartMachineBase;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class BufferAutoNaming {

    private BufferAutoNaming() {}

    private static final String UPSTREAM_FALLBACK = "\u672a\u547d\u540d\u52a0\u5de5\u6a21\u5f0f";

    public static final class State {

        public final Map<String, String> modeNames = new LinkedHashMap<>();

        public String lockedName = "";

        public boolean playerLocked;

        public String lastAutomaticName = "";

        public String observedName;

        public String appliedModeKey;

        public IRecipeLogicMachine lastController;
    }

    public record Context(
        List<GTRecipeType> types,
        IRecipeLogicMachine controller,
        boolean bound,
        int boundIndex,
        boolean boundPending,
        boolean enabled,
        int hint
    ) {}

    /** 服务端每 tick 调一次（幂等：名字已经对了就一个 setter 都不调）。 */
    public static void tick(MEPatternBufferPartMachineBase buffer, State state, Context context) {
        if (buffer.isRemote()) {
            return;
        }
        IRecipeLogicMachine controller = context.controller();
        if (controller != null) {
            Level level = buffer.getLevel();
            long now = level == null ? 0L : level.getGameTime();
            if (EnhancedcoreIvModeCompat.suppressesModeSwitch(controller, now)) {
                return;
            }
            if (SupbMutableMachineCompat.suppressesModeSwitch(controller)) {
                return;
            }
        }
        try {
            apply(buffer, state, context);
        } catch (RuntimeException | Error ignored) {}
    }

    private static void apply(MEPatternBufferPartMachineBase buffer, State state, Context context) {
        List<GTRecipeType> types = context.types();
        String current = buffer.getCustomName();
        if (!state.lockedName.isEmpty() && !state.playerLocked && isModeDisplayNameOfHost(state.lockedName, types)) {
            state.lockedName = "";
            state.observedName = current;
            buffer.markDirty();
        }
        if (state.observedName != null && isFallbackNameOfHost(state.observedName, types)) {
            state.observedName = "";
        }
        if (!state.lockedName.isEmpty() && !state.playerLocked && isFallbackNameOfHost(state.lockedName, types)) {
            state.lockedName = "";
            state.playerLocked = false;
            buffer.markDirty();
        }
        if (!state.modeNames.isEmpty() && state.modeNames.values().removeIf(n -> isFallbackNameOfHost(n, types))) {
            buffer.markDirty();
        }
        if (isFallbackNameOfHost(current, types)) {
            current = "";
        }
        if (
            state.observedName != null && !state.observedName.isEmpty() && current != null && !current.isEmpty() &&
                !current.equals(state.observedName) && !isPlaceholder(current) &&
                !isModeDisplayNameOfHost(current, types)
        ) {
            state.lockedName = current;
            state.playerLocked = false;
            if (state.appliedModeKey != null) {
                state.modeNames.put(state.appliedModeKey, current);
            }
            buffer.markDirty();
        }
        // ② 总开关关掉 ⇒ 只保留"名字空着才写一次"的最小行为（诊断/回退用，默认开）。
        if (!context.enabled()) {
            if (current == null || current.isEmpty()) {
                int mode = legacyIndex(context, types);
                if (mode >= 0 && mode < types.size()) {
                    String legacyName = displayName(types.get(mode));
                    if (legacyName != null) {
                        buffer.setCustomName(legacyName);
                    }
                }
            }
            state.observedName = buffer.getCustomName();
            return;
        }
        if (context.boundPending()) {
            state.observedName = current;
            return;
        }
        int mode = indexOfMode(context, types);
        IRecipeLogicMachine controller = context.controller();
        boolean movedToAnotherController = controller != null && state.lastController != null &&
            state.lastController != controller;
        state.lastController = controller;
        String key = mode < 0 ? null : modeKey(types.get(mode));
        if (key == null) {
            state.observedName = current;
            return;
        }
        if (!state.lockedName.isEmpty()) {
            if (current == null || current.isEmpty()) {
                buffer.setCustomName(state.lockedName);
                state.observedName = state.lockedName;
            } else {
                state.observedName = current;
            }
            state.appliedModeKey = key;
            return;
        }
        String target = state.modeNames.get(key);
        if (target == null || target.isEmpty()) {
            if (
                !context.bound() && current != null && !current.isEmpty() && !movedToAnotherController &&
                    !isPlaceholder(current)
            ) {
                state.observedName = current;
                state.appliedModeKey = key;
                return;
            }
            // 通用厂：身份由结构里塞入的机器决定 ⇒ 塞入机器不支持本总成的模式时保持原名。
            MetaMachine inserted = findInsertedMachine(buffer, controller);
            if (inserted != null && !insertedSupportsType(inserted, types.get(mode))) {
                state.observedName = current;
                return;
            }
            String display = displayName(types.get(mode));
            if (display == null) {
                state.observedName = current;
                return;
            }
            target = display;
            state.modeNames.put(key, target);
            buffer.markDirty();
        }
        // ⑥ 幂等写：值已经对了就一个 setter 都不调（也就不会每 tick 刷脏）。
        if (!target.equals(current)) {
            buffer.setCustomName(target);
            state.lastAutomaticName = target;
            buffer.markDirty();
        }
        state.observedName = target;
        state.appliedModeKey = key;
    }

    public static void onManualRename(
        MEPatternBufferPartMachineBase buffer, State state, Context context, String name
    ) {
        if (name == null) {
            return;
        }
        if (!buffer.isRemote()) {
            state.lockedName = name;
            state.playerLocked = true;
            String key = state.appliedModeKey;
            if (key == null) {
                int mode = indexOfMode(context, context.types());
                key = mode < 0 ? null : modeKey(context.types().get(mode));
            }
            if (key != null) {
                state.modeNames.put(key, name);
            }
            buffer.markDirty();
        }
        buffer.setCustomName(name);
        state.observedName = name;
    }

    public static void adoptPlayerName(
        MEPatternBufferPartMachineBase buffer, State state, String name
    ) {
        if (name == null || name.isEmpty()) {
            return;
        }
        if (!buffer.isRemote()) {
            state.lockedName = name;
            state.playerLocked = true;
            buffer.markDirty();
        }
        buffer.setCustomName(name);
        state.observedName = name;
    }

    private static int indexOfMode(Context context, List<GTRecipeType> types) {
        int size = types.size();
        if (size <= 0) {
            return -1;
        }
        int boundIndex = context.boundIndex();
        if (context.bound() && boundIndex >= 0 && boundIndex < size) {
            return boundIndex;
        }
        IRecipeLogicMachine controller = context.controller();
        if (controller != null) {
            int live = controller.getActiveRecipeType();
            if (live >= 0 && live < size) {
                return live;
            }
        }
        int hint = context.hint();
        if (hint >= 0 && hint < size) {
            return hint;
        }
        if (boundIndex >= 0 && boundIndex < size) {
            return boundIndex;
        }
        return -1;
    }

    private static int legacyIndex(Context context, List<GTRecipeType> types) {
        int size = types.size();
        if (size <= 0) {
            return -1;
        }
        if (context.boundIndex() >= 0 && context.boundIndex() < size) {
            return context.boundIndex();
        }
        if (context.hint() >= 0 && context.hint() < size) {
            return context.hint();
        }
        IRecipeLogicMachine controller = context.controller();
        if (controller != null) {
            int live = controller.getActiveRecipeType();
            if (live >= 0 && live < size) {
                return live;
            }
        }
        return 0;
    }

    private static String modeKey(GTRecipeType type) {
        return type == null || type.registryName == null ? null : type.registryName.toString();
    }

    public static String displayName(GTRecipeType type) {
        if (type == null || type.registryName == null) {
            return null;
        }
        String path = type.registryName.getPath();
        if ("circuit_assembly".equals(path) || "circuit_assembler".equals(path)) {
            return "电路组装";
        }
        if ("disposable_tool_printing".equals(path)) {
            return "3D打印：一次性工具";
        }
        try {
            String key = type.registryName.toLanguageKey();
            String translated = Component.translatable(key).getString();
            if (translated != null && !translated.isEmpty() && !translated.equals(key)) {
                return translated;
            }
            String blockKey = "block." + type.registryName.getNamespace() + "." + path;
            String blockTranslated = Component.translatable(blockKey).getString();
            if (blockTranslated != null && !blockTranslated.isEmpty() && !blockTranslated.equals(blockKey)) {
                return blockTranslated;
            }
        } catch (RuntimeException ignored) {}
        String namespace = type.registryName.getNamespace();
        String fromMods = ModLangIndex.lookup(namespace, type.registryName.toLanguageKey());
        if (fromMods != null) {
            return fromMods;
        }
        String fromBlockLang = ModLangIndex.lookup(namespace, "block." + namespace + "." + path);
        if (fromBlockLang != null) {
            return fromBlockLang;
        }
        return null;
    }

    public static boolean isPlaceholder(String name) {
        return name != null && UPSTREAM_FALLBACK.equals(name);
    }

    private static boolean isModeDisplayNameOfHost(String name, List<GTRecipeType> types) {
        if (name == null || name.isEmpty() || types == null) {
            return false;
        }
        for (GTRecipeType type : types) {
            String display = displayName(type);
            if (display != null && !display.isEmpty() && name.equals(display)) {
                return true;
            }
        }
        return false;
    }

    private static boolean isFallbackNameOfHost(String name, List<GTRecipeType> types) {
        if (name == null || name.isEmpty() || types == null) {
            return false;
        }
        for (GTRecipeType type : types) {
            if (type == null || type.registryName == null) {
                continue;
            }
            var id = type.registryName;
            if (name.equals(id.getPath()) || name.equals(id.toString()) || name.equals(id.toLanguageKey())) {
                return true;
            }
        }
        return false;
    }

    private static MetaMachine findInsertedMachine(
        MEPatternBufferPartMachineBase buffer, IRecipeLogicMachine controller
    ) {
        try {
            if (!(controller instanceof IMultiController multiController)) {
                return null;
            }
            var state = multiController.getMultiblockState();
            if (state == null || state.cache == null || state.world == null) {
                return null;
            }
            var iterator = state.cache.longIterator();
            while (iterator.hasNext()) {
                MetaMachine candidate = MetaMachine.getMachine(state.world, BlockPos.of(iterator.nextLong()));
                if (candidate == null || candidate == buffer) {
                    continue;
                }
                if (candidate instanceof IMultiPart) {
                    continue;
                }
                return candidate;
            }
        } catch (Throwable ignored) {}
        return null;
    }

    private static boolean insertedSupportsType(MetaMachine machine, GTRecipeType type) {
        if (machine == null || type == null) {
            return false;
        }
        try {
            if (machine instanceof IRecipeLogicMachine logic) {
                for (GTRecipeType candidate : logic.getRecipeTypes()) {
                    if (candidate == type) {
                        return true;
                    }
                }
            }
        } catch (Throwable ignored) {}
        return false;
    }
}
