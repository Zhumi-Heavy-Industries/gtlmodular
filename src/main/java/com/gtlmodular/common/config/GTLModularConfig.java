package com.gtlmodular.common.config;

import net.minecraftforge.common.ForgeConfigSpec;

import com.gtlmodular.GTLModular;

import java.util.List;

public final class GTLModularConfig {

    private GTLModularConfig() {}

    private static final ForgeConfigSpec.Builder BUILDER = new ForgeConfigSpec.Builder();

    private static final ForgeConfigSpec.BooleanValue DUAL_FLUID_TAX_ENABLED = BUILDER.comment("M2：熔岩高炉单元双流体税总开关")
        .define("dualFluidTax.enabled", true);

    private static final ForgeConfigSpec.ConfigValue<String> LAVA_FLUID_ID = BUILDER
        .comment("熔岩税流体的注册 id（玩家语境熔岩=原版岩浆）。")
        .define("dualFluidTax.lavaFluidId", "minecraft:lava");

    private static final ForgeConfigSpec.ConfigValue<String> BLAZE_FLUID_ID = BUILDER
        .comment("液态烈焰税流体的注册 id（烈焰高炉同款燃料，材料 blaze 的流体）")
        .define("dualFluidTax.blazeFluidId", "gtceu:blaze");

    private static final ForgeConfigSpec.IntValue IV_BASELINE_MB_PER_SECOND = BUILDER.comment("基准电压下每种流体的消耗量（mB/s）。")
        .defineInRange("dualFluidTax.ivBaselineMbPerSecond", 83, 0, Integer.MAX_VALUE);

    private static final ForgeConfigSpec.DoubleValue PER_TIER_MULTIPLIER = BUILDER.comment("高于 IV 后，每提升一档电压的流体扣量倍率")
        .defineInRange("dualFluidTax.perTierMultiplier", 4.0, 0.0, 1024.0);

    private static final ForgeConfigSpec.IntValue BASELINE_TIER = BUILDER.comment("基准电压档（默认 5 = GTValues.IV）；该档倍率为 1")
        .defineInRange("dualFluidTax.voltageBaselineTier", 5, 0, 30);

    private static final ForgeConfigSpec.BooleanValue ALLOW_BELOW_BASELINE = BUILDER
        .comment("是否允许低于基准电压运行（默认 false：低于 IV 不允许运行）")
        .define("dualFluidTax.allowBelowBaselineTier", false);

    private static final ForgeConfigSpec.IntValue DRAIN_INTERVAL_TICKS = BUILDER.comment("扣税周期（tick）。20 = 每游戏秒扣一次")
        .defineInRange("dualFluidTax.drainIntervalTicks", 20, 1, 1200);

    private static final ForgeConfigSpec.BooleanValue COIL_DISCOUNT_ENABLED = BUILDER.comment("按线圈温度减少耗电。")
        .define("coilDiscount.enabled", true);

    private static final ForgeConfigSpec.IntValue COIL_DISCOUNT_BASE_TEMPERATURE = BUILDER
        .comment("降耗基准温度（K）：等于该温度记第 1 档，倍率 ×1。默认 1800 = 铜镍线圈")
        .defineInRange("coilDiscount.baseTemperature", 1800, 1, Integer.MAX_VALUE);

    private static final ForgeConfigSpec.IntValue COIL_DISCOUNT_TEMPERATURE_PER_LEVEL = BUILDER
        .comment("温度档跨度（K）：每升高该值记 +1 档")
        .defineInRange("coilDiscount.temperaturePerLevel", 1800, 1, Integer.MAX_VALUE);

    private static final ForgeConfigSpec.DoubleValue COIL_DISCOUNT_FACTOR_PER_LEVEL = BUILDER
        .comment("每提高一个温度档，耗电乘以此倍率。")
        .defineInRange("coilDiscount.factorPerLevel", 0.95, 0.01, 1.0);

    private static final ForgeConfigSpec.DoubleValue COIL_DISCOUNT_MIN_FACTOR = BUILDER
        .comment("降耗封顶：EU/t 倍率不低于该值（0.5 = 最多省一半电）")
        .defineInRange("coilDiscount.minFactor", 0.5, 0.01, 1.0);

    private static final ForgeConfigSpec.DoubleValue COIL_DISCOUNT_DURATION_MULTIPLIER = BUILDER.comment("高炉模块的配方耗时倍率。")
        .defineInRange("coilDiscount.durationMultiplier", 0.1, 0.01, 1.0);

    private static final ForgeConfigSpec.DoubleValue STRIPPER_ENERGY_MULTIPLIER = BUILDER
        .comment("猪咪黑奴挖矿机的耗能倍数（总耗能 × 该值；Jade 的『总耗能倍率』读的也是它）")
        .defineInRange("stripper.energyMultiplier", 6.0, 0.0, 1024.0);

    private static final ForgeConfigSpec.DoubleValue STRIPPER_DURATION_MULTIPLIER = BUILDER
        .comment("猪咪黑奴挖矿机的耗时倍数（默认 1 = 100%，不额外改耗时）")
        .defineInRange("stripper.durationMultiplier", 1.0, 0.0, 1024.0);

    private static final ForgeConfigSpec.BooleanValue PATTERN_IDENTITY_GATE = BUILDER.comment("猪咪样板总成的「样板身份闸」开关（默认开）")
        .define("patternAssembly.identityGate", true);

    private static final ForgeConfigSpec.BooleanValue PATTERN_STRONG_MATCH = BUILDER
        .comment("猪咪样板总成的「样板强匹配」开关（默认关；对齐山海样板总成的强匹配口径）")
        .define("patternAssembly.strongMatch", false);

    private static final ForgeConfigSpec.BooleanValue AUTO_RECIPE_MODE_SWITCH = BUILDER
        .comment("猪咪样板总成的「自动切换配方模式」开关（默认开）")
        .define("patternAssembly.autoRecipeModeSwitch", true);

    private static final ForgeConfigSpec.BooleanValue ENGINE_HOST_SKIP_MODE_SWITCH = BUILDER
        .define("patternAssembly.engineHostSkipModeSwitch", true);

    private static final ForgeConfigSpec.IntValue PATTERN_OUTPUT_TRANSFER_LIMIT = BUILDER
        .comment("猪咪样板总成 / 超级总成：产物回 ME 网络时「每轮最多调用多少次插入」（默认 512，范围 1~1024）")
        .defineInRange("patternAssembly.outputTransferLimit", 512, 1, 1024);

    private static final ForgeConfigSpec.BooleanValue PATTERN_CATALYST_AUTO_SUPPLY = BUILDER
        .comment("猪咪样板总成的「库存催化剂 / 免塞催化剂」开关（默认开）")
        .define("patternAssembly.catalystAutoSupply", true);

    private static final ForgeConfigSpec.BooleanValue PATTERN_CATALYST_AE_FILTER = BUILDER
        .comment("猪咪样板总成的「催化剂对 AE 隐藏」开关（默认开；依赖上面的自动供给）")
        .define("patternAssembly.catalystAeFilter", true);

    private static final ForgeConfigSpec.BooleanValue NANOCHIP_ENABLED = BUILDER.comment("纳米芯片组装复合体总开关（默认开）")
        .define("nanochipComplex.enabled", true);

    private static final ForgeConfigSpec.BooleanValue NANOCHIP_PORT_ROUTING = BUILDER
        .comment("NAC 总成（收件/发件）的无线路由总开关（默认开）")
        .define("nanochipComplex.portRouting", true);

    private static final ForgeConfigSpec.BooleanValue NANOCHIP_FREE_ENERGY = BUILDER.comment("NAC 主机强制零耗电（默认开）")
        .define("nanochipComplex.freeEnergy", false);

    private static final ForgeConfigSpec.BooleanValue NANOCHIP_HOST_BEAT_LOG = BUILDER
        .comment("NAC 主机 5 秒总成节拍的日志开关（默认开）").define("nanochipComplex.hostBeatLog", true);

    private static final ForgeConfigSpec.IntValue NANOCHIP_DIRECT_PARALLEL_CAP = BUILDER
        .comment("NAC「直通档」的并行上限（默认 1024）")
        .defineInRange("nanochipComplex.directParallelCap", 1024, 1, Integer.MAX_VALUE);

    private static final ForgeConfigSpec.IntValue NANOCHIP_DIRECT_THREADS = BUILDER.comment("NAC「直通档」的跨配方线程基线（默认 1）")
        .defineInRange("nanochipComplex.directCrossRecipeThreads", 1, 1, 16);

    private static final ForgeConfigSpec.BooleanValue NANOCHIP_CALIBRATION_USE_FULL_WINDOW = BUILDER
        .comment("校准分母固定为 100,000。关闭时使用已记录数量。")
        .define("nanochipComplex.calibrationUseFullWindow", false);

    private static final ForgeConfigSpec.BooleanValue NANOCHIP_VACUUM_REQUIRES_PIPES = BUILDER
        .comment("NAC 真空传送路由模式（默认 false = 颜色即线、不用铺管道）")
        .define("nanochipComplex.vacuumRequiresPipes", false);

    private static final ForgeConfigSpec.DoubleValue NANOCHIP_IMPURITY_PER_RECIPE = BUILDER
        .comment("NAC「全板浸没装置」每完成一次配方上涨的浸泡液杂质百分点（默认 0.5）")
        .defineInRange("nanochipComplex.impurityPerRecipe", 0.5D, 0.0D, 100.0D);

    private static final ForgeConfigSpec.BooleanValue NANOCHIP_DEBUG_LOGS = BUILDER
        .comment("NAC 调试日志（默认关）：排液、真空搬运异常等细节日志")
        .define("nanochipComplex.debugLogs", false);

    private static final ForgeConfigSpec.BooleanValue NANOCHIP_SIMPLE_LOGISTICS = BUILDER
        .define("nanochipComplex.simpleLogisticsMode", true);

    public static final ForgeConfigSpec.BooleanValue NANOCHIP_GRID_POWER = BUILDER
        .comment("NAC 电网取电（默认 true）：没有能源仓时直接从放置者（或其 FTB 队伍）的 GTMThings 无线电网取电")
        .define("nanochipComplex.gridPower.enabled", true);

    private static final ForgeConfigSpec.BooleanValue NANOCHIP_HIDE_ORPHAN_ITEMS = BUILDER
        .comment("在 JEI 隐藏没有下游用途的封装件。").define("nanochipComplex.hideOrphanItems", true);

    private static final ForgeConfigSpec.BooleanValue SPACE_ORE_RECIPE_MIRROR = BUILDER
        .comment("天基矿石处理厂（gtceu:space_ore_processor）配方镜像开关（默认 true = 开）")
        .define("spaceOre.recipeMirror", true);

    private static final ForgeConfigSpec.BooleanValue NANOCHIP_ORIGINAL_MODE = BUILDER.comment(
        "NAC「原初模式」总开关（默认 true = 开）：把我们所有自定义的「结构 / 成型 / 连接」层变透明，完全交回 gtceu/gtlcore 原本的方式"
    )
        .define("nanochipComplex.originalMode", true);

    static final List<String> BUILT_IN_CALIBRATION_WHITELIST = List.of(
        "gtlmodular:nanochip/assembly_complex/*",
        "gtlmodular:nanochip/assembly_matrix/*"
    );

    private static final ForgeConfigSpec.ConfigValue<List<? extends String>> NANOCHIP_CALIBRATION_RECIPE_WHITELIST = BUILDER
        .comment("仅统计白名单内的电路产物。")
        .defineList(
            "nanochipComplex.calibrationRecipeWhitelist",
            BUILT_IN_CALIBRATION_WHITELIST,
            o -> o instanceof String
        );

    private static final ForgeConfigSpec.BooleanValue OUTPUT_ASSEMBLY_VOID_FILTERED = BUILDER
        .comment("带合并的 ME 输出总成：被过滤的产物怎么处理（默认 true = 作废）")
        .define("outputAssembly.voidFiltered", true);

    // ⚠️ 本节必须在 SPEC = BUILDER.build() 之前。

    private static final ForgeConfigSpec.BooleanValue NYARLATHOTEP_FX_ENABLE = BUILDER
        .comment("奈亚中央黑日总开关（★ 默认 false = 关闭；游戏内按 F10 可随时切换，切换后立即写回本文件、重进游戏保持）")
        .define("nyarlathotepFx.enable", false);

    private static final ForgeConfigSpec.DoubleValue NYARLATHOTEP_FX_CORE_RADIUS = BUILDER
        .comment("黑日核心半径（方块；默认 6.5，范围 3.0 ~ 10.0）")
        .defineInRange("nyarlathotepFx.coreRadius", 6.5D, 3.0D, 10.0D);

    private static final ForgeConfigSpec.DoubleValue NYARLATHOTEP_FX_INTENSITY = BUILDER
        .comment("黑日光环/吸积盘亮度倍率（默认 1.0，范围 0.0 ~ 4.0）")
        .defineInRange("nyarlathotepFx.intensity", 1.0D, 0.0D, 4.0D);

    private static final ForgeConfigSpec.IntValue NYARLATHOTEP_FX_SCAN_RADIUS = BUILDER
        .comment("控制器扫描半径（方块；默认 48，范围 16 ~ 128）")
        .defineInRange("nyarlathotepFx.scanRadius", 48, 16, 128);

    private static final ForgeConfigSpec.IntValue NYARLATHOTEP_FX_SCAN_INTERVAL_TICKS = BUILDER
        .comment("两轮扫描之间的最小间隔（tick；默认 10，范围 1 ~ 200）")
        .defineInRange("nyarlathotepFx.scanIntervalTicks", 10, 1, 200);

    private static final ForgeConfigSpec.IntValue NYARLATHOTEP_FX_DRAW_DISTANCE = BUILDER
        .comment("绘制距离上限（方块；默认 384，范围 64 ~ 1024）")
        .defineInRange("nyarlathotepFx.drawDistance", 384, 64, 1024);

    // 关掉 demandSubscribe ⇒ 回到“永久订阅”（旧行为），一行回退。
    // ⚠️ 本节必须在 SPEC = BUILDER.build() 之前。

    private static final ForgeConfigSpec.BooleanValue THREADING_DEMAND_SUBSCRIBE = BUILDER.comment("跨配方线程引擎：按需订阅（默认开）")
        .define("threading.demandSubscribe", true);

    private static final ForgeConfigSpec.IntValue THREADING_WAKE_SWEEP_TICKS = BUILDER
        .comment("线程唤醒巡检间隔（tick；默认 10 = 0.5 秒）")
        .defineInRange("threading.wakeSweepTicks", 10, 1, 200);

    private static final ForgeConfigSpec.BooleanValue THREADING_ENERGY_BUFFER = BUILDER.comment("跨配方线程引擎：EU 能源缓冲（默认开）")
        .define("threading.energyBuffer", true);

    private static final ForgeConfigSpec.IntValue THREADING_ENERGY_BUFFER_TICKS = BUILDER
        .comment("能源缓冲补能间隔（tick；默认 10 = 每 0.5 秒调一次能源仓）")
        .defineInRange("threading.energyBufferTicks", 10, 1, 100);

    private static final ForgeConfigSpec.BooleanValue THREADING_GRID_POWER = BUILDER.comment("跨配方线程引擎：优先从无线电网抽电（默认开）")
        .define("threading.gridPower", true);

    private static final ForgeConfigSpec.BooleanValue THREADING_GRID_PREPAY = BUILDER
        .comment("跨配方线程引擎：电网预付费（追平 GTO 吞吐，默认开）").define("threading.gridPrepay", true);

    private static final ForgeConfigSpec.BooleanValue THREADING_LEDGER_ALLOC = BUILDER
        .comment("跨配方线程引擎：料池账本预判（默认开，可回退）").define("threading.ledgerAlloc", true);

    public static boolean isThreadingLedgerAlloc() {
        return THREADING_LEDGER_ALLOC.get();
    }

    private static final ForgeConfigSpec.BooleanValue THREADING_RECIPE_LOCK = BUILDER
        .comment("跨配方线程引擎：尊重配方锁定按钮（默认开，可回退）").define("threading.recipeLock", true);

    public static boolean isThreadingRecipeLock() {
        return THREADING_RECIPE_LOCK.get();
    }

    private static final ForgeConfigSpec.BooleanValue THREADING_STATUS_DISPLAY = BUILDER
        .comment("跨配方线程引擎：显示屏状态回写（默认开，可回退）").define("threading.statusDisplay", true);

    public static boolean isThreadingStatusDisplay() {
        return THREADING_STATUS_DISPLAY.get();
    }

    private static final ForgeConfigSpec.BooleanValue THREADING_STATUS_FAILURE_REASON = BUILDER
        .comment("跨配方线程引擎：显示屏显示开批失败原因（默认关）")
        .define("threading.statusFailureReason", false);

    public static boolean isThreadingStatusFailureReason() {
        return THREADING_STATUS_FAILURE_REASON.get();
    }

    // 否则 ⇒ 每次超频耗时 ×0.5 = 普通超频（2 倍速/档）
    // ⚠️ 本节必须在 SPEC = BUILDER.build() 之前。

    private static final ForgeConfigSpec.BooleanValue LCR_COIL_ENABLED = BUILDER.comment("大型化学反应釜的线圈加成总开关（默认开）")
        .define("lcrCoil.enabled", true);

    private static final ForgeConfigSpec.IntValue LCR_COIL_TIER_ADVANTAGE = BUILDER
        .comment("线圈等级相对配方等级的优势值（默认 2；GTO 原式为 2）")
        .defineInRange("lcrCoil.tierAdvantage", 2, 0, 30);

    private static final ForgeConfigSpec.DoubleValue LCR_COIL_PERFECT_OVERCLOCK_FACTOR = BUILDER
        .comment("无损超频「每次超频」的耗时倍率（默认 0.25 = 每档 4 倍速；GTO 原式为 0.25）")
        .defineInRange("lcrCoil.perfectOverclockDurationFactor", 0.25D, 0.01D, 1.0D);

    private static final ForgeConfigSpec.DoubleValue LCR_COIL_NORMAL_OVERCLOCK_FACTOR = BUILDER
        .comment("普通超频「每次超频」的耗时倍率（默认 0.5 = 每档 2 倍速；GTO 原式为 0.5）")
        .defineInRange("lcrCoil.normalOverclockDurationFactor", 0.5D, 0.01D, 1.0D);

    // ⚠️ 本节必须在 SPEC = BUILDER.build() 之前。

    private static final ForgeConfigSpec.BooleanValue ACCELERATE_HATCH_ANY_MULTIBLOCK = BUILDER
        .comment("加速仓是否允许装到除增强版以外的多方块上（默认开）")
        .define("accelerateHatch.anyMultiblock", true);

    private static final ForgeConfigSpec.BooleanValue GAIN_HATCH_ARBITER = BUILDER
        .comment("可配置维护舱与加速舱同装时只取加速效果更优的一个（默认开）")
        .define("accelerateHatch.arbiter", true);

    /** 双舱仲裁开关（即时读取，可 A/B 回退到叠加旧行为）。 */
    public static boolean isGainHatchArbiter() {
        try {
            return GAIN_HATCH_ARBITER.get();
        } catch (IllegalStateException notLoadedYet) {
            return true;
        }
    }

    // ⚠️ 本节必须在 SPEC = BUILDER.build() 之前。

    private static final ForgeConfigSpec.BooleanValue EXTENDED_OVERCLOCK_ENABLED = BUILDER
        .comment("超频仓是否在 MAX 之上继续超频（默认开）").define("extendedOverclock.enabled", true);

    private static final ForgeConfigSpec.IntValue EXTENDED_OVERCLOCK_MAX_LEVELS = BUILDER.comment("越界超频最多补几档（默认 4）")
        .defineInRange("extendedOverclock.maxLevels", 4, 0, 16);

    private static final ForgeConfigSpec.LongValue EXTENDED_OVERCLOCK_POWER_CAP = BUILDER
        .comment("越界超频的功率上限（EU/t，默认 0 = 用能源仓每 tick 可输入功率）")
        .defineInRange("extendedOverclock.powerCap", 0L, 0L, Long.MAX_VALUE);

    // ⚠️ 本节必须在 SPEC = BUILDER.build() 之前。

    private static final ForgeConfigSpec.BooleanValue EXTEND_HATCHES_ENABLED = BUILDER
        .comment("超频仓是否允许装到增强版核心的机器上（默认开）").define("extendHatches.enabled", true);

    private static final ForgeConfigSpec.BooleanValue JAVA_CIRCUIT_SUBSTITUTION = BUILDER
        .comment("Use GTL Modular's Java replacement for the pack circuit_substitution.js script.")
        .define("recipes.javaCircuitSubstitution", false);

    public static final ForgeConfigSpec SPEC = BUILDER.build();

    public static boolean useJavaCircuitSubstitution() {
        return JAVA_CIRCUIT_SUBSTITUTION.get();
    }

    public static boolean isNyarlathotepFxEnabled() {
        return readBoolean(NYARLATHOTEP_FX_ENABLE, false);
    }

    public static boolean setNyarlathotepFxEnabled(boolean value) {
        try {
            NYARLATHOTEP_FX_ENABLE.set(value);
        } catch (Throwable notLoaded) {
            return false;
        }
        try {
            SPEC.save();
            return true;
        } catch (Throwable saveFailure) {
            GTLModular.LOGGER.warn(
                "[gtlmodular] 奈亚中央黑日：总开关已切成 {}，但写回 config/gtlmodular-common.toml 失败" + "（本次会话仍生效，重进游戏会恢复成文件里的旧值）：{}",
                value,
                saveFailure.toString()
            );
            return false;
        }
    }

    public static double getNyarlathotepFxCoreRadius() {
        return readDouble(NYARLATHOTEP_FX_CORE_RADIUS, 6.5D);
    }

    public static double getNyarlathotepFxIntensity() {
        return readDouble(NYARLATHOTEP_FX_INTENSITY, 1.0D);
    }

    public static int getNyarlathotepFxScanRadius() {
        return readInt(NYARLATHOTEP_FX_SCAN_RADIUS, 48);
    }

    public static int getNyarlathotepFxScanIntervalTicks() {
        return readInt(NYARLATHOTEP_FX_SCAN_INTERVAL_TICKS, 10);
    }

    public static int getNyarlathotepFxDrawDistance() {
        return readInt(NYARLATHOTEP_FX_DRAW_DISTANCE, 384);
    }

    private static boolean readBoolean(ForgeConfigSpec.BooleanValue value, boolean fallback) {
        try {
            return value.get();
        } catch (Throwable ignored) {
            return fallback;
        }
    }

    private static int readInt(ForgeConfigSpec.IntValue value, int fallback) {
        try {
            return value.get();
        } catch (Throwable ignored) {
            return fallback;
        }
    }

    private static double readDouble(ForgeConfigSpec.DoubleValue value, double fallback) {
        try {
            return value.get();
        } catch (Throwable ignored) {
            return fallback;
        }
    }

    public static boolean isSpaceOreRecipeMirrorEnabled() {
        try {
            return SPACE_ORE_RECIPE_MIRROR.get();
        } catch (Throwable ignored) {
            return true;
        }
    }

    public static boolean isVacuumRequiresPipes() {
        try {
            return NANOCHIP_VACUUM_REQUIRES_PIPES.get();
        } catch (Throwable ignored) {
            return false;
        }
    }

    public static boolean isNanochipComplexEnabled() {
        try {
            return NANOCHIP_ENABLED.get();
        } catch (Throwable ignored) {
            return true;
        }
    }

    /** NAC 总成无线路由是否开启（P2 回退开关，默认 true）。 */
    public static boolean isNanochipPortRoutingEnabled() {
        try {
            return NANOCHIP_PORT_ROUTING.get();
        } catch (Throwable ignored) {
            return true;
        }
    }

    public static boolean isNanochipHostBeatLogEnabled() {
        try {
            return NANOCHIP_HOST_BEAT_LOG.get();
        } catch (Throwable ignored) {
            return true;
        }
    }

    public static boolean isNanochipFreeEnergyEnabled() {
        try {
            return NANOCHIP_FREE_ENERGY.get();
        } catch (Throwable ignored) {
            return false;
        }
    }

    public static boolean isNanochipOriginalMode() {
        try {
            return NANOCHIP_ORIGINAL_MODE.get();
        } catch (Throwable ignored) {
            return true;
        }
    }

    public static int getNanochipDirectParallelCap() {
        try {
            return NANOCHIP_DIRECT_PARALLEL_CAP.get();
        } catch (Throwable ignored) {
            return 1024;
        }
    }

    public static int getNanochipDirectCrossRecipeThreads() {
        try {
            return Math.max(1, NANOCHIP_DIRECT_THREADS.get());
        } catch (Throwable ignored) {
            return 1;
        }
    }

    public static boolean isNanochipCalibrationUseFullWindow() {
        try {
            return NANOCHIP_CALIBRATION_USE_FULL_WINDOW.get();
        } catch (Throwable ignored) {
            return false;
        }
    }

    public static void setNanochipCalibrationUseFullWindow(boolean value) {
        if (NANOCHIP_CALIBRATION_USE_FULL_WINDOW.get() != value) {
            NANOCHIP_CALIBRATION_USE_FULL_WINDOW.set(value);
        }
    }

    public static List<String> getNanochipCalibrationRecipeWhitelist() {
        List<? extends String> configured;
        try {
            configured = NANOCHIP_CALIBRATION_RECIPE_WHITELIST.get();
        } catch (Throwable ignored) {
            return BUILT_IN_CALIBRATION_WHITELIST;
        }
        if (configured == null || configured.isEmpty()) {
            return BUILT_IN_CALIBRATION_WHITELIST;
        }
        return List.copyOf(configured);
    }

    public static int getNanochipCalibrationRecipeWhitelistCount() {
        return getNanochipCalibrationRecipeWhitelist().size();
    }

    public static double getNanochipImpurityPerRecipe() {
        try {
            return NANOCHIP_IMPURITY_PER_RECIPE.get();
        } catch (Throwable ignored) {
            return 0.5D;
        }
    }

    public static boolean isNanochipDebugLogsEnabled() {
        try {
            return NANOCHIP_DEBUG_LOGS.get();
        } catch (Throwable ignored) {
            return false;
        }
    }

    public static boolean isNanochipSimpleLogistics() {
        return true;
    }

    public static boolean isNanochipGridPowerEnabled() {
        try {
            return NANOCHIP_GRID_POWER.get();
        } catch (Throwable ignored) {
            return true;
        }
    }

    public static void setNanochipSimpleLogistics(boolean value) {
        if (NANOCHIP_SIMPLE_LOGISTICS.get() != value) {
            NANOCHIP_SIMPLE_LOGISTICS.set(value);
        }
    }

    public static boolean isHideOrphanItemsEnabled() {
        try {
            return NANOCHIP_HIDE_ORPHAN_ITEMS.get();
        } catch (Throwable ignored) {
            return true;
        }
    }

    public static void setHideOrphanItemsEnabled(boolean value) {
        if (NANOCHIP_HIDE_ORPHAN_ITEMS.get() != value) {
            NANOCHIP_HIDE_ORPHAN_ITEMS.set(value);
        }
    }

    public static int getPatternOutputTransferLimit() {
        try {
            return Math.max(1, Math.min(1024, PATTERN_OUTPUT_TRANSFER_LIMIT.get()));
        } catch (Throwable ignored) {
            return 512;
        }
    }

    public static boolean isPatternStrongMatchEnabled() {
        try {
            return PATTERN_STRONG_MATCH.get();
        } catch (Throwable ignored) {
            return false;
        }
    }

    public static boolean isPatternIdentityGateEnabled() {
        try {
            return PATTERN_IDENTITY_GATE.get();
        } catch (Throwable ignored) {
            return true;
        }
    }

    public static boolean isAutoRecipeModeSwitchEnabled() {
        try {
            return AUTO_RECIPE_MODE_SWITCH.get();
        } catch (Throwable ignored) {
            return true;
        }
    }

    public static boolean isEngineHostSkipModeSwitchEnabled() {
        try {
            return ENGINE_HOST_SKIP_MODE_SWITCH.get();
        } catch (Throwable ignored) {
            return true;
        }
    }

    public static boolean isPatternAssemblyCatalystAutoSupplyEnabled() {
        try {
            return PATTERN_CATALYST_AUTO_SUPPLY.get();
        } catch (Throwable ignored) {
            return true;
        }
    }

    public static boolean isPatternAssemblyCatalystAeFilterEnabled() {
        try {
            return PATTERN_CATALYST_AE_FILTER.get();
        } catch (Throwable ignored) {
            return true;
        }
    }

    public static void setPatternIdentityGateEnabled(boolean value) {
        if (PATTERN_IDENTITY_GATE.get() != value) {
            PATTERN_IDENTITY_GATE.set(value);
        }
    }

    public static boolean isDualFluidTaxEnabled() {
        return DUAL_FLUID_TAX_ENABLED.get();
    }

    public static String getLavaFluidId() {
        return LAVA_FLUID_ID.get();
    }

    public static String getBlazeFluidId() {
        return BLAZE_FLUID_ID.get();
    }

    public static int getIvBaselineMbPerSecond() {
        return IV_BASELINE_MB_PER_SECOND.get();
    }

    public static double getPerTierMultiplier() {
        return PER_TIER_MULTIPLIER.get();
    }

    public static int getBaselineTier() {
        return BASELINE_TIER.get();
    }

    public static boolean isAllowBelowBaseline() {
        return ALLOW_BELOW_BASELINE.get();
    }

    public static int getDrainIntervalTicks() {
        return DRAIN_INTERVAL_TICKS.get();
    }

    public static void setEnabled(boolean value) {
        if (DUAL_FLUID_TAX_ENABLED.get() != value) {
            DUAL_FLUID_TAX_ENABLED.set(value);
        }
    }

    public static void setLavaFluidId(String value) {
        if (!LAVA_FLUID_ID.get().equals(value)) {
            LAVA_FLUID_ID.set(value);
        }
    }

    public static void setBlazeFluidId(String value) {
        if (!BLAZE_FLUID_ID.get().equals(value)) {
            BLAZE_FLUID_ID.set(value);
        }
    }

    public static void setIvBaselineMbPerSecond(int value) {
        if (IV_BASELINE_MB_PER_SECOND.get() != value) {
            IV_BASELINE_MB_PER_SECOND.set(value);
        }
    }

    public static void setPerTierMultiplier(double value) {
        if (PER_TIER_MULTIPLIER.get() != value) {
            PER_TIER_MULTIPLIER.set(value);
        }
    }

    public static void setBaselineTier(int value) {
        if (BASELINE_TIER.get() != value) {
            BASELINE_TIER.set(value);
        }
    }

    public static void setAllowBelowBaseline(boolean value) {
        if (ALLOW_BELOW_BASELINE.get() != value) {
            ALLOW_BELOW_BASELINE.set(value);
        }
    }

    public static void setDrainIntervalTicks(int value) {
        if (DRAIN_INTERVAL_TICKS.get() != value) {
            DRAIN_INTERVAL_TICKS.set(value);
        }
    }

    public static boolean isCoilDiscountEnabled() {
        return COIL_DISCOUNT_ENABLED.get();
    }

    public static int getCoilDiscountBaseTemperature() {
        return COIL_DISCOUNT_BASE_TEMPERATURE.get();
    }

    public static int getCoilDiscountTemperaturePerLevel() {
        return COIL_DISCOUNT_TEMPERATURE_PER_LEVEL.get();
    }

    public static double getCoilDiscountFactorPerLevel() {
        return COIL_DISCOUNT_FACTOR_PER_LEVEL.get();
    }

    public static double getCoilDiscountMinFactor() {
        return COIL_DISCOUNT_MIN_FACTOR.get();
    }

    public static double getCoilDiscountDurationMultiplier() {
        return COIL_DISCOUNT_DURATION_MULTIPLIER.get();
    }

    public static double getStripperEnergyMultiplier() {
        return STRIPPER_ENERGY_MULTIPLIER.get();
    }

    public static double getStripperDurationMultiplier() {
        return STRIPPER_DURATION_MULTIPLIER.get();
    }

    public static void setAutoRecipeModeSwitchEnabled(boolean value) {
        if (AUTO_RECIPE_MODE_SWITCH.get() != value) {
            AUTO_RECIPE_MODE_SWITCH.set(value);
        }
    }

    public static void setEngineHostSkipModeSwitchEnabled(boolean value) {
        if (ENGINE_HOST_SKIP_MODE_SWITCH.get() != value) {
            ENGINE_HOST_SKIP_MODE_SWITCH.set(value);
        }
    }

    public static void setCoilDiscountEnabled(boolean value) {
        if (COIL_DISCOUNT_ENABLED.get() != value) {
            COIL_DISCOUNT_ENABLED.set(value);
        }
    }

    public static void setCoilDiscountBaseTemperature(int value) {
        if (COIL_DISCOUNT_BASE_TEMPERATURE.get() != value) {
            COIL_DISCOUNT_BASE_TEMPERATURE.set(value);
        }
    }

    public static void setCoilDiscountTemperaturePerLevel(int value) {
        if (COIL_DISCOUNT_TEMPERATURE_PER_LEVEL.get() != value) {
            COIL_DISCOUNT_TEMPERATURE_PER_LEVEL.set(value);
        }
    }

    public static void setCoilDiscountFactorPerLevel(double value) {
        if (COIL_DISCOUNT_FACTOR_PER_LEVEL.get() != value) {
            COIL_DISCOUNT_FACTOR_PER_LEVEL.set(value);
        }
    }

    public static void setCoilDiscountMinFactor(double value) {
        if (COIL_DISCOUNT_MIN_FACTOR.get() != value) {
            COIL_DISCOUNT_MIN_FACTOR.set(value);
        }
    }

    public static void setCoilDiscountDurationMultiplier(double value) {
        if (COIL_DISCOUNT_DURATION_MULTIPLIER.get() != value) {
            COIL_DISCOUNT_DURATION_MULTIPLIER.set(value);
        }
    }

    public static void setStripperEnergyMultiplier(double value) {
        if (STRIPPER_ENERGY_MULTIPLIER.get() != value) {
            STRIPPER_ENERGY_MULTIPLIER.set(value);
        }
    }

    public static void setStripperDurationMultiplier(double value) {
        if (STRIPPER_DURATION_MULTIPLIER.get() != value) {
            STRIPPER_DURATION_MULTIPLIER.set(value);
        }
    }

    public static boolean isOutputAssemblyVoidFiltered() {
        try {
            return OUTPUT_ASSEMBLY_VOID_FILTERED.get();
        } catch (IllegalStateException notLoaded) {
            return OUTPUT_ASSEMBLY_VOID_FILTERED.getDefault();
        }
    }

    public static boolean isThreadingDemandSubscribe() {
        try {
            return THREADING_DEMAND_SUBSCRIBE.get();
        } catch (IllegalStateException notLoaded) {
            return THREADING_DEMAND_SUBSCRIBE.getDefault();
        }
    }

    public static int getThreadingWakeSweepTicks() {
        try {
            return THREADING_WAKE_SWEEP_TICKS.get();
        } catch (IllegalStateException notLoaded) {
            return THREADING_WAKE_SWEEP_TICKS.getDefault();
        }
    }

    public static boolean isThreadingEnergyBuffer() {
        try {
            return THREADING_ENERGY_BUFFER.get();
        } catch (IllegalStateException notLoaded) {
            return THREADING_ENERGY_BUFFER.getDefault();
        }
    }

    public static int getThreadingEnergyBufferTicks() {
        try {
            return THREADING_ENERGY_BUFFER_TICKS.get();
        } catch (IllegalStateException notLoaded) {
            return THREADING_ENERGY_BUFFER_TICKS.getDefault();
        }
    }

    public static boolean isThreadingGridPower() {
        try {
            return THREADING_GRID_POWER.get();
        } catch (IllegalStateException notLoaded) {
            return THREADING_GRID_POWER.getDefault();
        }
    }

    public static boolean isThreadingGridPrepay() {
        try {
            return THREADING_GRID_PREPAY.get();
        } catch (IllegalStateException notLoaded) {
            return THREADING_GRID_PREPAY.getDefault();
        }
    }

    public static boolean isExtendedOverclockEnabled() {
        try {
            return EXTENDED_OVERCLOCK_ENABLED.get();
        } catch (IllegalStateException notLoaded) {
            return EXTENDED_OVERCLOCK_ENABLED.getDefault();
        }
    }

    public static int getExtendedOverclockMaxLevels() {
        try {
            return EXTENDED_OVERCLOCK_MAX_LEVELS.get();
        } catch (IllegalStateException notLoaded) {
            return EXTENDED_OVERCLOCK_MAX_LEVELS.getDefault();
        }
    }

    public static long getExtendedOverclockPowerCap() {
        try {
            return EXTENDED_OVERCLOCK_POWER_CAP.get();
        } catch (IllegalStateException notLoaded) {
            return EXTENDED_OVERCLOCK_POWER_CAP.getDefault();
        }
    }

    public static boolean isLcrCoilEnabled() {
        try {
            return LCR_COIL_ENABLED.get();
        } catch (IllegalStateException notLoaded) {
            return LCR_COIL_ENABLED.getDefault();
        }
    }

    public static int getLcrCoilTierAdvantage() {
        try {
            return LCR_COIL_TIER_ADVANTAGE.get();
        } catch (IllegalStateException notLoaded) {
            return LCR_COIL_TIER_ADVANTAGE.getDefault();
        }
    }

    public static double getLcrCoilPerfectOverclockFactor() {
        try {
            return LCR_COIL_PERFECT_OVERCLOCK_FACTOR.get();
        } catch (IllegalStateException notLoaded) {
            return LCR_COIL_PERFECT_OVERCLOCK_FACTOR.getDefault();
        }
    }

    public static double getLcrCoilNormalOverclockFactor() {
        try {
            return LCR_COIL_NORMAL_OVERCLOCK_FACTOR.get();
        } catch (IllegalStateException notLoaded) {
            return LCR_COIL_NORMAL_OVERCLOCK_FACTOR.getDefault();
        }
    }

    public static boolean isAccelerateHatchAnyMultiblock() {
        try {
            return ACCELERATE_HATCH_ANY_MULTIBLOCK.get();
        } catch (IllegalStateException notLoadedYet) {
            return true;
        }
    }

    public static boolean isExtendHatchesEnabled() {
        try {
            return EXTEND_HATCHES_ENABLED.get();
        } catch (IllegalStateException notLoadedYet) {
            return true;
        }
    }
}
