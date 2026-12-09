package com.gtlmodular.common.compat;

import com.gregtechceu.gtceu.api.machine.feature.IRecipeLogicMachine;
import com.gregtechceu.gtceu.api.recipe.GTRecipeType;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * <b>GTL Additions「原初」分支的复合配方类型</b>（{@code IMultipleRecipeTypeMachine} +
 * {@code MultiGTRecipeType}）的软依赖适配层。
 *
 * <h2>为什么必须是软依赖</h2>
 * ADD 有<b>两个分支</b>：
 * <ul>
 *   <li><b>原初</b>（本层适配的唯一对象，现装 {@code gtladditions-3.3-fix15}）：
 *       有 {@code IMultipleRecipeTypeMachine} 与 {@code MultiGTRecipeType}；
 *       机器的「模式列表」是 {@code getMultiRecipeTypes()}，一个复合模式内部裹着 2~4 张真实配方表
 *       （{@code getTypeList()}），并共用一份合并 lookup。</li>
 *   <li>亚空间定制（{@code 3.3.1Custom} / {@code 3.6.3Custom}）：这两套类<b>整个不存在</b>，
 *       只剩老的 {@code MULTIPLE_TYPE_RECIPES} 集合 + 普通 {@code getRecipeTypes()} 口径。</li>
 * </ul>
 * 整合包可能换任一分支 ⇒ 本类<b>只用类名字符串 + 反射</b>（与 {@link SupbMutableMachineCompat}
 * 同一条纪律），原初类缺失时 {@link #isAvailable()} 恒 {@code false}，所有方法退回
 * 「模式 = 单表」的旧口径，绝不抛 {@code NoClassDefFoundError}。
 *
 * <h2>口径（对齐原初源码 {@code MultiGTRecipeType.kt} / {@code IMultipleRecipeTypeMachine.kt}）</h2>
 * <ul>
 *   <li>模式列表：{@code multiRecipeTypes}（长度 1 = ADD 自己只显示一格、不挂模式页）；</li>
 *   <li>模式 → 配方表：复合模式 ⇒ {@code getTypeList()}；普通模式 ⇒ 它自己；</li>
 *   <li>「一条配方属于哪个模式」：先找<b>引用完全相等</b>的普通模式，再找<b>包含该子表</b>的复合模式
 *       （同表同时出现在普通格与复合里时，普通格优先 —— 与 ADD 自己「按 activeRecipeType 精确取表」一致）；</li>
 *   <li>原初机器的配方逻辑<b>只搜当前模式的合并 lookup</b>（{@code MultiRecipesTypesLogic.getLookup()}），
 *       不是「所有类型一起搜」⇒ 跨表闸必须按<b>同一模式内部</b>放行、跨模式拦截。</li>
 * </ul>
 *
 * <p>纯静态、无状态（反射结果缓存成 {@code static}）+ 任何异常都 fail-open，绝不掀翻主流程。
 */
public final class AddMultiTypeCompat {

    /** 原初 ADD 的「多模式机器」接口（亚空间分支没有这个类）。 */
    private static final String I_MULTI_MODE_MACHINE = "com.gtladd.gtladditions.api.machine.IMultipleRecipeTypeMachine";

    /** 原初 ADD 的「复合配方类型」（内部裹着 {@code typeList}）。 */
    private static final String MULTI_RECIPE_TYPE = "com.gtladd.gtladditions.api.recipe.MultiGTRecipeType";

    private static final Object LOCK = new Object();

    private static boolean probed;

    private static Class<?> multiModeMachineClass;

    private static Class<?> multiRecipeTypeClass;

    private static Method getMultiRecipeTypesMethod;

    private static Method getTypeListMethod;

    private AddMultiTypeCompat() {
    }

    /** 本运行时是否加载了原初 ADD 的复合类型 API（探测一次，永久缓存）。 */
    public static boolean isAvailable() {
        probe();
        return multiModeMachineClass != null && multiRecipeTypeClass != null;
    }

    private static void probe() {
        if (probed) {
            return;
        }
        synchronized (LOCK) {
            if (probed) {
                return;
            }
            probed = true;
            ClassLoader loader = AddMultiTypeCompat.class.getClassLoader();
            multiModeMachineClass = load(loader, I_MULTI_MODE_MACHINE);
            multiRecipeTypeClass = load(loader, MULTI_RECIPE_TYPE);
            if (multiModeMachineClass != null) {
                getMultiRecipeTypesMethod = method(multiModeMachineClass, "getMultiRecipeTypes");
                if (getMultiRecipeTypesMethod == null) {
                    // 接口在但方法被改名 ⇒ 视作不可用（宁可不适配，也不猜签名）
                    multiModeMachineClass = null;
                }
            }
            if (multiRecipeTypeClass != null) {
                getTypeListMethod = method(multiRecipeTypeClass, "getTypeList");
                if (getTypeListMethod == null) {
                    multiRecipeTypeClass = null;
                }
            }
        }
    }

    private static Class<?> load(ClassLoader loader, String name) {
        try {
            return Class.forName(name, false, loader);
        } catch (Throwable missing) {
            return null;
        }
    }

    private static Method method(Class<?> owner, String name) {
        try {
            Method m = owner.getMethod(name);
            m.setAccessible(true);
            return m;
        } catch (Throwable missing) {
            return null;
        }
    }

    /**
     * 这台控制器是不是原初 ADD 的多模式机器（= 模式列表必须读 {@code getMultiRecipeTypes()}）。
     */
    public static boolean isMultiModeHost(IRecipeLogicMachine controller) {
        if (controller == null) {
            return false;
        }
        probe();
        if (multiModeMachineClass == null) {
            return false;
        }
        try {
            return multiModeMachineClass.isInstance(controller);
        } catch (Throwable ignored) {
            return false;
        }
    }

    /**
     * 控制器的<b>模式列表</b>（原初 ADD：{@code getMultiRecipeTypes()}；否则 {@code null} = 调用方回退 {@code getRecipeTypes()}）。
     *
     * <p>返回的数组原样来自机器字段（同一实例），可安全当作 {@code getAvailableRecipeTypes()} 的缓存键。
     * 空数组 / 读失败 ⇒ {@code null}（回退旧口径），绝不返回半个表。
     */
    public static GTRecipeType[] modesOf(IRecipeLogicMachine controller) {
        if (!isMultiModeHost(controller)) {
            return null;
        }
        try {
            Object value = getMultiRecipeTypesMethod.invoke(controller);
            if (value instanceof GTRecipeType[] modes) {
                return modes.length == 0 ? null : modes;
            }
        } catch (Throwable ignored) {
            // 读不到 ⇒ 回退 getRecipeTypes()（旧口径），不让主流程挂
        }
        return null;
    }

    /** 这个模式是不是「复合」（内部裹着多张真实配方表）。 */
    public static boolean isComposite(GTRecipeType mode) {
        if (mode == null) {
            return false;
        }
        probe();
        if (multiRecipeTypeClass == null) {
            return false;
        }
        try {
            return multiRecipeTypeClass.isInstance(mode);
        } catch (Throwable ignored) {
            return false;
        }
    }

    /**
     * 这个模式展开后的真实配方表：复合 ⇒ {@code getTypeList()}；普通 ⇒ 只含自己。
     *
     * <p>复合的展开结果长度恒 {@code >= 2}（原初注册复合时起码 2 张表）；读不到 / 空 ⇒ 退回 {@code [mode]}，
     * 保证调用方永远拿到「至少一张表」。
     */
    public static List<GTRecipeType> tablesOf(GTRecipeType mode) {
        if (mode == null) {
            return Collections.emptyList();
        }
        if (isComposite(mode)) {
            try {
                Object value = getTypeListMethod.invoke(mode);
                if (value instanceof GTRecipeType[] tables && tables.length > 0) {
                    List<GTRecipeType> out = new ArrayList<>(tables.length);
                    for (GTRecipeType table : tables) {
                        if (table != null && table != mode) {
                            out.add(table);
                        }
                    }
                    if (!out.isEmpty()) {
                        return Collections.unmodifiableList(out);
                    }
                }
            } catch (Throwable ignored) {
                // 读不到 ⇒ 当普通表处理
            }
        }
        return Collections.singletonList(mode);
    }

    /** 某张真实配方表是否属于这个模式（复合按 {@code typeList} 判；普通按引用相等判）。 */
    public static boolean modeContains(GTRecipeType mode, GTRecipeType table) {
        if (mode == null || table == null) {
            return false;
        }
        if (mode == table) {
            return true;
        }
        if (!isComposite(mode)) {
            return false;
        }
        for (GTRecipeType child : tablesOf(mode)) {
            if (child == table) {
                return true;
            }
        }
        return false;
    }

    /**
     * 复合模式的显示名（对齐 ADD 自己的渲染口径：{@code 复合配方类型：(A, B, C)}）。
     *
     * <p>{@code tableNamer} 由调用方提供（它知道怎么把 {@code GTRecipeType} 翻成中文名，
     * 各调用点各有各的命名表）；返回 {@code null} = 不是复合 ⇒ 调用方走普通路径。
     */
    public static String compositeLabel(GTRecipeType mode, java.util.function.Function<GTRecipeType, String> tableNamer) {
        if (!isComposite(mode)) {
            return null;
        }
        StringBuilder sb = new StringBuilder();
        for (GTRecipeType table : tablesOf(mode)) {
            if (sb.length() > 0) {
                sb.append(", ");
            }
            String name = null;
            try {
                name = tableNamer == null ? null : tableNamer.apply(table);
            } catch (Throwable ignored) {
                name = null;
            }
            if (name == null || name.isEmpty()) {
                name = table.registryName == null ? "?" : table.registryName.getPath();
            }
            sb.append(name);
        }
        return sb.toString();
    }
}
