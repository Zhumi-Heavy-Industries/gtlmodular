package com.gtlmodular.common.compat;

import com.gregtechceu.gtceu.api.GTCEuAPI;
import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.capability.recipe.ItemRecipeCapability;
import com.gregtechceu.gtceu.api.capability.recipe.RecipeCapability;
import com.gregtechceu.gtceu.api.data.chemical.ChemicalHelper;
import com.gregtechceu.gtceu.api.data.tag.TagPrefix;
import com.gregtechceu.gtceu.api.gui.GuiTextures;
import com.gregtechceu.gtceu.api.recipe.GTRecipeSerializer;
import com.gregtechceu.gtceu.api.recipe.GTRecipeType;
import com.gregtechceu.gtceu.api.recipe.content.Content;
import com.gregtechceu.gtceu.api.recipe.content.ContentModifier;
import com.gregtechceu.gtceu.api.registry.GTRegistries;
import com.gregtechceu.gtceu.common.data.GTMaterials;
import com.gregtechceu.gtceu.common.data.GTSoundEntries;
import com.gregtechceu.gtceu.data.pack.GTDynamicDataPack;
import com.gregtechceu.gtceu.data.recipe.builder.GTRecipeBuilder;
import com.gtlmodular.GTLModular;
import com.lowdragmc.lowdraglib.gui.texture.ProgressTexture;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.data.recipes.FinishedRecipe;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraftforge.event.AddPackFindersEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

/**
 * 原初版 ADD（{@code gtladditions-3.3-fix15}）缺失的两张配方表的本地等价注册。
 *
 * <h2>背景（差分取证，2026-12-06）</h2>
 * 3.3.1Custom 在 {@code GTLAddRecipesTypes} 的静态初始化里用
 * {@code GTRecipeTypes.register(...)} 注册了 {@code gtceu:star_core_stripper} 与
 * {@code gtceu:space_ore_processor}（命名空间被 {@code GTRecipeTypes.register} 硬编码成 {@code gtceu:}）；
 * 原初版 fix15 完全没有这两个类型。于是 {@code GTLModularMachines.registerModuleB/C} 按 id 弱解析
 * 拿不到类型，直接 {@code return}，模块 B（猪咪黑奴挖矿机）与模块 C（猪咪撕咬炼矿机）就消失
 * （实机日志：{@code 跳过模块B ... star_core_stripper 未注册} / {@code 跳过模块C ... space_ore_processor 未注册}）。
 *
 * <h2>恢复方式</h2>
 * 在 GTCEu 的配方表注册窗口（{@code GTCEuAPI.RegisterEvent<ResourceLocation, GTRecipeType>}，
 * 即 {@code GTRecipeTypes.init()} 末尾 {@code RECIPE_TYPES.freeze()} 之前）检查这两个 id：
 * <ul>
 *   <li><b>已存在</b>（装了 3.3.1Custom / 其它 ADD 分支）⇒ 原样使用，一个字节都不动；</li>
 *   <li><b>不存在</b>（fix15）⇒ 按 3.3.1Custom 的字节码参数逐项恢复等价 {@link GTRecipeType}：
 *     <ul>
 *       <li>{@code space_ore_processor}: group {@code multiblock}、{@code setEUIO(IO.IN)}、
 *           {@code setMaxIOSize(2, 9, 0, 0)}、箭头进度条、{@code GTSoundEntries.MACERATOR}；</li>
 *       <li>{@code star_core_stripper}: group {@code multiblock}、{@code setEUIO(IO.IN)}、
 *           {@code setMaxIOSize(3, 12, 1, 1)}、{@code setMaxTooltips(3)}、粉碎进度条、
 *           {@code GTSoundEntries.MINER}。</li>
 *     </ul>
 *   </li>
 * </ul>
 * 三处注册与 {@code WoodFactoryRecipeTypes.registerOne} 完全一致（vanilla RECIPE_TYPE /
 * RECIPE_SERIALIZER / GTRegistries.RECIPE_TYPES）。
 *
 * <h2>配方</h2>
 * <ul>
 *   <li>{@code space_ore_processor}：仓库已有的 {@code SpaceOreRecipeMirror}（ServerStartedEvent）
 *       会在类型存在后自动从 {@code gtceu:integrated_ore_processor}（fix15 实测 1000 条）镜像配方；</li>
 *   <li>{@code star_core_stripper}：3.3.1Custom 的配方来自 {@code SkyTearsAndGregHeart.init()}
 *       （按 {@code gtlcore} 的 {@code enableSkyBlokeMode} 开关，注册唯一一条
 *       {@code gtladditions:for_stargate}）。fix15 把整个 {@code common/modify} 包删了，
 *       所以这里只在「类型是本类新建的」并且该配置开关为 true 时，把同一条配方按原参数重建，
 *       写进 GT 的动态数据包（{@code GTDynamicDataPack}）。<b>不是新编配方，是原配方逐项复原。</b></li>
 * </ul>
 *
 * <p><b>不硬编码版本</b>：所有判断都基于「注册表里有没有这个 id」，缺才补；装了 3.3.1Custom 时
 * 两个类型都命中「已存在」分支，本类不会覆盖、也不会重复添加那条 {@code for_stargate}。
 */
public final class AddFallbackRecipeTypes {

    /** 3.3.1Custom 注册、fix15 缺失的星核剥离配方表 id。 */
    public static final ResourceLocation STAR_CORE_STRIPPER_ID =
            new ResourceLocation("gtceu", "star_core_stripper");

    /** 3.3.1Custom 注册、fix15 缺失的天基矿石处理配方表 id。 */
    public static final ResourceLocation SPACE_ORE_PROCESSOR_ID =
            new ResourceLocation("gtceu", "space_ore_processor");

    private static final String GROUP_MULTIBLOCK = "multiblock";

    /** 星核剥离多条配方的来源表：gtlcore 的「碎片世界收集」。 */
    private static final ResourceLocation FRAGMENT_WORLD_COLLECTION_ID =
            new ResourceLocation("gtceu", "fragment_world_collection");

    /** 3.3.1Custom 星核剥离复制逻辑里的目标钻头 / 奇迹水晶 / 世界碎片物品 id。 */
    private static final ResourceLocation TARGET_DRILL_ID =
            new ResourceLocation("kubejs", "machine_casing_grinding_head");
    private static final ResourceLocation MIRACLE_CRYSTAL_ID =
            new ResourceLocation("gtlcore", "miracle_crystal");

    /** 与 3.3.1Custom 一致：星核剥离配方统一 UHV 电压。 */
    private static final long STAR_CORE_EUT = GTValues.VA[GTValues.UHV];

    private static boolean initialized;
    private static boolean createdStarCore;
    private static GTRecipeType starCoreStripper;
    private static boolean fragmentHookInstalled;

    private static Set<Item> exceptDrills;
    private static Set<Item> worldFragments;
    private static Item targetDrillItem;
    private static Item miracleCrystalItem;
    private static ContentModifier starCoreItemModifier;

    private AddFallbackRecipeTypes() {
    }

    /** 事件回调：{@code modBus.addGenericListener(GTRecipeType.class, ...)}。 */
    public static void onRecipeTypeRegisterEvent(
            GTCEuAPI.RegisterEvent<ResourceLocation, GTRecipeType> event) {
        if (initialized) {
            return;
        }
        initialized = true;
        ensureSpaceOreProcessor();
        starCoreStripper = ensureStarCoreStripper();
    }

    private static void ensureSpaceOreProcessor() {
        GTRecipeType existing = GTRegistries.RECIPE_TYPES.get(SPACE_ORE_PROCESSOR_ID);
        if (existing != null) {
            GTLModular.LOGGER.info("[gtlmodular] 配方表 {} 已存在，沿用（ADD 自定义版 / 其它分支）", SPACE_ORE_PROCESSOR_ID);
            return;
        }
        GTRecipeType type = new GTRecipeType(SPACE_ORE_PROCESSOR_ID, GROUP_MULTIBLOCK, new RecipeType<?>[0]);
        // 以下四项与 3.3.1Custom GTLAddRecipesTypes.<clinit> 的字节码逐项对应：
        // setEUIO(IO.IN) / setMaxIOSize(2, 9, 0, 0) / PROGRESS_BAR_ARROW / GTSoundEntries.MACERATOR
        type.setEUIO(IO.IN);
        type.setMaxIOSize(2, 9, 0, 0);
        type.setProgressBar(GuiTextures.PROGRESS_BAR_ARROW, ProgressTexture.FillDirection.LEFT_TO_RIGHT);
        type.setSound(GTSoundEntries.MACERATOR);
        register(type);
        GTLModular.LOGGER.info("[gtlmodular] 原初版 ADD 缺少配方表 {}，已按 3.3.1Custom 语义本地注册"
                + "（物品 2 进/9 出，流体 0/0，EU 输入）。", SPACE_ORE_PROCESSOR_ID);
    }

    private static GTRecipeType ensureStarCoreStripper() {
        GTRecipeType existing = GTRegistries.RECIPE_TYPES.get(STAR_CORE_STRIPPER_ID);
        if (existing != null) {
            GTLModular.LOGGER.info("[gtlmodular] 配方表 {} 已存在，沿用（ADD 自定义版 / 其它分支）", STAR_CORE_STRIPPER_ID);
            return existing;
        }
        GTRecipeType type = new GTRecipeType(STAR_CORE_STRIPPER_ID, GROUP_MULTIBLOCK, new RecipeType<?>[0]);
        // 与 3.3.1Custom 字节码逐项对应：
        // setEUIO(IO.IN) / setMaxIOSize(3, 12, 1, 1) / setMaxTooltips(3) /
        // PROGRESS_BAR_MACERATE / GTSoundEntries.MINER
        type.setEUIO(IO.IN);
        type.setMaxIOSize(3, 12, 1, 1);
        type.setMaxTooltips(3);
        type.setProgressBar(GuiTextures.PROGRESS_BAR_MACERATE, ProgressTexture.FillDirection.LEFT_TO_RIGHT);
        type.setSound(GTSoundEntries.MINER);
        register(type);
        createdStarCore = true;
        GTLModular.LOGGER.info("[gtlmodular] 原初版 ADD 缺少配方表 {}，已按 3.3.1Custom 语义本地注册"
                + "（物品 3 进/12 出，流体 1/1，EU 输入）。", STAR_CORE_STRIPPER_ID);
        return type;
    }

    private static void register(GTRecipeType type) {
        GTRegistries.register(net.minecraft.core.registries.BuiltInRegistries.RECIPE_TYPE,
                type.registryName, type);
        GTRegistries.register(net.minecraft.core.registries.BuiltInRegistries.RECIPE_SERIALIZER,
                type.registryName, new GTRecipeSerializer());
        GTRegistries.RECIPE_TYPES.register(type.registryName, type);
    }

    /**
     * 在 GT 动态数据包清空 / 重填之前（{@code AddPackFindersEvent} HIGHEST）挂上星核剥离的
     * 「多配方复制」回调。
     *
     * <p>3.3.1Custom 的 {@code SkyTearsAndGregHeart.init()}（无参）只做一件事：
     * 给 {@code gtceu:fragment_world_collection} 挂 {@code onRecipeBuild}，把每条碎片世界收集配方
     * 复制成一条星核剥离配方（电压 UHV、产物倍率 / 概率按上游口径改写）。fix15 删掉了整个
     * {@code common/modify} 包，所以这条链没了，星核剥离表只剩下面 {@code for_stargate} 一条。
     *
     * <p>必须早于 GTCEu {@code CommonProxy#registerPackFinders} 里的
     * {@code GTRecipes.recipeAddition(...)}（默认优先级）——否则 gtlcore 的碎片配方已经构建完，
     * 回调收不到。故本监听器用 HIGHEST；{@code for_stargate} 仍由 LOWEST 的
     * {@link #onAddPackFinders} 追加。
     */
    public static void onAddPackFindersHigh(AddPackFindersEvent event) {
        if (fragmentHookInstalled || !createdStarCore || starCoreStripper == null) {
            return;
        }
        if (event.getPackType() != PackType.SERVER_DATA) {
            return;
        }
        fragmentHookInstalled = true;
        GTRecipeType fragment = GTRegistries.RECIPE_TYPES.get(FRAGMENT_WORLD_COLLECTION_ID);
        if (fragment == null) {
            GTLModular.LOGGER.warn("[gtlmodular] 星核剥离多配方恢复跳过：配方表 {} 未注册"
                    + "（星核剥离表仍保留 for_stargate 一条）。", FRAGMENT_WORLD_COLLECTION_ID);
            return;
        }
        prepareStarCoreMirror();
        fragment.onRecipeBuild(AddFallbackRecipeTypes::copyFragmentRecipeToStarCore);
        GTLModular.LOGGER.info("[gtlmodular] 星核剥离多配方已恢复：{} 的每条配方将按 3.3.1Custom 语义"
                + "复制到 {}（UHV，产物倍率 {}x）。", FRAGMENT_WORLD_COLLECTION_ID, STAR_CORE_STRIPPER_ID,
                starCoreItemModifier.getMultiplier());
    }

    /**
     * 逐条复刻 3.3.1Custom {@code SkyTearsAndGregHeart.init$lambda$4}：
     * 跳过黑名单钻头；目标钻头配方走 {@link #copyTargetDrillRecipe}；其余复制后改写产物。
     */
    private static void copyFragmentRecipeToStarCore(GTRecipeBuilder source,
                                                     Consumer<FinishedRecipe> provider) {
        try {
            List<Content> inputs = source.input.get(ItemRecipeCapability.CAP);
            if (inputs != null) {
                for (Content content : inputs) {
                    ItemStack first = firstStack(content);
                    if (first.isEmpty()) {
                        continue;
                    }
                    if (exceptDrills.contains(first.getItem())) {
                        return;
                    }
                    if (first.getItem() == targetDrillItem) {
                        copyTargetDrillRecipe(source, provider);
                        return;
                    }
                }
            }
            GTRecipeBuilder copy = starCoreStripper.copyFrom(source);
            copy.EUt(STAR_CORE_EUT);
            rewriteOutputs(copy, false);
            copy.save(provider);
        } catch (Throwable t) {
            GTLModular.LOGGER.warn("[gtlmodular] 星核剥离配方复制失败（已跳过该条，不影响游戏）：{}", t.toString());
        }
    }

    /**
     * 3.3.1Custom {@code genTargetDrillRecipe}：去掉配方里原有的目标钻头输入，
     * 换成 1 个目标钻头（chancedInput 1），产物按倍率放大、概率拉满。
     */
    private static void copyTargetDrillRecipe(GTRecipeBuilder source,
                                              Consumer<FinishedRecipe> provider) {
        GTRecipeBuilder copy = starCoreStripper.copyFrom(source);
        copy.EUt(STAR_CORE_EUT);
        List<Content> inputs = copy.input.get(ItemRecipeCapability.CAP);
        if (inputs != null) {
            List<Content> filtered = new ObjectArrayList<>(inputs.size());
            for (Content content : inputs) {
                ItemStack first = firstStack(content);
                if (first.isEmpty() || first.getItem() != targetDrillItem) {
                    filtered.add(content);
                }
            }
            copy.input.put(ItemRecipeCapability.CAP, filtered);
        }
        if (targetDrillItem != null) {
            copy.chancedInput(new ItemStack(targetDrillItem), 1, 0);
        }
        rewriteOutputs(copy, true);
        copy.save(provider);
    }

    /**
     * 复刻上游产物改写：
     * <ul>
     *   <li>物品产物：奇迹水晶原样保留；100% 且非世界碎片的产物按倍率放大；
     *       其余概率拉满（{@code *100}，封顶 maxChance）；</li>
     *   <li>非物品产物（流体等）：未满概率的拉满；</li>
     *   <li>目标钻头特例额外把物品产物概率再 {@code *200}。</li>
     * </ul>
     */
    private static void rewriteOutputs(GTRecipeBuilder copy, boolean targetDrillRecipe) {
        for (RecipeCapability<?> cap : new ObjectArrayList<>(copy.output.keySet())) {
            List<Content> source = copy.output.get(cap);
            if (source == null) {
                continue;
            }
            List<Content> rewritten = new ObjectArrayList<>(source.size());
            if (cap == ItemRecipeCapability.CAP) {
                for (Content content : source) {
                    ItemStack first = firstStack(content);
                    boolean miracle = !first.isEmpty() && first.getItem() == miracleCrystalItem;
                    boolean guaranteed = content.chance >= content.maxChance;
                    boolean worldFragment = !first.isEmpty() && worldFragments.contains(first.getItem());
                    if (miracle || (guaranteed && worldFragment)) {
                        rewritten.add(content.copy(cap, null));
                    } else if (guaranteed) {
                        rewritten.add(content.copy(cap, starCoreItemModifier));
                    } else {
                        Content copied = content.copy(cap, null);
                        int factor = targetDrillRecipe ? 200 : 100;
                        copied.chance = Math.min(copied.maxChance, copied.chance * factor);
                        rewritten.add(copied);
                    }
                }
            } else {
                for (Content content : source) {
                    if (content.chance >= content.maxChance) {
                        rewritten.add(content);
                    } else {
                        Content copied = content.copy(cap, null);
                        copied.chance = copied.maxChance;
                        rewritten.add(copied);
                    }
                }
            }
            copy.output.put(cap, rewritten);
        }
    }

    /** 取一条 {@code Content} 的第一个物品；空则表示不是物品内容。 */
    private static ItemStack firstStack(Content content) {
        Ingredient ingredient = ItemRecipeCapability.CAP.of(content.content);
        ItemStack[] stacks = ingredient.getItems();
        return stacks.length == 0 ? ItemStack.EMPTY : stacks[0];
    }

    /** 懒初始化黑名单钻头 / 世界碎片 / 奇迹水晶 / 产物倍率（与 3.3.1Custom 逐项对齐）。 */
    private static void prepareStarCoreMirror() {
        if (starCoreItemModifier != null) {
            return;
        }
        exceptDrills = new HashSet<>();
        exceptDrills.add(ChemicalHelper.get(TagPrefix.toolHeadDrill, GTMaterials.Steel).getItem());
        exceptDrills.add(ChemicalHelper.get(TagPrefix.toolHeadDrill, GTMaterials.Titanium).getItem());
        exceptDrills.add(ChemicalHelper.get(TagPrefix.toolHeadDrill, GTMaterials.NaquadahAlloy).getItem());
        exceptDrills.add(ChemicalHelper.get(TagPrefix.toolHeadDrill, GTMaterials.Neutronium).getItem());

        worldFragments = new HashSet<>();
        for (ResourceLocation key : ForgeRegistries.ITEMS.getKeys()) {
            if ("gtlcore".equals(key.getNamespace()) && key.getPath().startsWith("world_fragments_")) {
                Item item = ForgeRegistries.ITEMS.getValue(key);
                if (item != null) {
                    worldFragments.add(item);
                }
            }
        }
        targetDrillItem = ForgeRegistries.ITEMS.getValue(TARGET_DRILL_ID);
        miracleCrystalItem = ForgeRegistries.ITEMS.getValue(MIRACLE_CRYSTAL_ID);

        // 上游：multiplier(min(4 / max(1, durationMultiplier), 4096))
        double durationMultiplier = gtlCoreDurationMultiplier();
        double factor = Math.min(4.0d / Math.max(1.0d, durationMultiplier), 4096.0d);
        starCoreItemModifier = ContentModifier.multiplier(factor);
    }

    /** 反射读 gtlcore 的 {@code durationMultiplier}；读不到按 1.0（叶子仍为 4x）。 */
    private static double gtlCoreDurationMultiplier() {
        try {
            Class<?> holder = Class.forName("org.gtlcore.gtlcore.config.ConfigHolder");
            Object instance = holder.getField("INSTANCE").get(null);
            return holder.getField("durationMultiplier").getDouble(instance);
        } catch (Throwable ignored) {
            return 1.0d;
        }
    }

    /**
     * 补回 3.3.1Custom 的唯一一条星核剥离配方 {@code gtladditions:for_stargate}。
     *
     * <p>时机：{@code AddPackFindersEvent}（{@link EventPriority#LOWEST}）——必须在 GTCEu
     * {@code CommonProxy#registerPackFinders} 的 {@code GTDynamicDataPack.clearServer() + GTRecipes.recipeAddition}
     * 之后追加，否则会被清掉。只改 GT 自己的动态数据包，不动任何数据包文件。
     */
    public static void onAddPackFinders(AddPackFindersEvent event) {
        if (event.getPackType() != PackType.SERVER_DATA || !createdStarCore || starCoreStripper == null) {
            return;
        }
        if (!skyBlokeModeEnabled()) {
            GTLModular.LOGGER.info("[gtlmodular] gtlcore.enableSkyBlokeMode=false ⇒ 不补回 {}（与 3.3.1Custom 原逻辑一致）",
                    STAR_CORE_STRIPPER_ID);
            return;
        }
        try {
            GTRecipeBuilder builder = buildStarCoreStargateRecipe();
            if (builder == null) {
                GTLModular.LOGGER.warn("[gtlmodular] 补回星核剥离配方失败：缺少 gtlcore:world_fragments_overworld，"
                        + "本条配方跳过（不影响机器注册）。");
                return;
            }
            builder.save(GTDynamicDataPack::addRecipe);
            GTLModular.LOGGER.info("[gtlmodular] 已补回 3.3.1Custom 的星核剥离配方 gtladditions:for_stargate"
                    + "（类型 {}）。", STAR_CORE_STRIPPER_ID);
        } catch (Throwable t) {
            GTLModular.LOGGER.warn("[gtlmodular] 补回星核剥离配方失败（已忽略，不影响游戏）：{}", t.toString());
        }
    }

    /**
     * 逐项复原 {@code SkyTearsAndGregHeart.init()} 里那条 {@code for_stargate} 配方：
     * 催化剂 1× 主世界世界碎片（不消耗）；50% 主世界世界碎片、5% 宝藏水晶；
     * 草方块/苔藓/雪 各 8，可可豆/甜浆果/苹果 各 16，鳞甲 4，三种蛙明灯各 2；
     * 1000mB 熔岩；电路 30；EUt = VA[UHV]；耗时 200 tick。
     */
    private static GTRecipeBuilder buildStarCoreStargateRecipe() {
        ItemStack overworldFragment = itemStack("gtlcore:world_fragments_overworld", 1);
        if (overworldFragment.isEmpty()) {
            return null;
        }
        ItemStack treasuresCrystal = itemStack("gtlcore:treasures_crystal", 1);

        GTRecipeBuilder builder = starCoreStripper
                .recipeBuilder(new ResourceLocation("gtladditions", "for_stargate"))
                .notConsumable(overworldFragment.copy())
                .chancedOutput(overworldFragment.copy(), 5000, 0);
        if (!treasuresCrystal.isEmpty()) {
            builder.chancedOutput(treasuresCrystal.copy(), 500, 0);
        }
        builder.outputItems(new ItemStack(Items.GRASS_BLOCK, 8))
                .outputItems(new ItemStack(Items.MOSS_BLOCK, 8))
                .outputItems(new ItemStack(Items.SNOW_BLOCK, 8))
                .outputItems(new ItemStack(Items.COCOA_BEANS, 16))
                .outputItems(new ItemStack(Items.SWEET_BERRIES, 16))
                .outputItems(new ItemStack(Items.APPLE, 16))
                .outputItems(new ItemStack(Items.SCUTE, 4))
                .outputItems(new ItemStack(Items.OCHRE_FROGLIGHT, 2))
                .outputItems(new ItemStack(Items.VERDANT_FROGLIGHT, 2))
                .outputItems(new ItemStack(Items.PEARLESCENT_FROGLIGHT, 2))
                .outputFluids(GTMaterials.Lava.getFluid(1000))
                .circuitMeta(30)
                .EUt(GTValues.VA[GTValues.UHV])
                .duration(200);
        return builder;
    }

    private static ItemStack itemStack(String id, int count) {
        Item item = ForgeRegistries.ITEMS.getValue(new ResourceLocation(id));
        return item == null ? ItemStack.EMPTY : new ItemStack(item, count);
    }

    /** 读 gtlcore 的 {@code enableSkyBlokeMode}（反射，避免把 gtlcore 的可选配置编成硬依赖）。 */
    private static boolean skyBlokeModeEnabled() {
        try {
            Class<?> holder = Class.forName("org.gtlcore.gtlcore.config.ConfigHolder");
            Object instance = holder.getField("INSTANCE").get(null);
            return holder.getField("enableSkyBlokeMode").getBoolean(instance);
        } catch (Throwable ignored) {
            // 读不到就按默认 true（与整合包 config/gtlcore.yaml 的默认值一致）
            return true;
        }
    }
}
