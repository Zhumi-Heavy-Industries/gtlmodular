package com.gtlmodular.common.data.nanochip;

import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.data.RotationState;
import com.gregtechceu.gtceu.api.machine.MachineDefinition;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.machine.MultiblockMachineDefinition;
import com.gregtechceu.gtceu.api.machine.multiblock.PartAbility;
import com.gregtechceu.gtceu.api.registry.registrate.GTRegistrate;
import com.gregtechceu.gtceu.client.renderer.machine.OverlayTieredActiveMachineRenderer;

import net.minecraft.ChatFormatting;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.resources.model.ModelState;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;

import com.gtlmodular.GTLModular;
import com.gtlmodular.client.renderer.NanochipPipeRenderer;
import com.gtlmodular.common.data.GTLModularMachines;
import com.gtlmodular.common.data.NanochipBlocks;
import com.gtlmodular.common.machine.nanochip.NanochipAssemblyComplexMachine;
import com.gtlmodular.common.machine.nanochip.NanochipModuleKind;
import com.gtlmodular.common.machine.nanochip.NanochipModuleMachine;
import com.gtlmodular.common.machine.nanochip.NanochipModuleUpkeep;
import com.gtlmodular.common.machine.nanochip.NanochipPipeMachine;
import com.gtlmodular.common.machine.nanochip.NanochipReceiverAssemblyMachine;
import com.gtlmodular.common.machine.nanochip.NanochipSenderAssemblyMachine;
import com.gtlmodular.common.machine.nanochip.NanochipVacuumHatchMachine;
import com.lowdragmc.lowdraglib.client.renderer.impl.IModelRenderer;
import com.tterrag.registrate.util.entry.RegistryEntry;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class NanochipMachines {

    private NanochipMachines() {}

    private static boolean initialized;

    public static MultiblockMachineDefinition NANOCHIP_ASSEMBLY_COMPLEX;

    public static final Map<NanochipModuleKind, MultiblockMachineDefinition> NANOCHIP_MODULES = new LinkedHashMap<>();

    public static MachineDefinition VACUUM_INPUT_HATCH;

    public static MachineDefinition VACUUM_OUTPUT_HATCH;

    public static MachineDefinition VACUUM_PIPE;

    public static MachineDefinition RECEIVER_ASSEMBLY;

    public static MachineDefinition SENDER_ASSEMBLY;

    public static final int VACUUM_HATCH_TIER = 11;

    private static final ResourceLocation CASING_TEX = new ResourceLocation(
        GTLModular.MOD_ID, "block/casings/nanochip_mesh_interface_casing"
    );

    private static final ResourceLocation MODULE_CASING_TEX = new ResourceLocation(
        GTLModular.MOD_ID, "block/casings/nanochip_mesh_interface_casing"
    );
    private static final ResourceLocation OVERLAY_TEX = new ResourceLocation(
        GTLModular.MOD_ID, "block/multiblock/nanochip_assembly_complex"
    );

    private static ResourceLocation moduleOverlayTex(NanochipModuleKind kind) {
        return new ResourceLocation(GTLModular.MOD_ID, "block/multiblock/" + kind.machineId());
    }

    public static void register() {
        if (initialized) {
            return;
        }
        initialized = true;
        registerComplex();
        registerModules();
        registerVacuumHatches();
        registerVacuumPipe();
        registerPortAssemblies();
        for (
            String id : new String[] {
                "nanochip_vacuum_input_hatch",
                "nanochip_vacuum_output_hatch",
                "nanochip_vacuum_pipe",
                "nanochip_receiver_assembly",
                "nanochip_sender_assembly"
            }
        ) {
            hideFromCreativeTab(id);
        }
    }

    public static final class VacuumHatchRenderer extends OverlayTieredActiveMachineRenderer {

        private static final ResourceLocation HATCH_CASING_TEX = new ResourceLocation(
            GTLModular.MOD_ID, "block/casings/nanochip_mesh_interface_casing"
        );

        public VacuumHatchRenderer(
            int tier,
            ResourceLocation idleModel,
            ResourceLocation activeModel
        ) {
            super(tier, idleModel, activeModel);
            Map<String, ResourceLocation> hull = new HashMap<>();
            hull.put("bottom", HATCH_CASING_TEX);
            hull.put("top", HATCH_CASING_TEX);
            hull.put("side", HATCH_CASING_TEX);
            setTextureOverride(hull);
        }

        @Override
        public void renderMachine(
            List<BakedQuad> quads,
            MachineDefinition definition,
            MetaMachine machine,
            Direction frontFacing,
            Direction side,
            RandomSource rand,
            Direction modelFacing,
            ModelState modelState
        ) {
            if (!(machine instanceof NanochipVacuumHatchMachine hatch)) {
                super.renderMachine(
                    quads,
                    definition,
                    machine,
                    frontFacing,
                    side,
                    rand,
                    modelFacing,
                    modelState
                );
                return;
            }
            IModelRenderer chosen = hatch.isVacuumWorking() ? this.activeOverlayModel : this.overlayModel;
            IModelRenderer savedIdle = this.overlayModel;
            IModelRenderer savedActive = this.activeOverlayModel;
            this.overlayModel = chosen;
            this.activeOverlayModel = chosen;
            try {
                super.renderMachine(
                    quads,
                    definition,
                    machine,
                    frontFacing,
                    side,
                    rand,
                    modelFacing,
                    modelState
                );
            } finally {
                this.overlayModel = savedIdle;
                this.activeOverlayModel = savedActive;
            }
        }
    }

    private static void registerVacuumHatches() {
        int tier = VACUUM_HATCH_TIER;
        // —— 就是"机壳贴图 × 染料 RGBA"（已核对 Textures$BlockIcons 静态初始化字节码），
        VACUUM_INPUT_HATCH = GTLModularMachines.REGISTRATE
            .machine(
                "nanochip_vacuum_input_hatch",
                holder -> new NanochipVacuumHatchMachine(holder, tier, IO.IN)
            )
            .rotationState(RotationState.ALL)
            .abilities(PartAbility.IMPORT_ITEMS)
            .tier(tier)
            .renderer(
                () -> new VacuumHatchRenderer(
                    tier,
                    new ResourceLocation(
                        GTLModular.MOD_ID,
                        "block/machine/part/nanochip_vacuum_input"
                    ),
                    new ResourceLocation(
                        GTLModular.MOD_ID,
                        "block/machine/part/nanochip_vacuum_input_active"
                    )
                )
            )
            .langValue("真空传送输入端口")
            .tooltips(vacuumHatchTooltips(true))
            .register();

        VACUUM_OUTPUT_HATCH = GTLModularMachines.REGISTRATE
            .machine(
                "nanochip_vacuum_output_hatch",
                holder -> new NanochipVacuumHatchMachine(holder, tier, IO.OUT)
            )
            .rotationState(RotationState.ALL)
            .abilities(PartAbility.EXPORT_ITEMS)
            .tier(tier)
            .renderer(
                () -> new VacuumHatchRenderer(
                    tier,
                    new ResourceLocation(
                        GTLModular.MOD_ID,
                        "block/machine/part/nanochip_vacuum_output"
                    ),
                    new ResourceLocation(
                        GTLModular.MOD_ID,
                        "block/machine/part/nanochip_vacuum_output_active"
                    )
                )
            )
            .langValue("真空传送输出端口")
            .tooltips(vacuumHatchTooltips(false))
            .register();
    }

    private static void registerVacuumPipe() {
        VACUUM_PIPE = GTLModularMachines.REGISTRATE
            .machine("nanochip_vacuum_pipe", NanochipPipeMachine::new)
            .blockProp(p -> p.noOcclusion())
            .rotationState(RotationState.ALL)
            .tier(VACUUM_HATCH_TIER)
            .renderer(
                () -> new NanochipPipeRenderer(
                    new ResourceLocation(
                        GTLModular.MOD_ID,
                        "block/machine/part/vacuum_pipe"
                    )
                )
            )
            .langValue("真空传送管道")
            .tooltips(
                Component.translatable("gtlmodular.nanochip.pipe.tip.1"),
                Component.translatable("gtlmodular.nanochip.pipe.tip.2"),
                Component.translatable("gtlmodular.nanochip.pipe.tip.3"),
                Component.translatable("gtlmodular.nanochip.pipe.tip.4")
            )
            .register();
    }

    private static void registerPortAssemblies() {
        int tier = VACUUM_HATCH_TIER;
        ResourceLocation receiverModel = new ResourceLocation(
            GTLModular.MOD_ID, "block/machine/part/nanochip_receiver_assembly"
        );
        ResourceLocation senderModel = new ResourceLocation(
            GTLModular.MOD_ID, "block/machine/part/nanochip_sender_assembly"
        );

        RECEIVER_ASSEMBLY = GTLModularMachines.REGISTRATE
            .machine(
                "nanochip_receiver_assembly",
                holder -> new NanochipReceiverAssemblyMachine(holder, tier)
            )
            .rotationState(RotationState.ALL)
            .abilities(PartAbility.IMPORT_ITEMS)
            .tier(tier)
            .renderer(() -> new VacuumHatchRenderer(tier, receiverModel, receiverModel))
            .langValue("NAC 收件总成")
            .tooltips(portTooltips(true))
            .register();

        SENDER_ASSEMBLY = GTLModularMachines.REGISTRATE
            .machine(
                "nanochip_sender_assembly",
                holder -> new NanochipSenderAssemblyMachine(holder, tier)
            )
            .rotationState(RotationState.ALL)
            .abilities(PartAbility.EXPORT_ITEMS)
            .tier(tier)
            .renderer(() -> new VacuumHatchRenderer(tier, senderModel, senderModel))
            .langValue("NAC 发件总成")
            .tooltips(portTooltips(false))
            .register();
    }

    private static Component[] portTooltips(boolean receiver) {
        return new Component[] {
            Component.translatable("gtlmodular.nanochip.port.tip.what"),
            Component.translatable("gtlmodular.nanochip.port.tip.channel"),
            Component.translatable("gtlmodular.nanochip.port.tip.color"),
            Component.translatable(
                receiver ? "gtlmodular.nanochip.port.tip.receiver" : "gtlmodular.nanochip.port.tip.sender"
            ),
            Component.translatable("gtlmodular.nanochip.port.tip.flash"),
            Component.translatable("gtlmodular.nanochip.port.tip.p1")
        };
    }

    public static ItemStack machineIconStack(String path) {
        if (path == null) {
            return ItemStack.EMPTY;
        }
        if (NANOCHIP_ASSEMBLY_COMPLEX != null && path.equals(NANOCHIP_ASSEMBLY_COMPLEX.getId().getPath())) {
            return NANOCHIP_ASSEMBLY_COMPLEX.asStack();
        }
        for (MultiblockMachineDefinition def : NANOCHIP_MODULES.values()) {
            if (def != null && path.equals(def.getId().getPath())) {
                return def.asStack();
            }
        }
        return NANOCHIP_ASSEMBLY_COMPLEX == null ? ItemStack.EMPTY : NANOCHIP_ASSEMBLY_COMPLEX.asStack();
    }

    private static Component[] vacuumHatchTooltips(boolean input) {
        // base.1 = Must be %s to work → 必须染色才能工作
        return new Component[] {
            Component.translatable("gtlmodular.nanochip.hatch.tip.paint"),
            Component.translatable("gtlmodular.nanochip.hatch.tip.what"),
            Component.translatable("gtlmodular.nanochip.hatch.tip.channel"),
            Component.translatable(
                input ? "gtlmodular.nanochip.hatch.tip.in" : "gtlmodular.nanochip.hatch.tip.out"
            ),
            Component.translatable("gtlmodular.nanochip.hatch.tip.feed.room"),
            Component.translatable("gtlmodular.nanochip.hatch.tip.feed.module"),
            Component.empty(),
            Component.translatable("gtlmodular.nanochip.hatch.tip.route"),
            Component.translatable("gtlmodular.nanochip.hatch.tip.recolor")
        };
    }

    private static void registerComplex() {
        NANOCHIP_ASSEMBLY_COMPLEX = GTLModularMachines.REGISTRATE
            .multiblock(
                "nanochip_assembly_complex", NanochipAssemblyComplexMachine::new
            )
            .rotationState(RotationState.NON_Y_AXIS)
            .recipeType(NanochipRecipeTypes.ASSEMBLY_COMPLEX)
            .recipeModifier(NanochipAssemblyComplexMachine::nacRecipeModifier)
            .appearanceBlock(() -> NanochipBlocks.MESH_INTERFACE_CASING.get())
            .pattern(NanochipComplexPattern::build)
            .workableCasingRenderer(CASING_TEX, OVERLAY_TEX)
            .langValue("纳米芯片组装复合体")
            .tooltips(
                Component.literal("NAC, 纳米芯片组装复合体").withStyle(ChatFormatting.GOLD),
                Component.translatable("gtlmodular.nanochip.complex.desc"),
                Component.translatable(
                    "gtlmodular.nanochip.complex.structure",
                    NanochipComplexPattern.NAC_W,
                    NanochipComplexPattern.NAC_H,
                    NanochipComplexPattern.NAC_D,
                    NanochipComplexPattern.blockCount()
                )
            )
            .register();
    }

    private static void registerModules() {
        for (NanochipModuleKind kind : NanochipModuleKind.values()) {
            MultiblockMachineDefinition def = GTLModularMachines.REGISTRATE
                .multiblock(
                    kind.machineId(),
                    holder -> new NanochipModuleMachine(holder, kind)
                )
                .rotationState(RotationState.ALL)
                .recipeType(kind.recipeType())
                .recipeModifier(NanochipModuleMachine::moduleFlexibleOverclock)
                .appearanceBlock(() -> NanochipBlocks.MESH_INTERFACE_CASING.get())
                .pattern(NanochipComplexPattern::buildModule)
                .beforeWorking(NanochipModuleUpkeep::onBeforeWorking)
                .onWorking(NanochipModuleUpkeep::onWorking)
                // NH 侧逐个模块类都引用自己那一套 OVERLAY_FRONT_*（字节码见 §75）；
                .workableCasingRenderer(MODULE_CASING_TEX, moduleOverlayTex(kind))
                .langValue(kind.nameZh())
                // 文本放 lang 的 gtnh_tooltip 键里，避免注册期拼字符串。
                .tooltips(Component.translatable(kind.langKey("gtnh_tooltip")))
                .register();
            NANOCHIP_MODULES.put(kind, def);
            if ("nanochip_splitter".equals(kind.machineId())) {
                hideFromCreativeTab(kind.machineId());
            }
        }
    }

    private static void hideFromCreativeTab(String path) {
        GTRegistrate registrate = GTLModularMachines.REGISTRATE;
        for (RegistryEntry<Block> entry : registrate.getAll(Registries.BLOCK)) {
            if (entry.getId().getPath().equals(path)) {
                registrate.setCreativeTab(entry, null);
            }
        }
        for (RegistryEntry<Item> entry : registrate.getAll(Registries.ITEM)) {
            if (entry.getId().getPath().equals(path)) {
                registrate.setCreativeTab(entry, null);
            }
        }
    }
}
