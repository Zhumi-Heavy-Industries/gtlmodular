package com.gtlmodular.common.machine.requester;

import net.minecraft.world.level.Level;

import appeng.api.networking.IGrid;
import appeng.api.networking.crafting.CalculationStrategy;
import appeng.api.networking.crafting.ICraftingPlan;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEKey;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.util.concurrent.Future;

final class EcoPlanningBridge {

    private static Boolean available;

    private static MethodHandle settingsOf;
    private static MethodHandle isFastPlanner;
    private static MethodHandle hasHost;
    private static MethodHandle optionsFrom;
    private static MethodHandle planningBegin;

    private EcoPlanningBridge() {}

    static Future<ICraftingPlan> begin(
        Level level,
        IGrid grid,
        IActionSource source,
        AEKey key,
        long amount,
        CalculationStrategy strategy
    ) {
        try {
            if (!resolve()) return null;
            if (level == null || grid == null || source == null) return null;

            Object settings = settingsOf.invoke(grid);
            if (settings == null) return null;
            if (!(boolean) isFastPlanner.invoke(settings)) return null;
            if (!(boolean) hasHost.invoke(settings, source)) return null;

            Object options = optionsFrom.invoke(settings);
            Object request = planningBegin.invoke(level, grid, source, key, amount, strategy, options);
            if (request instanceof Future<?> future) {
                @SuppressWarnings("unchecked")
                Future<ICraftingPlan> typed = (Future<ICraftingPlan>) future;
                return typed;
            }
            return null;
        } catch (Throwable t) {

            return null;
        }
    }

    /** NeoECOAE 包结构重构（对齐 1.21.1）后规划服务迁至 grid.crafting.planner，旧路径保留以兼容旧版。 */
    private static Class<?> findPlannerClass(ClassLoader cl) throws ClassNotFoundException {
        try {
            return Class.forName(
                "cn.dancingsnow.neoecoae.grid.crafting.planner.ECOPlanningService",
                false,
                cl
            );
        } catch (ClassNotFoundException e) {
            return Class.forName(
                "cn.dancingsnow.neoecoae.crafting.planner.ECOPlanningService",
                false,
                cl
            );
        }
    }

    /** 反射解析 ECO 的入口；类不存在则标记为不可用。 */
    private static boolean resolve() {
        if (available != null) return available;
        try {
            ClassLoader cl = EcoPlanningBridge.class.getClassLoader();

            Class<?> settingsClass = Class.forName(
                "cn.dancingsnow.neoecoae.api.me.network.ECOCraftingNetworkSettings",
                false,
                cl
            );
            Class<?> optionsClass = Class.forName(
                "cn.dancingsnow.neoecoae.api.me.planning.ECOPlannerOptions", false, cl
            );
            Class<?> plannerClass = findPlannerClass(cl);
            // MethodHandle 查找对**声明类型**敏感，必须用真实类型，否则 NoSuchMethodException。
            Class<?> requestClass = Class.forName(
                plannerClass.getName() + "$Request",
                false,
                cl
            );

            MethodHandles.Lookup lookup = MethodHandles.publicLookup();

            settingsOf = lookup.findStatic(
                settingsClass, "of", MethodType.methodType(settingsClass, IGrid.class)
            );
            isFastPlanner = lookup.findVirtual(
                settingsClass,
                "neoecoae$isFastPlannerEnabled",
                MethodType.methodType(boolean.class)
            );
            hasHost = lookup.findVirtual(
                settingsClass,
                "neoecoae$hasComputationHost",
                MethodType.methodType(boolean.class, IActionSource.class)
            );
            optionsFrom = lookup.findStatic(
                optionsClass,
                "from",
                MethodType.methodType(optionsClass, settingsClass)
            );
            planningBegin = lookup.findStatic(
                plannerClass,
                "begin",
                MethodType.methodType(
                    requestClass,
                    Level.class,
                    IGrid.class,
                    IActionSource.class,
                    AEKey.class,
                    long.class,
                    CalculationStrategy.class,
                    optionsClass
                )
            )
                .asType(
                    MethodType.methodType(
                        Future.class,
                        Level.class,
                        IGrid.class,
                        IActionSource.class,
                        AEKey.class,
                        long.class,
                        CalculationStrategy.class,
                        optionsClass
                    )
                );

            available = true;

        } catch (Throwable t) {
            available = false;
        }
        return available;
    }
}
