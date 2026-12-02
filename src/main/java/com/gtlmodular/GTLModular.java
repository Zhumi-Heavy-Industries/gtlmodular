package com.gtlmodular;

import com.gregtechceu.gtceu.api.recipe.GTRecipeType;
import com.gregtechceu.gtceu.api.registry.registrate.GTRegistrate;

import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;

import com.gtlmodular.client.GTLModularClient;
import com.gtlmodular.common.command.GTLModularCommands;
import com.gtlmodular.common.compat.EnhcoreIvBufferRegistration;
import com.gtlmodular.common.config.GTLModularConfig;
import com.gtlmodular.common.data.GTLModularAddon;
import com.gtlmodular.common.data.GTLModularCreativeTabs;
import com.gtlmodular.common.data.GTLModularItems;
import com.gtlmodular.common.data.GTLModularMachines;
import com.gtlmodular.common.data.LargeChemicalReactorCoilSetup;
import com.gtlmodular.common.data.NeoEcoDustTagPack;
import com.gtlmodular.common.data.chemical.ChemicalReactorMirror;
import com.gtlmodular.common.data.coolingtower.CoolingTowerRecipe;
import com.gtlmodular.common.data.fieldforge.FieldExtruderFactoryRecipe;
import com.gtlmodular.common.data.fieldforge.FieldExtruderPartsRecipeTypes;
import com.gtlmodular.common.data.module.SpaceOreRecipeMirror;
import com.gtlmodular.common.data.nanochip.NanochipRecipeTypes;
import com.gtlmodular.common.data.print.DisposableToolPrintItems;
import com.gtlmodular.common.data.print.DisposableToolPrintTypes;
import com.gtlmodular.common.data.stellar.StellarForgeDefinitionSetup;
import com.gtlmodular.common.data.stellar.StellarForgeRecipes;
import com.gtlmodular.common.data.tentacle.TentacleRecipes;
import com.gtlmodular.common.data.woodfactory.WoodFactoryRecipeTypes;
import com.gtlmodular.common.event.GridUserBinding;
import com.gtlmodular.common.machine.engine.ThreadWakeSweeper;
import com.gtlmodular.network.GTLModularNetwork;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.lang.reflect.Method;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

@Mod(GTLModular.MOD_ID)
public final class GTLModular {

    public static final String MOD_ID = "gtlmodular";
    private static final Logger LOGGER = LoggerFactory.getLogger("GTL-Modular");
    private static final Set<String> REPORTED_FAILURES = ConcurrentHashMap.newKeySet();

    public static void warnOnce(String message, Object... args) {
        if (REPORTED_FAILURES.add(message)) LOGGER.warn(message, args);
    }

    public static void errorOnce(String message, Object... args) {
        if (REPORTED_FAILURES.add(message)) LOGGER.error(message, args);
    }

    public GTLModular() {
        IEventBus modBus = FMLJavaModLoadingContext.get().getModEventBus();

        ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, GTLModularConfig.SPEC);

        DistExecutor.safeRunWhenOn(Dist.CLIENT, () -> GTLModularClient::register);

        GTLModularMachines.registerEventListeners(modBus);
        modBus.addListener(NeoEcoDustTagPack::addPackFinder);

        MinecraftForge.EVENT_BUS.addListener(ThreadWakeSweeper::onServerTick);
        MinecraftForge.EVENT_BUS.addListener(ThreadWakeSweeper::onServerStopped);
        MinecraftForge.EVENT_BUS.addListener(GridUserBinding::onRightClick);

        // 必须走事件：freeze 之后 GTRegistry.register 直接抛 "registry has been frozen"。
        modBus.addGenericListener(
            GTRecipeType.class, NanochipRecipeTypes::onRecipeTypeRegisterEvent
        );
        modBus.addGenericListener(
            GTRecipeType.class, DisposableToolPrintTypes::onRecipeTypeRegisterEvent
        );
        modBus.addGenericListener(
            GTRecipeType.class, FieldExtruderPartsRecipeTypes::onRecipeTypeRegisterEvent
        );

        modBus.addGenericListener(
            GTRecipeType.class, WoodFactoryRecipeTypes::onRecipeTypeRegisterEvent
        );

        SpaceOreRecipeMirror.register(modBus);
        modBus.addListener(EnhcoreIvBufferRegistration::onCommonSetup);

        // 结构方块必须在这里（RegisterEvent<Block> 之前）建好；机器注册则在 GTM 的机器窗口内进行。
        GTLModularMachines.initBlocks();

        GTLModularCreativeTabs.init();
        GTLModularItems.init();
        DisposableToolPrintItems.init();
        GTLModularNetwork.init();

        // 材料注册**必须挂在 MaterialEvent 上**：GTCEu 1.4.4 的 CommonProxy.initMaterials 在打印
        modBus.addListener(GTLModularAddon::onMaterialEvent);

        modBus.addListener(StellarForgeDefinitionSetup::onLoadComplete);

        // 机器注册窗口里配好；这里只是极端加载顺序下的保险，两处都幂等）。
        modBus.addListener(LargeChemicalReactorCoilSetup::onLoadComplete);
        GTLModularAddon.registrate = GTRegistrate.create(MOD_ID);

        GTLModularCommands.register();

        TentacleRecipes.register();

        // 带研究门的配方要同时补一条「研究站配方」（输出带 assembly_line_research NBT 的数据介质），
        CoolingTowerRecipe.register();

        FieldExtruderFactoryRecipe.register();

        ChemicalReactorMirror.register();

        StellarForgeRecipes.register();
    }

    /** 兼容 mixin 的配置文件名（放在 {@code src/main/resources/} 根下）。 */
    private static final String ENHANCEDCORE_MIXIN_CONFIG = "gtlmodular.enhancedcore.mixins.json";

    private static void registerEnhancedcoreMixins() {
        try {
            if (!ModList.get().isLoaded("gtl_enhancedcore")) {

                return;
            }
            String m = System.getProperty("mixin.env.ignoreRequired");
            String c = System.getProperty("mixin.checks");
            boolean tolerant = "true".equalsIgnoreCase(m) || "false".equalsIgnoreCase(c);
            if (!tolerant) {
                warnOnce(
                    "[gtlmodular] 检测到 gtl_enhancedcore，但 {} 未启用「忽略缺失 mixin 目标」开关" +
                        "（需要 -Dmixin.env.ignoreRequired=true 或 -Dmixin.checks=false）" +
                        " ⇒ 本次不注入 enhancedcore 兼容 mixin（闸门①/②的放行不会生效）。",
                    ENHANCEDCORE_MIXIN_CONFIG
                );
                return;
            }
            Class<?> mixinConfigs = Class.forName("org.spongepowered.asm.mixin.MixinConfigs");
            for (Method method : mixinConfigs.getMethods()) {
                if (!"register".equals(method.getName()) || method.getParameterCount() != 1)
                    continue;
                if (method.getParameterTypes()[0] != String.class) continue;
                method.invoke(null, ENHANCEDCORE_MIXIN_CONFIG);

                return;
            }
            warnOnce(
                "[gtlmodular] 未找到 MixinConfigs.register(String) ⇒ {} 未加载。",
                ENHANCEDCORE_MIXIN_CONFIG
            );
        } catch (Throwable t) {
            // 兼容补丁失败绝不影响本体加载
            warnOnce("[gtlmodular] enhancedcore 兼容 mixin 注册失败（已忽略）：{}", t.toString());
        }
    }
}
