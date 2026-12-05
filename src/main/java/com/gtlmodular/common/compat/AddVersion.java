package com.gtlmodular.common.compat;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.registries.ForgeRegistries;
import org.jetbrains.annotations.Nullable;

/**
 * ADD 3.3 / 3.6 双版本适配的<b>能力探测</b>入口。
 *
 * <p>不用硬编码版本号（{@code 3.3-fix15} / {@code 3.6.3Custom} 都是整合包改过的版本串），
 * 而是问「这个能力现在在不在」：
 * <ul>
 *   <li>{@link #hasClass(String)} —— 类在不在（3.6 独有类 vs 3.3）；</li>
 *   <li>{@link #hasItem(String)} —— 物品注册了没（如 3.6 的相对论热容）；</li>
 *   <li>{@link #hasTexture(ResourceManager, ResourceLocation)} —— 贴图资源在不在
 *       （如超级样板总成的 infinity_input_dual_hatch_casing 只在 3.6 有）。</li>
 * </ul>
 *
 * <p>能力缺失时调用方一律走"没有这个机制"的静默分支，绝不抛异常 —— 与
 * {@link AddItemRefs} / {@link AddText} 的既有风格一致。
 */
public final class AddVersion {

    public static final String MOD_ID = "gtladditions";

    /** 3.6 独有的超级样板总成外壳贴图。 */
    public static final ResourceLocation SUPER_PATTERN_HULL =
            new ResourceLocation(MOD_ID, "block/casings/infinity_input_dual_hatch_casing");

    private AddVersion() {
    }

    /** ADD 是否安装。 */
    public static boolean loaded() {
        return ModList.get() != null && ModList.get().isLoaded(MOD_ID);
    }

    /** 指定全限定名的类是否存在（含内嵌类用 $）。 */
    public static boolean hasClass(String className) {
        if (!loaded()) return false;
        try {
            Class.forName(className, false, AddVersion.class.getClassLoader());
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }

    /** 指定 id 的 ADD 物品是否已注册。 */
    public static boolean hasItem(String path) {
        return loaded() && ForgeRegistries.ITEMS.containsKey(new ResourceLocation(MOD_ID, path));
    }

    /**
     * 指定贴图是否可被资源管理器取到。客户端渲染器初始化时调用；
     * 资源未就绪（管理器为 null）时返回 false，让调用方走安全回落。
     */
    public static boolean hasTexture(@Nullable ResourceManager manager, ResourceLocation texture) {
        if (manager == null || texture == null) return false;
        try {
            // 1.20.1 的 ResourceProvider#getResource 返回 Optional，缺资源时是 empty 而不是 null；
            // 旧写法 `!= null` 恒为 true，3.3 上会错走 3.6 的渲染器 ⇒ 紫黑方块。
            return manager.getResource(texture).isPresent();
        } catch (Throwable ignored) {
            return false;
        }
    }
}
