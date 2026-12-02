package com.gtlmodular.common.machine.nanochip;

import com.gregtechceu.gtceu.api.recipe.GTRecipeType;

import com.gtlmodular.common.data.nanochip.NanochipRecipeTypes;

import java.util.Locale;

public enum NanochipModuleKind {

    ASSEMBLY_MATRIX(
        "nanochip_assembly_matrix",
        "ASSEMBLY_MATRIX",
        "纳米芯片组装矩阵",
        "Nanochip Assembly Matrix",
        NanochipRecipeTypes.ASSEMBLY_MATRIX,
        1.0D,
        1.0D,
        1.0D,
        true,
        null,
        null,
        0,
        "组装电路；解锁全流程档（无限并行 + 配方时长下限 5 秒）"
    ),

    SMD_PROCESSOR(
        "nanochip_smd_processor",
        "SMD_PROCESSOR",
        "元件预处理装置",
        "Part Preparation Apparatus",
        NanochipRecipeTypes.SMD_PROCESSOR,
        0.95D,
        1.0D,
        1.0D,
        false,
        null,
        null,
        0,
        "精炼元件；每台为复合体减免 5% 能耗"
    ),

    BOARD_PROCESSOR(
        "nanochip_board_processor",
        "BOARD_PROCESSOR",
        "全板浸没设备",
        "Full-Board Immersion Device",
        NanochipRecipeTypes.BOARD_PROCESSOR,
        0.90D,
        1.0D,
        1.0D,
        false,
        null,
        "gtceu:grade_1_purified_water",
        100,
        "精炼电路板；每台减免 10% 能耗；持续消耗净化水，杂质影响耗电"
    ),

    ETCHING_ARRAY(
        "nanochip_etching_array",
        "ETCHING_ARRAY",
        "超高能蚀刻阵列",
        "Ultra-high Energy Etching Array",
        NanochipRecipeTypes.ETCHING_ARRAY,
        1.0D,
        0.95D,
        1.0D,
        false,
        null,
        null,
        0,
        "蚀刻晶体芯片；每台缩短 5% 时长；晶体电路满校准后激光源仓额外生效"
    ),

    CUTTING_CHAMBER(
        "nanochip_cutting_chamber",
        "CUTTING_CHAMBER",
        "纳米精度切割仓",
        "Nanoprecision Cutting Chamber",
        NanochipRecipeTypes.CUTTING_CHAMBER,
        1.0D,
        0.95D,
        1.0D,
        false,
        null,
        null,
        0,
        "切割芯片/螺栓/板材/框架；每台缩短 5% 时长"
    ),

    WIRE_TRACER(
        "nanochip_wire_tracer",
        "WIRE_TRACER",
        "纳米精度导线追踪器",
        "Nanoprecision Wire Tracer",
        NanochipRecipeTypes.WIRE_TRACER,
        0.95D,
        1.0D,
        1.0D,
        false,
        null,
        null,
        0,
        "为 NAC 减免 5% 能耗"
    ),

    SUPERCONDUCTOR_SPLITTER(
        "nanochip_superconductor_splitter",
        "SUPERCONDUCTOR_SPLITTER",
        "超导线束分离器",
        "Superconductive Strand Splitter",
        NanochipRecipeTypes.SUPERCONDUCTOR_SPLITTER,
        1.0D,
        0.90D,
        1.0D,
        false,
        null,
        "gtceu:super_coolant",
        1000,
        "为 NAC 缩短 10% 时长；需持续供给 1000 mB/s 超级冷却液（NH 原文 Materials.SuperCoolant）"
    ),

    OPTICAL_ORGANIZER(
        "nanochip_optical_organizer",
        "OPTICAL_ORGANIZER",
        "光学优化组织器",
        "Optically Optimized Organizer",
        NanochipRecipeTypes.OPTICAL_ORGANIZER,
        0.90D,
        0.90D,
        1.0D,
        false,
        null,
        "gtceu:grade_1_purified_water",
        100,
        "整理光学芯片；每台减免 10% 能耗并缩短 10% 时长；净化水等级越高加成越大，光学满校准后翻倍"
    ),

    EXOTIC_ORGANIZER(
        "nanochip_exotic_organizer",
        "EXOTIC_ORGANIZER",
        "奇异优化组织器",
        "Exotically Optimized Organizer",
        NanochipRecipeTypes.EXOTIC_ORGANIZER,
        0.90D,
        0.90D,
        1.0D,
        false,
        null,
        "gtceu:grade_1_purified_water",
        100,
        "整理奇异芯片；每台减免 10% 能耗并缩短 10% 时长；净化水等级越高加成越大"
    ),

    COSMIC_ORGANIZER(
        "nanochip_cosmic_organizer",
        "COSMIC_ORGANIZER",
        "寰宇优化组织器",
        "Cosmically Optimized Organizer",
        NanochipRecipeTypes.COSMIC_ORGANIZER,
        0.90D,
        0.90D,
        1.0D,
        false,
        null,
        "gtceu:grade_1_purified_water",
        100,
        "整理寰宇芯片；每台减免 10% 能耗并缩短 10% 时长；净化水等级越高加成越大"
    ),

    SUPRACAUSAL_ORGANIZER(
        "nanochip_supracausal_organizer",
        "SUPRACAUSAL_ORGANIZER",
        "超因果优化组织器",
        "Supracausally Optimized Organizer",
        NanochipRecipeTypes.SUPRACAUSAL_ORGANIZER,
        0.90D,
        0.90D,
        1.0D,
        false,
        null,
        "gtceu:grade_1_purified_water",
        100,
        "整理超因果芯片；每台减免 10% 能耗并缩短 10% 时长；净化水等级越高加成越大"
    ),
    BIOLOGICAL_COORDINATOR(
        "nanochip_biological_coordinator",
        "BIOLOGICAL_COORDINATION",
        "加速生物调谐器",
        "Accelerated Biological Coordinator",
        NanochipRecipeTypes.BIOLOGICAL_COORDINATOR,
        1.0D,
        0.90D,
        1.0D,
        false,
        new NanochipCalibration.Family[] {
            NanochipCalibration.Family.WETWARE, NanochipCalibration.Family.BIOWARE
        },
        "gtceu:raw_growth_medium",
        100,
        "调谐生物/湿件核心件；湿件与生物电路缩短 10% 时长；耗生长培养基，满校准后免耗"
    ),

    ENCASEMENT_WRAPPER(
        "nanochip_encasement_wrapper",
        "ENCASEMENT_WRAPPER",
        "纳米封装卷绕器",
        "Nanometer Encasement Wrapper",
        NanochipRecipeTypes.ENCASEMENT_WRAPPER,
        1.0D,
        1.0D,
        4.0D,
        false,
        null,
        null,
        0,
        "卷绕封装件（框架盒/箔材/主板外壳/热超导体）；每台提供 4 倍并行"
    ),

    SPLITTER(
        "nanochip_splitter",
        "SPLITTER",
        "纳米组件分流器",
        "Nanopart Splitter",
        NanochipRecipeTypes.SPLITTER_SCHEDULE,
        1.0D,
        1.0D,
        2.0D,
        false,
        null,
        null,
        0,
        "不加工，只调度：每 20 tick 按规则把虚拟件在颜色通道间搬运；每台提供 2 倍并行"
    );

    private final String machineId;

    private final String overlayPrefix;

    private final String nameZh;
    private final String nameEn;
    private final GTRecipeType recipeType;
    private final double euFactor;
    private final double durationFactor;
    private final double parallelFactor;
    private final boolean unlocksFullMode;
    private final NanochipCalibration.Family[] familyFilter;
    private final String upkeepFluidId;
    private final int upkeepMbPerSecond;
    private final String mechanicZh;

    NanochipModuleKind(
        String machineId,
        String overlayPrefix,
        String nameZh,
        String nameEn,
        GTRecipeType recipeType,
        double euFactor,
        double durationFactor,
        double parallelFactor,
        boolean unlocksFullMode,
        NanochipCalibration.Family[] familyFilter,
        String upkeepFluidId,
        int upkeepMbPerSecond,
        String mechanicZh
    ) {
        this.machineId = machineId;
        this.overlayPrefix = overlayPrefix;
        // 由它推出的贴图目录名必须 == machineId。
        String expectDir = overlayDirOf(overlayPrefix);
        if (!expectDir.equals(machineId)) {
            throw new IllegalStateException(
                "NanochipModuleKind." + name() + ": NH 图标集名前缀 " + overlayPrefix + " 推出的贴图目录是 " + expectDir +
                    "，而 machineId 声明为 " + machineId + " —— 两者必须一致（要加例外请改 overlayDirOf(String) 并同步注释与贴图目录）"
            );
        }
        this.nameZh = nameZh;
        this.nameEn = nameEn;
        this.recipeType = recipeType;
        this.euFactor = euFactor;
        this.durationFactor = durationFactor;
        this.parallelFactor = parallelFactor;
        this.unlocksFullMode = unlocksFullMode;
        this.familyFilter = familyFilter;
        this.upkeepFluidId = upkeepFluidId;
        this.upkeepMbPerSecond = upkeepMbPerSecond;
        this.mechanicZh = mechanicZh;
    }

    public String machineId() {
        return machineId;
    }

    public int maxRecipeTicks() {
        return switch (this) {
            case SMD_PROCESSOR -> 100;
            case OPTICAL_ORGANIZER, WIRE_TRACER, EXOTIC_ORGANIZER, COSMIC_ORGANIZER, SUPRACAUSAL_ORGANIZER -> 200;
            case BOARD_PROCESSOR, ENCASEMENT_WRAPPER, SUPERCONDUCTOR_SPLITTER, ETCHING_ARRAY -> 400;
            case BIOLOGICAL_COORDINATOR -> 600;
            case CUTTING_CHAMBER -> 800;
            case ASSEMBLY_MATRIX -> 10000;
            case SPLITTER -> 100;
        };
    }

    public String overlayPrefix() {
        return overlayPrefix;
    }

    private static String overlayDirOf(String overlayPrefix) {
        if ("BIOLOGICAL_COORDINATION".equals(overlayPrefix)) {
            return "nanochip_biological_coordinator";
        }
        return "nanochip_" + overlayPrefix.toLowerCase(Locale.ROOT);
    }

    public String nameZh() {
        return nameZh;
    }

    public String nameEn() {
        return nameEn;
    }

    public GTRecipeType recipeType() {
        return recipeType;
    }

    public double euFactor() {
        return euFactor;
    }

    public double durationFactor() {
        return durationFactor;
    }

    public double parallelFactor() {
        return parallelFactor;
    }

    public boolean unlocksFullMode() {
        return unlocksFullMode;
    }

    public boolean appliesTo(NanochipCalibration.Family family) {
        if (familyFilter == null || family == null) {
            return true;
        }
        for (NanochipCalibration.Family f : familyFilter) {
            if (f == family) {
                return true;
            }
        }
        return false;
    }

    public boolean isRouter() {
        return this == SPLITTER;
    }

    public boolean isWaterScaledOrganizer() {
        return organizerFamily() != null;
    }

    public NanochipCalibration.Family organizerFamily() {
        return switch (this) {
            case OPTICAL_ORGANIZER -> NanochipCalibration.Family.OPTICAL;
            case EXOTIC_ORGANIZER -> NanochipCalibration.Family.EXOTIC;
            case COSMIC_ORGANIZER -> NanochipCalibration.Family.COSMIC;
            case SUPRACAUSAL_ORGANIZER -> NanochipCalibration.Family.TEMPORAL;
            default -> null;
        };
    }

    public String upkeepFluidId() {
        return upkeepFluidId;
    }

    public int upkeepMbPerSecond() {
        return upkeepMbPerSecond;
    }

    public boolean hasUpkeep() {
        return upkeepFluidId != null && !upkeepFluidId.isBlank() && upkeepMbPerSecond > 0;
    }

    public String mechanicZh() {
        return mechanicZh;
    }

    public String langKey(String suffix) {
        return "gtlmodular.nanochip.module." + machineId + "." + suffix;
    }

    public static NanochipModuleKind byMachineId(String id) {
        if (id == null) {
            return null;
        }
        String key = id.toLowerCase(Locale.ROOT);
        int colon = key.indexOf(':');
        if (colon >= 0) {
            key = key.substring(colon + 1);
        }
        for (NanochipModuleKind kind : values()) {
            if (kind.machineId.equals(key)) {
                return kind;
            }
        }
        return null;
    }
}
