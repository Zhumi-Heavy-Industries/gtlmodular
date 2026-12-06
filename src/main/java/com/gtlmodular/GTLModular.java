package com.gtlmodular;

import com.gtlmodular.client.config.GTLModularConfigScreen;
import com.gtlmodular.common.config.GTLModularConfig;
import com.gtlmodular.common.data.GTLModularMachines;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.ConfigScreenHandler;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * GTL·熔岩模块化机组 —— 模组主入口（骨架：M0 仅完成加载框架）。
 *
 * <p>设计文档：docs/01_设计方案_GTL熔岩模块化机组.md
 */
@Mod(GTLModular.MOD_ID)
public final class GTLModular {

    public static final String MOD_ID = "gtlmodular";
    public static final Logger LOGGER = LoggerFactory.getLogger("GTL-Modular");

    public GTLModular() {
        IEventBus modBus = FMLJavaModLoadingContext.get().getModEventBus();

        // COMMON 配置（M2 双流体税参数等）
        ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, GTLModularConfig.SPEC);

        // 客户端：注册「Mods → 配置」图形界面（Cloth Config 构建）
        DistExecutor.safeRunWhenOn(Dist.CLIENT, () -> () -> ModLoadingContext.get().registerExtensionPoint(
                ConfigScreenHandler.ConfigScreenFactory.class,
                () -> new ConfigScreenHandler.ConfigScreenFactory(GTLModularConfigScreen::create)));

        // ★ 2026-10-31：恒星炎炀锻炉「漩涡特效」（GTO StellarForgeVortexFX 的移植）——纯客户端接线：
        //   shader 注册 + RenderLevelStage / ClientTick / LevelUnload 三个 game 事件。渲染器挂载在
        //   StellarForgeDefinitionSetup（FMLLoadComplete，机器已注册）里做。
        DistExecutor.safeRunWhenOn(Dist.CLIENT, () -> () ->
                com.gtlmodular.client.renderer.stellar.StellarForgeFxClient.init());

        // ★ 2026-11-02（0.3.328）：奈亚拉托提普之触「正中心黑日」——纯客户端接线：
        //   自己扫控制器 + RenderLevelStage.AFTER_BLOCK_ENTITIES 直接画；无自定义 shader，
        //   不替换机器外观渲染器。上一版的五层不稳定特效与五个面相已全部移除。
        DistExecutor.safeRunWhenOn(Dist.CLIENT, () -> () ->
                com.gtlmodular.client.renderer.nyarlathotep.BlackSunClient.init());

        // 本模组 Registrate 的注册事件挂到 mod 总线（deferred 条目在 RegisterEvent 时落库），
        // 同时订阅 GTM 的机器注册窗口（GTCEuAPI.RegisterEvent<RL, MachineDefinition>）。
        GTLModularMachines.registerEventListeners(modBus);

        // ★ 2026-11-10：右键机器 = 登记电网取电身份（老存档机器也能用；见 GridUserBinding 类注释）。
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(
                com.gtlmodular.common.event.GridUserBinding::onRightClick);

        // ★ NAC 自有配方表的注册窗口：GTCEuAPI.RegisterEvent<RL, GTRecipeType>（在 GTRecipeTypes.init() 内、
        //   RECIPE_TYPES.freeze() **之前**）——与机器注册同款做法（gtlcore / gtmthings 都这么接）。
        //   必须走事件：freeze 之后 GTRegistry.register 直接抛 "registry has been frozen"。
        modBus.addGenericListener(com.gregtechceu.gtceu.api.recipe.GTRecipeType.class,
                com.gtlmodular.common.data.nanochip.NanochipRecipeTypes::onRecipeTypeRegisterEvent);
        // ★ 2026-10-30：一次性工具 3D 打印配方表（gtlmodular:disposable_tool_printing），同一注册窗口。
        modBus.addGenericListener(com.gregtechceu.gtceu.api.recipe.GTRecipeType.class,
                com.gtlmodular.common.data.print.DisposableToolPrintTypes::onRecipeTypeRegisterEvent);
        // ★ 力场压模零件工厂「零部件加工」专用表（gtlmodular:field_extruder_parts），同一注册窗口。
        //   2026-11-25 从奈亚之触名下彻底剥离（包/类名/id 全改），不共用 gtlcore:component_assembly_line。
        modBus.addGenericListener(com.gregtechceu.gtceu.api.recipe.GTRecipeType.class,
                com.gtlmodular.common.data.fieldforge.FieldExtruderPartsRecipeTypes::onRecipeTypeRegisterEvent);

        // ★ 2026-11-24：集成木质生物质工厂配方表（gtlmodular:wood_distillation，
        //   显示名「集成木质生物质热解」= GTO gtceu:wood_distillation 的等价表），同一注册窗口。
        modBus.addGenericListener(com.gregtechceu.gtceu.api.recipe.GTRecipeType.class,
                com.gtlmodular.common.data.woodfactory.WoodFactoryRecipeTypes::onRecipeTypeRegisterEvent);

        // ★ 2026-12-06：原初版 ADD（gtladditions-3.3-fix15）缺失的两张配方表
        //   gtceu:star_core_stripper / gtceu:space_ore_processor —— 3.3.1Custom 才有。
        //   缺表时本地注册等价 GTRecipeType（3.3.1Custom 的 IO 语义逐项照抄），
        //   否则模块 B（猪咪黑奴挖矿机）/ 模块 C（猪咪撕咬炼矿机）会在 GTLModularMachines 里直接 return。
        //   已存在（装了 3.3.1Custom）则原样沿用、不覆盖。
        modBus.addGenericListener(com.gregtechceu.gtceu.api.recipe.GTRecipeType.class,
                com.gtlmodular.common.compat.AddFallbackRecipeTypes::onRecipeTypeRegisterEvent);
        //   星核剥离表若由本模组补建，则在 GT 动态数据包清空/填充之前（HIGHEST）给
        //   gtceu:fragment_world_collection 挂 onRecipeBuild，把每条碎片世界收集配方按 3.3.1Custom
        //   语义复制成星核剥离配方（fix15 删掉了原来做这件事的 SkyTearsAndGregHeart.init()）。
        modBus.addListener(net.minecraftforge.eventbus.api.EventPriority.HIGHEST,
                com.gtlmodular.common.compat.AddFallbackRecipeTypes::onAddPackFindersHigh);
        //   之后（LOWEST）再追加 3.3.1Custom 原有的 gtladditions:for_stargate 配方
        //   （原 SkyTearsAndGregHeart.init(Consumer)，按 enableSkyBlokeMode 开关）。
        modBus.addListener(net.minecraftforge.eventbus.api.EventPriority.LOWEST,
                com.gtlmodular.common.compat.AddFallbackRecipeTypes::onAddPackFinders);

        // ★ 2026-10-01：**天基矿石处理厂（gtceu:space_ore_processor）配方镜像**（v2，第二轮）。
        //   注意：本镜像只负责配方内容；上面 AddFallbackRecipeTypes 保证类型在 fix15 上存在，
        //   否则 ServerStartedEvent 时会因「目标配方表未注册」而跳过。
        //   起因：gtladditions 分支 3.2.8Custom_SubSpace-fix2 自带的复制逻辑
        //   （RecipesModify.initSpaceOreProcessor() → INTEGRATED_ORE_PROCESSOR.onRecipeBuild{…copyFrom…}）
        //   与我们的 v1 复制逻辑（同样挂 onRecipeBuild）实机都是「挂载成功但回调一次未触发」：
        //     [23:29:54] …配方镜像已挂载：gtceu:space_ore_processor ← gtceu:integrated_ore_processor
        //     [23:29:54] …gtceu:integrated_ore_processor 一条配方都没经过回调 ⇒ 本轮镜像无效。
        //     [23:30:29] Slow GTCEu JEI recipe type registration: type=gtceu:steam_space_ore_processor, recipes=999
        //   ⇒ 那 999 条同族配方不是经 type.recipeBuilder(...) 构建的，onRecipeBuild 结构上收不到；
        //   ⇒ v2 改成 **ServerStartedEvent**（配方管理器就绪）里「枚举 → 复制 → 双向登记」，
        //     源类型改 gtceu:steam_space_ore_processor（实机 999 条），回落 integrated_ore_processor。
        //   v1 的两个 AddPackFindersEvent 监听器已删除；详细取证写在 SpaceOreRecipeMirror 的类注释里。
        //   配置开关 spaceOre.recipeMirror（默认开）。
        com.gtlmodular.common.data.module.SpaceOreRecipeMirror.register(modBus);
        modBus.addListener(com.gtlmodular.common.compat.EnhcoreIvBufferRegistration::onCommonSetup);   // 2026-10-02 登记猪咪为 Enhancedcore 的 IV 样板仓（反射/软依赖）

        // ★ 2026-09-23：**虚拟电路覆盖板整体退役**（队长：「算了，把编程电路覆盖板相关的，弄不成器」）。
        //   虽然 0.1.74 起它已经能跑（读机器输入里的 gtlcore 虚拟原料 → 翻译成机器的编程电路），
        //   但队长改用别的方案，且明确要求删掉 ⇒ 定义注册、物品、`common/cover/**` 三个类全部移除。
        //   （历史踩坑记录保留在施工记录 O.121~O.133 里：注册窗口/活动容器、`coverHolder` 不是
        //    `IRecipeCapabilityHolder`、注入后要 `markLastRecipeDirty()` 等，日后要用得上。）

        // 结构方块必须在这里（RegisterEvent<Block> 之前）建好；机器注册则在 GTM 的机器窗口内进行。
        GTLModularMachines.initBlocks();

        // 创造标签页 + 独立物品（哦鲸鲸终端）同样要在 RegisterEvent<Item> 之前建好。
        com.gtlmodular.common.data.GTLModularCreativeTabs.init();
        com.gtlmodular.common.data.GTLModularItems.init();
        // ★ 2026-10-30：10 个一次性模具物品 —— 必须在 RegisterEvent<Item> 之前建条目，
        //   放在创造标签页初始化之后，条目才会进本模组标签页。
        com.gtlmodular.common.data.print.DisposableToolPrintItems.init();
        // 终端网络包（设置写回 / 报告 / 结构高亮）只注册一次。
        com.gtlmodular.network.GTLModularNetwork.init();

        // ★ GTCEu 扩展（addon）：把 NAC 结构需要、本包缺失的材料（富集钬 / 八角铁 / 超导粗胚）
        //   交给 GTCEu 注册 ⇒ GTCEu 自动生成 `<材料>_frame` 方块（见 GTLModularAddon 类注释 + 施工记录 §64）。
        //   材料注册**必须挂在 MaterialEvent 上**：GTCEu 1.4.4 的 CommonProxy.initMaterials 在打印
        //   "Registering addon Materials" 之后是 `ModLoader.postEvent(new MaterialEvent())`，
        //   根本不调用 IGTAddon.registerMaterials()（javap -c 实测；本包 gtlcore 也是这么接的）。
        modBus.addListener(com.gtlmodular.common.data.GTLModularAddon::onMaterialEvent);

        // ★ 2026-10-31：恒星炎炀锻炉「换机 + 换描述」—— 在 FMLLoadComplete（机器注册已结束、世界未加载）里
        //   把 gtceu:stellar_forge 的机器工厂换成 StellarForgeMachine（GTO 连续运行/等级/掉电爆炸），
        //   并把 GTO 原版机器描述追加到 tooltip。
        modBus.addListener(com.gtlmodular.common.data.stellar.StellarForgeDefinitionSetup::onLoadComplete);

        // ★ 2026-11-09：大型化学反应釜线圈加成的兜底（正常在 GTLModularMachines.init() 的
        //   机器注册窗口里配好；这里只是极端加载顺序下的保险，两处都幂等）。
        modBus.addListener(com.gtlmodular.common.data.LargeChemicalReactorCoilSetup::onLoadComplete);
        com.gtlmodular.common.data.GTLModularAddon.registrate =
                com.gregtechceu.gtceu.api.registry.registrate.GTRegistrate.create(MOD_ID);

        // NAC 自检：进世界自动跑一次写日志 + /gtlmodular_nac 随时重跑
        // （用来验证「注册表里真的有 / 数据包真的加载了 / 引用的流体真的存在」这类只有跑起来才知道的事）
        com.gtlmodular.common.command.GTLModularCommands.register();

        // ★ 2026-11-01：奈亚拉托提普之触里「JSON 表达不了」的两族配方（提取机 + 任意生物蛋、
        //   装配线夸克管道 + 研究门）改成**模组本体运行期注入**，不再依赖 KubeJS 脚本：
        //   照 print 包 / SpaceOreRecipeMirror 的老套路，挂 Forge 事件总线的 ServerStartedEvent，
        //   在配方管理器就绪后同时写 lookup（机器用）与 RecipeManager.byType（JEI 用）。
        com.gtlmodular.common.data.tentacle.TentacleRecipes.register();

        // ★ 2026-11-10：超级大冰箱（冷却塔冷凝中枢）的获取配方 —— 装配线 UXV + 研究门。
        //   带研究门的配方要同时补一条「研究站配方」（输出带 assembly_line_research NBT 的数据介质），
        //   纯 JSON 表达不了，所以跟奈亚之触同一套运行期注入。
        com.gtlmodular.common.data.coolingtower.CoolingTowerRecipe.register();

        // ★ 2026-11-14：力场压模零件工厂的获取配方 —— 装配线 UEV + 研究门，
        //   数值逐项照搬 GTO（{@code nanotechnology.js:45} 那条），只把产出改成我们的 id。
        //   同样带研究门 ⇒ 跟超级大冰箱 / 奈亚之触同一套运行期注入。
        com.gtlmodular.common.data.fieldforge.FieldExtruderFactoryRecipe.register();

        // ★ 2026-11-21：化学反应釜 → 大型化学反应釜 配方兼容镜像。
        //   大化反跑独立配方类型 gtceu:large_chemical_reactor，不继承单方块 chemical_reactor；
        //   服务端启动后把单方块表全量复制一份过去（已有同产物大化反配方的跳过），
        //   以后新加的化学配方不用再手写 _large.json。
        com.gtlmodular.common.data.chemical.ChemicalReactorMirror.register();

        // ★ 2026-11-14：恒星炎炀锻炉的 31 条配方从 KubeJS 脚本迁入模组本体。
        //   缘由：server_scripts/gtlmodular_stellar_forge_materials.js 在实例里被删除后，
        //   材料仍在（Java 注册）但三味合金熔炼 / 形态链 / 陶瓷链 / 机壳配方全部消失，
        //   玩家报「巴氏合金锭 / 贫铀合金锭 / 碳化凯金硅岩合金锭 合不出来」。
        //   迁入后配方不再随 KubeJS 脚本的存亡而消失。
        com.gtlmodular.common.data.stellar.StellarForgeRecipes.register();

        // 增强版核心兼容 mixin 直接常驻在 gtlmodular.mixins.json（required=false + defaultRequire=0），
        // 不需要条件注册，也不需要 -Dmixin.env.ignoreRequired 开关；原条件注册方案已于 2026-10-01 停用并删除。
        // 注意：机器注册不在此构造中执行，而是在 GTM 投递机器 RegisterEvent（MACHINES 未冻结
        // 的唯一窗口）时由 GTLModularMachines.init() 执行 —— 依据 gtlcore 同款做法。
        LOGGER.info("[gtlmodular] 加载中：机器注册委托给 GTM 机器注册事件窗口。");
    }
}
