package com.gtlmodular.client.ctm;

import com.gregtechceu.gtceu.api.block.IMachineBlock;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ModelEvent;
import net.minecraftforge.client.event.TextureStitchEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

import com.gtlmodular.GTLModular;
import com.gtlmodular.client.renderer.NacMachineShellRenderer;
import com.gtlmodular.common.data.NanochipBlocks;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Supplier;

@Mod.EventBusSubscriber(
    modid = GTLModular.MOD_ID,
    bus = Mod.EventBusSubscriber.Bus.MOD,
    value = Dist.CLIENT
)
public final class CtmClientSetup {

    private static final Map<String, Target> TARGETS = new LinkedHashMap<>();

    static {
        TARGETS.put(
            "nanochip_mesh_interface_casing",
            new Target(
                "block/casings/ctm/nanochip_mesh_interface_casing",
                false,
                () -> NanochipBlocks.MESH_INTERFACE_CASING.get()
            )
        );
    }

    private static final List<ConnectedCtmBakedModel> WRAPPED = new CopyOnWriteArrayList<>();
    private static final List<LayeredCtmBakedModel> LAYERED = new CopyOnWriteArrayList<>();
    private static final List<MachineCtmBakedModel> MACHINES = new CopyOnWriteArrayList<>();
    private static volatile boolean loggedReady;
    private static volatile int notReadyLogged;

    private static int foreignEntries;
    private static int foreignBlocks;
    private static int foreignInstances;
    private static boolean foreignFallback;

    private static final int MAX_DESCRIBED_MACHINES = 12;

    public static final boolean MACHINE_HULL_CTM = false;

    private CtmClientSetup() {}

    private record Target(
        String spritePrefix, boolean compact, String litSpritePrefix, Supplier<Block> block
    ) {

        Target(String spritePrefix, boolean compact, Supplier<Block> block) {
            this(spritePrefix, compact, null, block);
        }
    }

    private static Set<ResourceLocation> planForeignHulls(
        Map<ResourceLocation, BakedModel> models
    ) {
        foreignEntries = 0;
        foreignBlocks = 0;
        foreignInstances = 0;
        foreignFallback = false;
        if (!MACHINE_HULL_CTM) {
            return Set.of();
        }
        Set<ResourceLocation> accepted = new LinkedHashSet<>();
        Set<Block> blocks = new HashSet<>();
        int instances = 0;
        for (Map.Entry<ResourceLocation, BakedModel> entry : models.entrySet()) {
            ResourceLocation key = entry.getKey();
            if (TARGETS.get(key.getPath()) != null) {
                continue;
            }
            if (
                GTLModular.MOD_ID.equals(key.getNamespace()) && CtmHullGroup.machineHullIdSet().contains(key.getPath())
            ) {
                continue;
            }
            BakedModel delegate = entry.getValue();
            if (
                delegate instanceof MachineCtmBakedModel || delegate instanceof ConnectedCtmBakedModel ||
                    delegate instanceof LayeredCtmBakedModel
            ) {
                continue;
            }
            Block block = ForgeRegistries.BLOCKS.getValue(key);
            if (block == null || !(block instanceof IMachineBlock)) {
                continue;
            }
            accepted.add(key);
            blocks.add(block);
            if (MachineCtmBakedModel.planOnce(delegate, block)) {
                instances++;
            }
        }
        foreignEntries = accepted.size();
        foreignBlocks = blocks.size();
        foreignInstances = instances;
        if (instances > MachineCtmBakedModel.MAX_FOREIGN_WRAPPERS) {
            foreignFallback = true;

            MachineCtmBakedModel.clearReuse();
            return Set.of();
        }
        return accepted;
    }

    @SubscribeEvent
    public static void onModifyBakingResult(ModelEvent.ModifyBakingResult event) {
        WRAPPED.clear();
        LAYERED.clear();
        MACHINES.clear();
        loggedReady = false;
        notReadyLogged = 0;
        MachineCtmBakedModel.invalidateSharedVariants();
        MachineCtmBakedModel.clearReuse();
        NacSlotIndex.reset();
        NacMachineShellRenderer.reset();
        // 否则会出现"自己换了 sprite、邻居不认它"的单侧连接（外观 = 连了一半的缝）。
        String hullMismatch = CtmHullGroup.hullViewMismatch();
        if (hullMismatch != null) {
            GTLModular.LOGGER.error(
                "[gtlmodular] CTM: 机器外壳白名单的两个视图不一致：{} —— 这会造成" +
                    "「自己换了 sprite、邻居不认它」的单侧连接；请检查 CtmHullGroup.MACHINE_HULL_IDS 与注册处。",
                hullMismatch
            );
        }
        ConnectedCtmBakedModel.lazyResolver = model -> resolveAll();
        if (MACHINE_HULL_CTM) {
            MachineCtmBakedModel.lazyResolver = CtmClientSetup::resolveAll;
        } else {
            MachineCtmBakedModel.lazyResolver = null;
        }
        Map<ResourceLocation, BakedModel> models = event.getModels();
        Set<ResourceLocation> foreignHullKeys = planForeignHulls(models);
        int wrapped = 0;
        int layeredCount = 0;
        int machines = 0;
        int machineEntries = 0;
        for (Map.Entry<ResourceLocation, BakedModel> entry : new ArrayList<>(models.entrySet())) {
            ResourceLocation key = entry.getKey();
            boolean whitelistedHull = GTLModular.MOD_ID.equals(key.getNamespace()) &&
                CtmHullGroup.machineHullIdSet().contains(key.getPath());
            boolean foreignHull = foreignHullKeys.contains(key);
            if (!GTLModular.MOD_ID.equals(key.getNamespace()) && !foreignHull) {
                continue;
            }
            boolean machineHull = MACHINE_HULL_CTM && TARGETS.get(key.getPath()) == null &&
                (whitelistedHull || foreignHull);
            if (machineHull) {
                if (!(entry.getValue() instanceof MachineCtmBakedModel)) {
                    Block machineBlock = ForgeRegistries.BLOCKS.getValue(
                        new ResourceLocation(key.getNamespace(), key.getPath())
                    );
                    if (machineBlock != null) {
                        MachineCtmBakedModel reused = MachineCtmBakedModel.reuseOf(entry.getValue(), machineBlock);
                        MachineCtmBakedModel model = reused;
                        if (model == null) {
                            model = new MachineCtmBakedModel(entry.getValue(), machineBlock);
                            MACHINES.add(model);
                            machines++;
                            MachineCtmBakedModel.bindReuse(entry.getValue(), machineBlock, model);
                        }
                        models.put(key, model);
                        machineEntries++;
                    }
                }
                continue;
            }
            Target target = TARGETS.get(key.getPath());
            if (
                target == null || entry.getValue() instanceof ConnectedCtmBakedModel ||
                    entry.getValue() instanceof LayeredCtmBakedModel
            ) {
                continue;
            }
            Block block = target.block().get();
            if (block == null) {
                continue;
            }
            BlockState frameState = block.defaultBlockState();
            LayeredCtmBakedModel layered = target.litSpritePrefix() == null ? null : LayeredCtmBakedModel.tryCreate(
                entry.getValue(),
                block,
                List.of(target.spritePrefix(), target.litSpritePrefix()),
                frameState
            );
            if (layered != null) {
                models.put(key, layered);
                LAYERED.add(layered);
                layeredCount++;
            } else {
                ConnectedCtmBakedModel model = new ConnectedCtmBakedModel(
                    entry.getValue(),
                    block,
                    target.spritePrefix(),
                    target.compact(),
                    frameState,
                    CtmHullGroup.MESH_CASING_ID.equals(key.getPath())
                );
                models.put(key, model);
                WRAPPED.add(model);
            }
            wrapped++;
        }
        // 所以这里必须精确相等；不等就说明有人把包装实例加到了别处（或 clear 被删掉 ⇒ 线性泄漏）。
        assertTableSize("WRAPPED", WRAPPED.size(), wrapped - layeredCount);
        assertTableSize("LAYERED", LAYERED.size(), layeredCount);
        assertTableSize("MACHINES", MACHINES.size(), machines);
        if (wrapped == 0 && machines == 0) {

        } else {

            // 以及"别的 mod 的仓"这一路到底进来了多少、有没有触发硬上限回退。

        }
        resolveAll();
    }

    private static void assertTableSize(String name, int actual, int expected) {
        if (actual != expected) {
            GTLModular.LOGGER.error(
                "[gtlmodular] CTM: 内部不一致 —— {} 表里有 {} 条，本轮只包装了 {} 条" + "（要么重载没清空（线性泄漏），要么有别的代码往表里加）；功能仍可用但请回传这条日志。",
                name,
                actual,
                expected
            );
        }
    }

    @SubscribeEvent
    public static void onBakingCompleted(ModelEvent.BakingCompleted event) {
        resolveAll();
    }

    @SubscribeEvent
    public static void onTextureStitch(TextureStitchEvent.Post event) {
        if (!InventoryMenu.BLOCK_ATLAS.equals(event.getAtlas().location())) {
            return;
        }
        resolveAll();
    }

    private static void resolveAll() {
        if (WRAPPED.isEmpty() && LAYERED.isEmpty() && MACHINES.isEmpty()) {
            return;
        }
        var atlas = Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS);
        int ready = 0;
        int missing = 0;
        int total = WRAPPED.size() + LAYERED.size() + MACHINES.size();
        for (ConnectedCtmBakedModel model : WRAPPED) {
            if (model.resolve(atlas, model.block().defaultBlockState())) {
                ready++;
            }
            missing += model.missedSprites();
        }
        for (LayeredCtmBakedModel model : LAYERED) {
            if (model.resolve(atlas, model.block().defaultBlockState())) {
                ready++;
            }
            missing += model.missedSprites();
        }
        for (MachineCtmBakedModel model : MACHINES) {
            if (model.resolve(atlas)) {
                ready++;
            }
            missing += model.missedSprites();
        }
        if (ready == total) {
            if (!loggedReady) {
                loggedReady = true;
            }
            return;
        }
        int attempts = ++notReadyLogged;
        if (attempts <= 3 || attempts % 10 == 0) {}
    }

    private static String spriteNamespaceOfFirst() {
        if (!WRAPPED.isEmpty()) {
            return WRAPPED.get(0).spriteNamespace();
        }
        if (!LAYERED.isEmpty()) {
            return LAYERED.get(0).spriteNamespace();
        }
        return GTLModular.MOD_ID;
    }

    private static String describe() {
        StringBuilder sb = new StringBuilder();
        for (ConnectedCtmBakedModel model : WRAPPED) {
            ConnectedCtmBakedModel.Dump d = model.describe();
            if (sb.length() > 0) {
                sb.append('；');
            }
            sb.append(d.spritePrefix())
                .append(" × ")
                .append(d.variantCount())
                .append(d.frameComplete() ? "（面内坐标帧 OK）" : "（面内坐标帧未知 ⇒ 回退第 0 格）");
        }
        for (LayeredCtmBakedModel model : LAYERED) {
            if (sb.length() > 0) {
                sb.append('；');
            }
            sb.append('[').append(model.layerCount()).append(" 层] ").append(model.summary());
        }
        if (!MACHINES.isEmpty()) {
            if (sb.length() > 0) {
                sb.append('；');
            }
            // MAX_DESCRIBED_MACHINES 台，其余只报数量（否则这一行能长到几 KB）。
            Set<String> shown = new LinkedHashSet<>();
            for (MachineCtmBakedModel model : MACHINES) {
                if (shown.size() >= MAX_DESCRIBED_MACHINES) {
                    break;
                }
                if (shown.add(model.block().getDescriptionId())) {
                    sb.append("[机器] ")
                        .append(model.block().getName().getString())
                        .append(' ')
                        .append(model.summary())
                        .append(' ');
                }
            }
            sb.append("（共 ").append(MACHINES.size()).append(" 个包装实例");
            if (MACHINES.size() > shown.size()) {
                sb.append("，日志只列前 ").append(shown.size()).append(" 台");
            }
            sb.append("）");
        }
        return sb.toString();
    }
}
